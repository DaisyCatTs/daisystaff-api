package cat.daisy.daisystaff.api

import cat.daisy.daisystaff.api.punishment.Actor
import cat.daisy.daisystaff.api.punishment.Punishment
import cat.daisy.daisystaff.api.punishment.PunishmentRequest
import cat.daisy.daisystaff.api.punishment.Target
import java.time.Duration
import java.util.UUID

/**
 * Entry point for integrating with DaisyStaff.
 *
 * Resolve it through Bukkit's services manager:
 *
 * ```java
 * DaisyStaffApi api = Bukkit.getServicesManager().load(DaisyStaffApi.class);
 * ```
 *
 * **Never relocate `cat.daisy.daisystaff.api` when shading.** A relocated copy is a different
 * `Class` object from the one DaisyStaff registered, so the lookup returns `null` and DaisyStaff
 * appears to be absent -- with no error to explain why.
 *
 * ### Which API to use
 *
 * If a portable punishment is all you need, prefer
 * [DaisyPunish](https://github.com/DaisyCatTs/DaisyPunish): it is free, open source, and works on
 * servers running LiteBans or AdvancedBan too, so your plugin keeps working when DaisyStaff is not
 * installed.
 *
 * Use this API when you specifically want what a neutral abstraction cannot carry -- evidence,
 * full history, appeals, escalation points, or events that fire regardless of which surface issued
 * the punishment.
 */
@DaisyStable
public interface DaisyStaffApi {
    @DaisyStable
    public val punishments: PunishmentService

    @DaisyStable
    public val identity: IdentityService

    /**
     * Who is hidden right now.
     *
     * Added in API 1.1. Guard on [apiVersion] before calling it if your plugin also supports 1.0.
     */
    @DaisyStable
    public val vanish: VanishView

    /** The API version this server implements, for degrading gracefully against older releases. */
    @DaisyStable
    public val apiVersion: ApiVersion
}

/**
 * Reading vanish state.
 *
 * This exists because of a leak DaisyStaff cannot close from the inside. A plugin that broadcasts
 * "PlayerX joined!" on its own listener will announce a staff member who is invisible to everyone
 * on the server, and no amount of interception on our side fixes that -- so the state is published
 * instead, as cheaply as possible, and a plugin that wants to cooperate can.
 *
 * Every method reads memory and returns immediately, deliberately: a check that has to be made on
 * every join and every chat line cannot be one an integrator is tempted to skip.
 *
 * Read-only on purpose. Vanishing somebody is a staff action with an audit trail behind it, not
 * something another plugin should be able to do silently.
 */
@DaisyStable
public interface VanishView {
    /** Whether [uuid] is hidden from ordinary players. False for anyone offline. */
    @DaisyStable
    public fun isVanished(uuid: UUID): Boolean

    /** Everyone hidden on this server right now. */
    @DaisyStable
    public fun vanished(): Set<UUID>

    /**
     * Whether [viewer] can currently see [subject].
     *
     * Not the same question as [isVanished]: staff holding `daisystaff.vanish.see` see each other,
     * and a player always sees themselves. This is the one to ask before showing somebody a name.
     *
     * False if either player is offline, because the answer then depends on permissions that
     * cannot be read without them.
     */
    @DaisyStable
    public fun canSee(
        viewer: UUID,
        subject: UUID,
    ): Boolean
}

/**
 * Issuing, revoking and reading punishments.
 *
 * Every call is permission-checked exactly as if the actor had typed the command, and writes an
 * audit row recording that it came through the API. A plugin acting on its own behalf should pass
 * [Actor.System] with its own name: when a network owner asks why a player was banned, "a plugin
 * called MyPlugin did it" is a real answer and "console did it" is not.
 */
@DaisyStable
public interface PunishmentService {
    @DaisyStable
    public suspend fun issue(request: PunishmentRequest): DaisyResult<PunishmentResult>

    @DaisyStable
    public suspend fun revoke(
        id: UUID,
        actor: Actor,
        reason: String?,
    ): DaisyResult<PunishmentResult>

    @DaisyStable
    public suspend fun find(id: UUID): DaisyResult<Punishment?>

    /** Punishments in force against [target] right now. Bounded by reality, so not paginated. */
    @DaisyStable
    public suspend fun active(target: Target): DaisyResult<List<Punishment>>

    /**
     * Past and present punishments, newest first.
     *
     * Paginated because history is not bounded -- an account with five years of records should not
     * be loaded in one call, and an unbounded page size is a trivial denial of service.
     */
    @DaisyStable
    public suspend fun history(
        uuid: UUID,
        page: Int,
        pageSize: Int,
    ): DaisyResult<PunishmentHistory>

    @DaisyStable
    public suspend fun isBanned(uuid: UUID): DaisyResult<Boolean>

    @DaisyStable
    public suspend fun isMuted(uuid: UUID): DaisyResult<Boolean>

    @DaisyStable
    public suspend fun evidence(punishmentId: UUID): DaisyResult<List<Evidence>>
}

/** Who a player is, and who else they might be. */
@DaisyStable
public interface IdentityService {
    @DaisyStable
    public suspend fun byUuid(uuid: UUID): DaisyResult<PlayerIdentity?>

    @DaisyStable
    public suspend fun byName(name: String): DaisyResult<PlayerIdentity?>

    @DaisyStable
    public suspend fun byDiscordId(discordId: String): DaisyResult<PlayerIdentity?>

    @DaisyStable
    public suspend fun nameHistory(uuid: UUID): DaisyResult<List<PastName>>

    /**
     * Accounts that shared an address with [uuid] inside [window].
     *
     * The window is explicit rather than read from config so the caller states the period it means;
     * a config-derived default would make the same call return different answers on different
     * servers with nothing to explain why.
     *
     * A match is evidence, not a verdict. Households and schools share addresses.
     */
    @DaisyStable
    public suspend fun alts(
        uuid: UUID,
        window: Duration,
    ): DaisyResult<List<AltAccount>>
}

/** What happened to a request. A refusal is not a failure -- it is an answer. */
@DaisyStable
public sealed interface PunishmentResult {
    @DaisyStable
    public data class Issued(
        public val punishment: Punishment,
    ) : PunishmentResult

    /** The request was understood and declined. [reason] is safe to show a staff member. */
    @DaisyStable
    public data class Refused(
        public val reason: String,
    ) : PunishmentResult
}

@DaisyStable
public data class PunishmentHistory(
    public val entries: List<Punishment>,
    public val page: Int,
    public val pageSize: Int,
    public val total: Long,
) {
    @DaisyStable
    public val hasMore: Boolean get() = (page + 1).toLong() * pageSize < total
}

@DaisyStable
public data class PlayerIdentity(
    public val uuid: UUID,
    public val currentName: String,
    public val firstSeen: java.time.Instant,
    public val lastSeen: java.time.Instant,
    public val discordId: String?,
)

@DaisyStable
public data class PastName(
    public val name: String,
    public val firstSeen: java.time.Instant,
    public val lastSeen: java.time.Instant,
)

/**
 * Another account seen from a shared address.
 *
 * [sharedAddresses] and [lastShared] are carried so staff can judge, rather than being handed a
 * bare list labelled "alts".
 */
@DaisyStable
public data class AltAccount(
    public val identity: PlayerIdentity,
    public val sharedAddresses: List<String>,
    public val lastShared: java.time.Instant,
)

/** Evidence attached to a punishment. No other product in the field stores this. */
@DaisyStable
public data class Evidence(
    public val id: UUID,
    public val kind: String,
    public val addedByName: String,
    public val addedAt: java.time.Instant,
    public val payload: Map<String, String>,
)

/**
 * A semantic version for the API surface.
 *
 * Queryable at runtime so an integrator can degrade rather than fail on `NoSuchMethodError`.
 */
@DaisyStable
public data class ApiVersion(
    public val major: Int,
    public val minor: Int,
    public val patch: Int,
) : Comparable<ApiVersion> {
    init {
        require(major >= 0 && minor >= 0 && patch >= 0) { "Version components must not be negative" }
    }

    override fun compareTo(other: ApiVersion): Int = compareValuesBy(this, other, ApiVersion::major, ApiVersion::minor, ApiVersion::patch)

    override fun toString(): String = "$major.$minor.$patch"

    public companion object {
        @DaisyStable
        public val CURRENT: ApiVersion = ApiVersion(1, 1, 0)
    }
}
