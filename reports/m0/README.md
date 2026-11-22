# M0 — Reproducible local baseline

Verified 21 November 2026 on branch `codex/m0-baseline`, following planning commit `9df9378`. This directory is part of the same change as the small fixes described below; the containing Git commit identifies the tested implementation. See [development setup](../../docs/DEVELOPMENT.md) and [implementation plan](../../IMPLEMENTATION_PLAN.md).

## Result

**Local build and emulator baseline established.** A clean-output build passed all 32 unit tests (none skipped), produced a debug APK, and completed lint with **0 errors and 37 warnings**. CI is configured but has not been pushed or executed on GitHub. This is not a release-readiness or device-performance claim.

Command:

```bash
./gradlew clean testDebugUnitTest assembleDebug lintDebug --continue --console=plain
```

See [final build log](final-build.log), [machine-readable results and APK hash](results.json), [trie test results](TEST-com.zooptype.ztype.trie.HybridTrieTest.xml), [physics test results](TEST-com.zooptype.ztype.physics.DivePhysicsTest.xml), and [lint findings](lint-results.xml). The APK remains at `app/build/outputs/apk/debug/app-debug.apk` and is intentionally excluded from Git. Reports are retained here; normal generated build output remains ignored.

## Environment

| Component | Observed version |
| --- | --- |
| Host | Omarchy Linux x86_64, hardware virtualization available |
| JDK | Eclipse Temurin 17.0.21.1+2 |
| Gradle / AGP / Kotlin | 8.11.1 / 8.7.3 / 2.1.0 |
| Android compile / target / min SDK | 35 / 35 / 26 |
| Build tools | 34.0.0 |
| SDK command-line tools | 19.0, Google build 13114758 |
| Platform tools | 37.0.3 |
| Emulator | 37.3.10.0, build 16970787 |
| AVD | keybrot_m0_api35, Pixel 6 profile, 1080 × 2400, 420 dpi |
| System image | Google APIs Android 15 / API 35, x86_64, revision 9 |
| Image fingerprint | google/sdk_gphone64_x86_64/emu64xa:15/AE3A.240806.043/12960925:userdebug/dev-keys |
| Graphics | SwiftShader software rendering, headless emulator |

JDK and SDK were installed in user-owned tool directories. No global shell configuration, system Java selection or personal-phone keyboard setting was changed. The dedicated emulator was shut down after testing.

## Findings corrected during baseline work

1. **Existing test failure:** next-letter predictions ranked an intermediate letter's own zero frequency instead of its reachable word frequencies. Using subtree frequency restores the existing test's documented behavior. See [initial build failure](initial-build.log). Broader personalized top-k ranking remains M2 work.
2. **False-positive tests:** removed the unconditional `or true`, required nonzero starting velocity before checking decay, asserted an actual selection threshold, tightened radius reduction, and checked exact bigram counts, boost ordering and subtree totals. The suite still has 32 tests; it is more meaningful but does not cover the whole IME.
3. **Invisible renderer:** the emulator rejected both shaders because a leading newline put `#version` on line two. Normalize the Kotlin multiline source before compilation. See [captured shader errors](initial-shader-failure.log). After the change, the renderer and HUD became visible and no shader errors or fatal app exceptions appeared in the captured app log.
4. Added a checksum for the pinned Gradle distribution, a pinned-action CI workflow, verified setup instructions, and corrected the README's license placeholder and every-debug-build version-bump advice.

## Observed emulator session

The app was installed with `adb install -r`, enabled and selected as the IME, and launched into its settings test field. No external account or personal data was used.

| Check | Observation | Evidence |
| --- | --- | --- |
| Activation and rendering | Keybrot's input window and HUD rendered over the host settings screen after the shader fix. | [Keyboard open](keyboard-open.png) |
| Host visibility | The host screen remained visible through portions of the IME. Large opaque glyph blocks remain, so uniform visual transparency is not established. | [Keyboard open](keyboard-open.png) |
| Held focus selection | A 1,200 ms stationary touch at (540, 1200) selected a node. The actual host EditText contained `l`; this was not injected with `input text`. | [After selection](after-selection.png), [host UI hierarchy after hiding](after-selection.xml) |
| Hide | Android Back hid the IME; `dumpsys input_method` reported `mInputShown=false`. The host retained `l`. | [Keyboard hidden](keyboard-hidden.png) |
| Reopen | Tapping the test field reopened the renderer. The host text remained, while navigation reset to root, consistent with current session behavior. | [Reopened](keyboard-reopened.png) |
| Switch app | Home followed by launching Android Settings hid the input view without a fatal app exception in the captured log. | [Other app](other-app.png), [app log](app-logcat.txt) |

This was a focused smoke check, not a full end-to-end typing suite. It did not prove word commit, emoji input, meaningful steering accuracy, every lifecycle transition or physical-phone compatibility. The APK installed for this check contains the same application-code changes as the final clean build; a later Gradle comment edit does not change app behavior.

## Remaining issues and next actions

- **Rendering quality:** large partly opaque blocks, clipping, and weak contrast over the light host app are visible. Investigate the SDF texture/shader output and node sizing before a user pilot. Do not describe the visual result as polished or fully transparent.
- **Performance:** HUD samples in the screenshots show roughly 15–21 FPS under software emulation. They are neither frame-time measurements nor evidence of 60 FPS on phones. Keep M3's physical-device performance gate open.
- **Input correctness:** forced prefix commits, correction semantics and cross-thread selection handling remain the first M1 work.
- **Settings integration:** the settings activity writes default SharedPreferences, while the service's repository reads `keybrot_user_data`. Align the storage paths and verify settings take effect, especially learning-off, in M2; do not assume the current toggles control the running IME.
- **Lint:** 21 unused resources, 7 dependency-version suggestions, 4 hardcoded-text warnings, and one each for redundant label, obsolete SDK check, monochrome launcher icon, custom-view constructor and clickable-view accessibility. No warnings were suppressed. Prioritize the touch accessibility finding with the interaction work; dependency upgrades are separate changes.
- **CI:** workflow source is added, and the equivalent build command passed locally. Its first GitHub run and artifact upload remain unverified until pushed.
- **Reproducibility boundary:** verified a clean-output rebuild in this checkout, not an independent fresh machine. Tool bootstrap is documented; a fresh hosted CI run is the next independent confirmation.

**Next step:** M1.1/M1.2 — one input-state owner, explicit continuation versus commit, and predictable undo. Include the newly observed rendering and settings defects in the pre-pilot backlog.
