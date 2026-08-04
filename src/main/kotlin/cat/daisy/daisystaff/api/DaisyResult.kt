package cat.daisy.daisystaff.api

/**
 * The result of an operation that can fail for reasons a caller should handle.
 *
 * Mirrors Sculk's `SculkResult`, and is redeclared here because this module has zero dependencies
 * on purpose -- an integrator compiles against a small interface jar, not the framework.
 *
 * Absence uses a nullable return instead. A result that cannot fail should not be one.
 */
@DaisyStable
public sealed interface DaisyResult<out T> {
    @DaisyStable
    public data class Success<out T>(
        public val value: T,
    ) : DaisyResult<T>

    @DaisyStable
    public data class Failure(
        public val message: String,
        public val cause: Throwable? = null,
    ) : DaisyResult<Nothing>

    public companion object {
        @DaisyStable
        public fun <T> success(value: T): DaisyResult<T> = Success(value)

        @DaisyStable
        public fun failure(
            message: String,
            cause: Throwable? = null,
        ): DaisyResult<Nothing> = Failure(message, cause)
    }
}

/** The value, or `null` if this was a failure. */
@DaisyStable
public fun <T> DaisyResult<T>.getOrNull(): T? =
    when (this) {
        is DaisyResult.Success -> value
        is DaisyResult.Failure -> null
    }
