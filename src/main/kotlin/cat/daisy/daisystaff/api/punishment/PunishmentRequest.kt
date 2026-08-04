package cat.daisy.daisystaff.api.punishment

import cat.daisy.daisystaff.api.DaisyStable
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * A punishment somebody has asked for, before anything has decided whether it happens.
 *
 * Validated in [init] rather than at issue time, so an impossible request cannot be constructed
 * and then carried around waiting to fail somewhere less obvious.
 */
@DaisyStable
public data class PunishmentRequest(
    public val type: PunishmentType,
    public val target: Target,
    public val actor: Actor,
    public val reason: String,
    public val duration: Duration? = null,
    public val scope: Scope = Scope.Global,
    public val silent: Boolean = false,
    public val templateId: String? = null,
    public val escalationPoints: Int = 0,
    public val reportId: UUID? = null,
    public val evidence: List<EvidenceDraft> = emptyList(),
) {
    init {
        require(reason.isNotBlank()) { "A punishment needs a reason" }
        require(duration == null || !duration.isNegative) { "A duration must not be negative" }
        require(duration == null || !duration.isZero) {
            "A zero duration is not a punishment. Use null for permanent."
        }
        require(!(type.instantaneous && duration != null)) {
            "${type.name} is instantaneous and cannot carry a duration"
        }
        require(!(type.blocksLogin && target.uuid == null && target.address == null)) {
            "${type.name} needs something to apply to"
        }
        if (type == PunishmentType.IP_BAN) {
            require(target.address != null) { "IP_BAN needs an address" }
        }
    }

    public val permanent: Boolean get() = duration == null

    public fun expiryFrom(issuedAt: Instant): Instant? = duration?.let(issuedAt::plus)
}

/** Evidence attached at issue time, before it has an id. */
@DaisyStable
public data class EvidenceDraft(
    public val kind: EvidenceKind,
    public val payload: Map<String, String>,
) {
    init {
        require(payload.isNotEmpty()) { "Evidence with no payload records nothing" }
    }
}

/**
 * What a piece of evidence is.
 *
 * No competing product stores evidence at all, so this is the differentiator -- and the reason
 * "why was this player banned" stays answerable after the staff member who knew has left.
 */
@DaisyStable
public enum class EvidenceKind {
    CHAT_LOG,
    COMMAND_LOG,

    /**
     * A URL and a hash, never bytes.
     *
     * Image data in the punishment database makes backups enormous and exports unusable, and the
     * operator already has better places to put files.
     */
    SCREENSHOT_URL,
    NOTE,
    EXTERNAL,
}

/** A DSL for building a request, so a call site reads as the sentence it is. */
@DaisyStable
public fun punishment(
    type: PunishmentType,
    block: PunishmentRequestBuilder.() -> Unit,
): PunishmentRequest = PunishmentRequestBuilder(type).apply(block).build()

@DaisyStable
public class PunishmentRequestBuilder internal constructor(
    private val type: PunishmentType,
) {
    public var target: Target? = null
    public var actor: Actor = Actor.Console
    public var reason: String? = null
    public var duration: Duration? = null
    public var scope: Scope = Scope.Global
    public var silent: Boolean = false
    public var templateId: String? = null
    public var reportId: UUID? = null

    private val evidence = mutableListOf<EvidenceDraft>()

    public fun target(
        uuid: UUID,
        name: String,
    ) {
        target = Target.Player(uuid, name)
    }

    public fun target(
        uuid: UUID,
        name: String,
        address: String,
    ) {
        target = Target.PlayerAndAddress(uuid, name, address)
    }

    public fun targetAddress(address: String) {
        target = Target.Address(address)
    }

    public fun evidence(
        kind: EvidenceKind,
        payload: Map<String, String>,
    ) {
        evidence += EvidenceDraft(kind, payload)
    }

    public fun chatLog(lines: List<String>) {
        evidence += EvidenceDraft(EvidenceKind.CHAT_LOG, mapOf("lines" to lines.joinToString("\n")))
    }

    internal fun build(): PunishmentRequest =
        PunishmentRequest(
            type = type,
            target = requireNotNull(target) { "A punishment needs a target" },
            actor = actor,
            reason = requireNotNull(reason) { "A punishment needs a reason" },
            duration = duration,
            scope = scope,
            silent = silent,
            templateId = templateId,
            reportId = reportId,
            evidence = evidence.toList(),
        )
}

/**
 * A configured reason preset.
 *
 * Typing a duration by hand is the exception rather than the rule -- every comparable product makes
 * templates the primary staff workflow, and a template is also what makes escalation possible at
 * all, since points have to come from somewhere.
 */
@DaisyStable
public data class PunishmentTemplate(
    public val id: String,
    public val display: String,
    public val type: PunishmentType,
    public val reason: String,
    public val duration: Duration?,
    public val category: String? = null,
    public val points: Int = 0,
    public val silent: Boolean = false,
    public val requireEvidence: Boolean = false,
    public val permission: String? = null,
) {
    init {
        require(id.isNotBlank()) { "A template needs an id" }
        require(reason.isNotBlank()) { "Template '$id' needs a reason" }
        require(points >= 0) { "Template '$id' cannot contribute negative points" }
        require(!(type.instantaneous && duration != null)) {
            "Template '$id' is a ${type.name} and cannot carry a duration"
        }
    }
}
