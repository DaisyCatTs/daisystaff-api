# daisystaff-api

Interfaces for integrating with [DaisyStaff](https://docs.daisy.cat/daisystaff/).
**Generated** from the DaisyStaff repository — pull requests here cannot be accepted,
because the sources are produced by a build task and any edit would be overwritten.

This module is interfaces only. It contains no engine code, and depends on nothing:
not Bukkit, not Paper, not Sculk.

## Using it

```kotlin
repositories { maven("https://jitpack.io") }

dependencies {
    compileOnly("com.github.DaisyCatTs:daisystaff-api:1.0.0")
}
```

Resolve the running implementation through Bukkit's `ServicesManager`:

```kotlin
val api = server.servicesManager.load(DaisyStaffApi::class.java)
```

**Never relocate `cat.daisy.daisystaff.api`.** A relocated copy is a different `Class`
object, so the lookup above returns null with no error anywhere.

## Licence

Apache-2.0. The DaisyStaff engine itself is proprietary and is not in this repository.
