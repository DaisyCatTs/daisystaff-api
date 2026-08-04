package cat.daisy.daisystaff.api

/**
 * A stable part of the public API. Will not break within a major version.
 */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.BINARY)
public annotation class DaisyStable

/**
 * Public, but may change in any release. Integrators using this should expect to adjust.
 */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.BINARY)
public annotation class DaisyExperimental

/**
 * Visible for implementation reasons but not API. Excluded from the ABI dump, and no compatibility
 * is offered -- if you are outside DaisyStaff and reaching for this, the API is missing something
 * and that is worth reporting instead.
 */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.BINARY)
public annotation class DaisyInternal
