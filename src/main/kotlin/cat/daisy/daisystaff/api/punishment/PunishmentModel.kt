package cat.daisy.daisystaff.api.punishment

import cat.daisy.daisystaff.api.DaisyStable
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * What a punishment does, independent of how long it lasts.
 *
 * Temporary versus permanent is [Punishment.expiresAt], never a separate type. A `TEMP_BAN`
 * constant would double this enum and force every branch to ask the same question twice, and it is
 * how plugins end up with a "temp ban" that outlives a "ban".
 */
@DaisyStable
public enum class PunishmentType(
    public val revocable: Boolean,
    public val blocksLogin: Boolean,
    public val blocksChat: Boolean,
) {
    WARNING(revocable = true, blocksLogin = false, blocksChat = false),

    /** Instantaneous. There is nothing to revoke, which is why [revocable] is false. */
    KICK(revocable = false, blocksLogin = false, blocksChat = false),

    MUTE(revocable = true, blocksLogin = false, blocksChat = true),

    BAN(revocable = true, blocksLogin = true, blocksChat = false),

    IP_BAN(revocable = true, blocksLogin = true, blocksChat = false),

    /**
     * The account and every address associated with it.
     *
     * Distinct from [IP_BAN]: a blacklist follows the identity rather than one address, and is not
     * appealable by default. The distinction is lost when projected through DaisyPunish, which has
     * no equivalent -- an accepted cost of a neutral abstraction.
     */
    BLACKLIST(revocable = true, blocksLogin = true, blocksChat = false),
    ;

    /** Whether this type is meaningful without a duration. */
    public val instantaneous: Boolean get() = this == KICK
}

/** Who issued a punishment. Console and automated systems stay distinct from players. */
@DaisyStable
public sealed interface Actor {
    public val displayName: String

    public data object Console : Actor {
        override val displayName: String = "Console"
    }

    public data class Player(
        public val uuid: UUID,
        public val name: String,
    ) : Actor {
        override val displayName: String get() = name
    }

    /**
     * An automated component -- a chat filter, an anticheat, an API consumer.
     *
     * Deliberately not [Console]. When a network owner asks why a player was banned, "a plugin
     * called DaisyFilter did it" is a real answer and "console did it" is not. No fake console UUID
     * is ever invented to paper over the difference.
     */
    public data class System(
        public val componentName: String,
    ) : Actor {
        override val displayName: String get() = componentName
    }
}

/** Who a punishment applies to. */
@DaisyStable
public sealed interface Target {
    public data class Player(
        public val uuid: UUID,
        public val name: String,
    ) : Target

    public data class Address(
        public val address: String,
    ) : Target

    /** Both, for a blacklist or an IP-scoped ban that should also follow the account. */
    public data class PlayerAndAddress(
        public val uuid: UUID,
        public val name: String,
        public val address: String,
    ) : Target
}

// Extensions rather than interface members: a member named `uuid` would collide with the
// constructor parameter of every subtype that has one.

@DaisyStable
public val Target.uuid: UUID?
    get() =
        when (this) {
            is Target.Player -> uuid
            is Target.PlayerAndAddress -> uuid
            is Target.Address -> null
        }

@DaisyStable
public val Target.address: String?
    get() =
        when (this) {
            is Target.Address -> address
            is Target.PlayerAndAddress -> address
            is Target.Player -> null
        }

@DaisyStable
public val Target.name: String?
    get() =
        when (this) {
            is Target.Player -> name
            is Target.PlayerAndAddress -> name
            is Target.Address -> null
        }

/** Which servers a punishment applies on. */
@DaisyStable
public sealed interface Scope {
    public data object Global : Scope

    public data class Server(
        public val name: String,
    ) : Scope
}

/**
 * An issued punishment.
 *
 * `expiresAt == null` means permanent. There is no sentinel: a `-1` or `0` is the single most
 * common way an imported permanent ban becomes one that expired in 1969.
 */
@DaisyStable
public data class Punishment(
    public val id: UUID,
    public val type: PunishmentType,
    public val target: Target,
    public val actor: Actor,
    public val reason: String,
    public val issuedAt: Instant,
    public val expiresAt: Instant?,
    public val scope: Scope,
    public val serverIssuedOn: String,
    public val silent: Boolean = false,
    public val active: Boolean = true,
    public val templateId: String? = null,
    public val escalationPoints: Int = 0,
    public val reportId: UUID? = null,
    public val revocation: Revocation? = null,
) {
    public val permanent: Boolean get() = expiresAt == null

    /**
     * Whether this is in force at [now].
     *
     * Compared at check time rather than read from the stored `active` column, so a missed expiry
     * sweep can never keep a player banned past their sentence. The column exists to make queries
     * indexable, not to decide the answer.
     */
    public fun isInForce(now: Instant): Boolean = active && revocation == null && (expiresAt == null || expiresAt.isAfter(now))

    public fun remaining(now: Instant): Duration? = expiresAt?.let { Duration.between(now, it).takeIf { d -> !d.isNegative } }

    public fun appliesOn(server: String): Boolean =
        when (scope) {
            is Scope.Global -> true
            is Scope.Server -> scope.name.equals(server, ignoreCase = true)
        }
}

/** How a punishment ended early. Punishments are never deleted, only revoked. */
@DaisyStable
public data class Revocation(
    public val by: Actor,
    public val at: Instant,
    public val reason: String? = null,
)
