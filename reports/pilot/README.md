# Current pilot evidence — 21 November 2026

The input pilot has local correctness evidence. M3's physical-device performance and five-person usability gates remain open. No release or final layout decision is implied.

## Build and environment

Source: the application commit recorded in `source-commit.txt`. The branch is `codex/m0-baseline`; earlier milestones are documented under `reports/m0`, `reports/m1` and `reports/m2`.

- Temurin JDK 17.0.21.1+2; Gradle 8.11.1; AGP 8.7.3; Kotlin 2.1.0.
- SDK platform 35, build-tools 34.0.0, platform-tools 37.0.3.
- Android 15 / API 35 Google APIs x86_64 image revision 9, Pixel 6 hardware profile, 1080 × 2400, 420 dpi; SwiftShader software rendering with KVM.
- Only the dedicated emulator was connected. No physical-phone measurements or participant sessions were performed.
- APK checksum: [apk-sha256.txt](apk-sha256.txt). Build the APK using [development instructions](../../docs/DEVELOPMENT.md); generated binaries remain outside Git.

## Automated results

`testDebugUnitTest lintDebug connectedDebugAndroidTest --continue --console=plain` passed: **52 JVM tests and four Android journeys**, zero failures/skips. See [verification.log](verification.log), [JUnit results](junit/) and [Android XML](android-tests.xml).

| Journey | Assertions in real Android fields |
| --- | --- |
| Literal input and field changes | `he` remains composing; typo correction produces `hello`; exact `hello there zyqra42!`; multiline `and\n`; text survives field changes |
| Concepts and learning | `food 🍕`, full emoji deletion, `food love ❤️`, variation-selector deletion, one food count, learning-off, erasure, new learning and password exclusion |
| Corpus and cursor replacement | `a an and he hello the there be beach Zyqra42!` at minimal and standard density; composition finishes when selecting prior text, and replacement preserves surrounding text |
| Flight hold | Exactly one letter per held contact in sphere/hallway, on both light and dark hosts |

The UI corpus uses the literal route to isolate text correctness; it does not prove flight-only message completion. Pagination preserves all letters in a controller regression. Gesture regressions cover cancel, stale revisions and swipe/dive exclusivity. Steering regressions compare a fixed drag at 30 and 120 updates/second and verify accumulated events. Ranking tests include a top candidate beyond the former traversal cutoff.

A subsequent build/unit/lint run plus targeted concept journey passed after adding the visible settings explanation and a GL concept screenshot. See [concept-final.log](concept-final.log) and [concept-final.xml](concept-final.xml). Lint: **0 errors, 45 warnings**, with categories saved in [lint-summary.json](lint-summary.json). Warnings include unused resources, hardcoded UI text, dependency update notices, a redundant label, an SDK check and a view-constructor warning; they have not been suppressed to obtain a green result.

A standalone instrumentation rerun while Keybrot was already selected required rebinding the restarted target process as the IME. The harness now switches through another installed keyboard before rebinding, and exposes the IME window before every journey. The independent concept run passed. [Restart check](restart-check.txt) then verified that settings erasure survived process restart and another persistence operation.

Final source verification: [final-build.log](final-build.log) records a passing build, unit and lint check for the committed application. [final-android-runner.log](final-android-runner.log) records all four final Android journeys finishing with `OK (4 tests)` after the harness fixes. The host Gradle client for that last combined run terminated with exit 143 and disconnected after 56 seconds; its summary was cancelled, while the device runner continued to completion. The interrupted client log is retained separately. The earlier complete Gradle run and XML are also preserved above; the final Android result comes from the device runner log, not that cancelled summary.

## Rendering inspection

- [Sphere, light host](sphere.png) and [hallway, light host](hallway.png).
- [Sphere, dark host](sphere-dark.png) and [hallway, dark host](hallway-dark.png).
- [Complete emoji textures in flight](concept-flight.png), [pizza in host text](concept.png), and [synthetic private field](private.png).

The captured glyphs have transparent backgrounds and contrasting outlines. The original whole-cell glow was caused by applying a square root to already-linear distance values. Reduced glyph scale, a camera that stays in front of the node surface, and separate alpha blending address the visible baseline defects. Full-string Android emoji textures show the food choices in the hallway.

These screenshots establish rendering on this emulator. They do not establish readability on different displays, accurate flight targeting or motion comfort. The report itself was visually inspected at desktop and narrow widths; its relative links were checked.

## Diagnostic timing only

[emulator-metrics.log](emulator-metrics.log) contains a short software-emulator sample, not a five-minute phone benchmark. One 600-frame visible-idle sphere window with the debug overlay enabled measured median **38.21 ms**, p95 **42.10 ms**, and **599/600** intervals over 16.7 ms. This misses the proposed 60 Hz target in this environment. Intervals include scheduling and rendering and are not GPU execution times. The sample should guide profiling, not a phone performance claim.

The four automated layout holds logged contact-to-selection durations of 789–792 ms. These include intentional dwell and do not measure visible response latency or a person's aiming time. There is no sphere/hallway performance winner from these observations.

## Next gate

Use the [pilot protocol](../../docs/PILOT_PROTOCOL.md) on two physical phones with five new users. Record sustained timing, unintended selections, exact output, fallback, rescue, repeat-task time, comfort and willingness to use again. Keep M4 deferred until those results support expanding the chosen interaction. Hosted CI is configured but has not been run remotely.
