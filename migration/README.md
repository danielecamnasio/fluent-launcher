# Fluent Launcher – Launcher3 migration

This experimental branch preserves the working Fluent Launcher beta at `6aa5aefd01a7e3ad457f37f4c241150ae5654d93` and imports the public Launcher<3 source into the isolated project `migration/launcher3`.

- Uploaded APK: Launcher<3 2.2 (version code 24, target API 29).
- Public source available: 1.18, pinned to [upstream commit](https://github.com/jasonkung0211/launcher3/commit/0fe886d27dd987b895b54b7cc920c59a34433803).
- Original license notices and source are retained. The uploaded binary is not redistributed.
- Migration application ID: `app.fluentlauncher.migration`, distinct from the original application and current beta.
- Initial build configuration: Android 12+ minimum, compile/target API 36, Java 17, Gradle 8.13.
- Phase 1: import and compile the upstream launcher on the modern toolchain.
- Phase 2: resolve modernization, security and runtime issues on Android 12–16.
- Phase 3: port Fluent theme (light/dark and configurable accent), fixed dock, alphabetic drawer, favorites, widgets and user-provided icon pack.
- Phase 4: validate install, Home role, permissions, widget behavior and preference persistence; only then consider promoting the new engine.

The first experimental build is not a feature-complete replacement for the existing beta.
