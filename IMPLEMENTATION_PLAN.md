> Historical flight prototype. The [one-finger keyboard strategy](STRATEGY.md) supersedes this document.

# Keybrot implementation plan

Created 21 November 2026. Status: M0–M2 have local build/editor evidence. M3 comparison tooling is implemented; its physical-device and five-person evaluation is blocked on access to phones and participants. Hosted CI execution remains pending.

Based on the [current status report](reports/project-status.html), the [initial assessment](reports/initial-assessment.html) of source `69a60b0`, and subsequent local verification. See [M0](reports/m0/README.md), [M1](reports/m1/README.md), [M2](reports/m2/README.md) and [current pilot evidence](reports/pilot/README.md). Original findings below are historical, not current defects.

## Goal and product direction

Make text input feel like a single-finger flight through ideas: steer, focus, dive, compose, and move naturally from words into concepts. Preserve recursive parent-to-child transitions, transparent presentation, responsive motion, and meaningful haptics.

The next deliverable is a **reliable input pilot**: a person can enter a message, correct a mistake, choose a concept, and continue typing without losing control. This is a step toward the original ambitious experience, not a claim of everyday-keyboard readiness.

The strategy's infinite hallway remains the intended experience. Use the existing sphere as the working baseline while fixing input correctness, then compare a forward-motion layout against it. Make the final spatial-design decision with observed usability and performance evidence.

## Original baseline and evidence limits

- The initial snapshot had 20 Kotlin production files, 1,006 bundled dictionary words, 10 concept suites containing 47 entries, and 32 declared unit tests.
- The source review found unconditional word completion, incomplete concept selection/rendering, competing input-state mutation paths, incomplete literal input, and inconsistent learning/ranking behavior.
- The static dictionary audit found 335 words with a shorter dictionary word as a proper prefix. The original auto-commit interrupted their direct letter paths; this is not a measured failure rate for all autocomplete routes.
- The previous build attempt stopped because Java was unavailable. Compilation and editor behavior are now verified locally; physical-phone performance and usability are still not established.
- The original four implementation briefs are design references. This plan is the current order of execution; existing features must be verified rather than treated as completed solely because code exists.

## Execution order

`M0 baseline → M1 dependable input → M2 expressive pilot → M3 flight validation → M4 wider alpha`

Use small, reviewable changes. Each milestone closes with evidence from its acceptance checks, an updated status report, and a recorded decision. Do not mark a milestone complete based only on implementation. Timing estimates should follow the baseline build and first integration checks.

| Milestone | Outcome | Dependency | State |
| --- | --- | --- | --- |
| M0 | Reproducible build and observed IME session | None | Local baseline verified; hosted CI pending |
| M1 | Exact text entry with predictable correction and commit | M0 | Verified in local logic and Android editor checks |
| M2 | One complete concept journey with trustworthy learning controls | M1 | Local integration verified; broader device trust checks remain |
| M3 | Evidence for the spatial interaction and performance targets | M2 | Tooling and layout experiment ready; physical/user gate open |
| M4 | Broader Android keyboard alpha | M3 go decision | Deferred |

## M0 — Establish the baseline

**Purpose:** make failures reproducible before changing the interaction.

**21 November result:** clean-output build passed 32 tests, produced an APK, and completed lint (0 errors, 37 warnings). An Android 15 emulator showed rendering, host visibility, a real `l` selection, hide/reopen and app switching. Corrected a branch-ranking test failure and a shader startup failure. [Evidence and limitations](reports/m0/README.md). CI is configured, not yet run remotely; physical-device performance and visual quality remain unverified.

- [x] Set up JDK 17 and Android SDK platform 35 plus the build tools required by the existing Gradle configuration. Record the actual environment; avoid unrelated dependency upgrades.
- [x] Run `./gradlew testDebugUnitTest assembleDebug lintDebug`. Investigate failures and retain results. Do not weaken tests or lint merely to obtain a green build.
- [x] Install the debug APK on a phone or emulator and record an initial keyboard session, including activation, host app visibility, a selection, hide/show, and app switching.
- [x] Add repeatable CI for unit tests, debug compilation and lint once the local procedure works. Keep device checks separate from pure logic checks.
- [x] Update setup documentation with the procedure actually verified. Reconcile public Keybrot naming and the README license placeholder with the license file; defer package renaming.

**Acceptance:** a clean checkout can produce an APK and test/lint results using the documented steps; an observed IME session establishes the real baseline. Record device model, OS, commit, commands and artifacts. If no device is available, compilation can finish but the device gate remains open.

**Primary files:** Gradle configuration, test sources, `README.md`, `GETTING_STARTED.md`, future CI configuration.

## M1 — Make text entry dependable

**Purpose:** make user intention, rather than dictionary structure or event timing, determine committed text.

**Local evidence:** explicit actions and immutable rendering snapshots landed in `b748812`. The latest [pilot evidence](reports/pilot/README.md) adds real-editor checks for both densities, the word corpus, cursor/selection replacement, emoji, settings and both flight layouts. This does not establish usability or all host-app behavior.

### M1.1 — One owner for input state

- [x] Introduce explicit input actions such as letter selection, accept candidate, commit literal text, undo, clear composition, select concept, and editor action. Carry stable node identities and full strings where appropriate.
- [x] Dispatch selection and touch actions to a single owner of composition, trie navigation, and host-editor updates. Give rendering immutable snapshots; establish an explicit ownership boundary for physics too.
- [x] Remove the competing consumption of pending selections. Ignore stale actions after a session reset and prevent a swipe from also committing a pending dive unintentionally.
- [x] Test exactly-once selection and deterministic ordering around swipes, cancellation, hide/show and editor switches.

**Primary files:** `ZTypeIMEService.kt`, `GestureProcessor.kt`, `ZTypeRenderer.kt`, `TrieNavigator.kt`, `DivePhysics.kt`.

### M1.2 — Separate word completion from continuation

- [x] Treat an end-of-word as an available completion, not an automatic reset. Preserve letter children and concept children at terminal words.
- [x] Make the accepted candidate visible before it is committed. Keep accepting a prediction distinct from committing the exact typed text.
- [x] Give undo a single-character composition behavior; keep clearing the whole word a separate action. Keep trie state, displayed prefix and host composition synchronized.
- [x] Define spacing rules explicitly so committing a word or concept does not silently insert unwanted spaces in punctuation or non-prose fields.

**Regression cases:** `a / an / and`, `he / hello`, `the / there`, `be / beach`; undo then continue; commit an exact prefix instead of its suggested completion; commit once at the intended time. Exercise the controller/service path, not only trie navigation in isolation.

### M1.3 — Keep all intended input reachable

- [x] Provide an explicit literal-input route for unknown names and words, digits, punctuation, capitalization, spaces and basic editor actions.
- [x] Keep omitted choices accessible at low node density through a visible “more” or equivalent navigation action. Density changes must not change what users are able to type.
- [x] Ensure a user can switch to another installed keyboard when a task exceeds pilot scope.
- [x] Define behavior for cursor moves, selections and editor changes; do not continue applying stale composition after the host context changes.

**M1 acceptance:** enter a fixed corpus containing the regression words, an unknown name, a number and a punctuated sentence; correct a deliberate typo; verify exact output in a plain text field and multiline editor. Test minimal and standard density. No forced early commits, dropped selections or duplicate text. Publish the corpus and results with the milestone evidence.

## M2 — Complete the expressive pilot

**Purpose:** connect the distinctive text-to-concept promise and make learning behavior trustworthy before outside use.

**Local evidence:** full-string concept actions and textures, grapheme deletion, shared settings, complete-subtree ranking and learning policy are implemented. [M2 evidence](reports/m2/README.md) records the initial checks; [pilot evidence](reports/pilot/README.md) records expanded verification. See the [learning contract](docs/INPUT_AND_LEARNING.md).

### M2.1 — A complete concept journey

- [x] Keep concepts reachable when a trigger word is complete. Show whether the selected concept appends to or replaces the trigger text; default pilot behavior should be explicit append after word acceptance.
- [x] Select concepts by identity, carry their full strings, and render emoji using a texture/glyph path capable of representing the full selected sequence.
- [x] Implement and verify `food → pizza emoji → continue typing` before expanding concept coverage.
- [x] Support deletion of the selected emoji as one user-perceived character, including multi-code-point cases in the regression corpus.

**Primary files:** `TrieNode.kt`, `TrieNavigator.kt`, `NodeLayoutEngine.kt`, `ZTypeRenderer.kt`, `SDFFontAtlas.kt`, service action handling.

### M2.2 — Coherent ranking and learning

- [x] Define one documented scoring policy for completions and navigation suggestions. Retrieve the actual highest-scoring candidates rather than truncating map traversal before ranking.
- [x] Record each word transition once, under one owner. Verify frequency and context changes affect intended suggestions.
- [x] Aligned settings storage with the repository used by the IME and verified learning controls in Android tests. Layout, density and theme reads share that storage; physical haptic feel remains in M3.
- [x] Make learning-off stop collection, application of personalization and persistence according to an explicit user-facing contract.
- [x] Clear both in-memory and stored learning data. Confirm old state cannot be saved back after erasure.
- [x] Use editor metadata to disable learning in sensitive fields. Review backup behavior for learned data and document the chosen policy.

**Primary files:** `HybridTrie.kt`, `TrieNode.kt`, `TrieNavigator.kt`, `UserDataRepository.kt`, `ZTypeIMEService.kt`, settings and manifest.

**M2 acceptance:** the message/correction/concept journey works end to end, including returning to letters. Ranking finds a highest-scoring candidate beyond the former traversal cutoff. One transition yields one count. Learning-off, erase, restart and sensitive-field tests show no unintended learned-data updates. Verify text in host applications, not only the overlay.

## M3 — Prove the flight experience

**Purpose:** validate the project's original interaction and visual ambitions on top of correct input.

**Prepared:** text-free frame-interval summaries, contact-to-selection timing, sphere/hallway switch, reduced motion, light/dark captures and a [pilot protocol](docs/PILOT_PROTOCOL.md). Emulator timing is diagnostic only. No participant results or physical-phone performance claims have been recorded.

### M3.1 — Instrument and tune the baseline

- [x] Corrected oversized/opaque glyph cells, alpha blending and light-host contrast; captured both layouts on light and dark emulator hosts. Physical-display readability remains a pilot observation.
- [ ] Record frame-time distributions, slow frames, touch-to-selection time and unintended selections on at least two Android devices. Include a sustained session and idle/hide behavior.
- [ ] Measure focus stability, repeated targeting and recovery. Check whether touch-event rate or display refresh rate changes steering and selection behavior.
- [ ] Profile allocation, per-frame sorting, GL state lookup and lifecycle handling before optimizing. Check transparency over both light and dark host content.
- [x] Corrected steering dependence on frame/touch-event rate with regression tests; added reduced motion and fixed intensity application. Further tuning depends on the physical pilot.

**Proposed performance gate:** on named target devices at a 60 Hz target, p95 application frame time at or below 16.7 ms during a five-minute representative session, with no sustained slowdown or idle rendering problem. Report measurement method, slow-frame share and observed limits. This threshold is a proposed goal, not an existing result.

### M3.2 — Compare sphere with forward motion

- [x] Built a narrow hallway-layout experiment behind a setting, sharing actions, language model and task corpus; both layouts select once per held contact in Android tests.
- [ ] Preserve emergence from the selected parent's position. Evaluate the intended down-to-forward gesture without conflating steering and commit gestures.
- [ ] Compare the sphere and hallway with matched tasks, alternating presentation order to reduce order effects.
- [ ] Record completion time, errors, correction effort, motion comfort and which design better conveys continuous flight. Document the selected design and update strategy/README together.

### M3.3 — Formative pilot and decision

- [ ] Recruit five new users for a short, observed session after M2's trust checks pass. Use plain text, messaging and multiline tasks across the target devices; use synthetic text for sensitive-field checks.
- [ ] Give brief consistent instruction, then ask for a message, a correction, an intentional concept and further typing. Record facilitator rescue and first/repeated task performance.
- [ ] Ask about control, enjoyment, fatigue, motion discomfort and willingness to use it again. Do not infer an accessibility or speed advantage from this small study.

**Proposed usability gate:** at least four of five participants complete the core journey without facilitator rescue after instruction, with exact final output. Investigate every repeated control-loss or discomfort pattern. This is a formative checkpoint, not statistical product validation.

**Decision:**

- Reliable and enjoyable: continue to M4 and expand the chosen layout.
- Enjoyable only with coaching: simplify interaction/onboarding and repeat the targeted study, or narrow the product to an expressive input tool.
- Repeated loss of control: revise steering/selection and rerun the same tasks before adding content or effects.

## M4 — Expand toward an everyday keyboard

Only begin after the pilot supports the interaction. Write a release checklist for the chosen supported scope before calling this a general keyboard.

- [ ] Broaden numbers, symbols, capitalization, editor actions, cursor/selection operations and field-specific input behavior.
- [ ] Test Unicode and grapheme editing, accessibility semantics, low-motion behavior, one-handed use and readable contrast.
- [ ] Exercise OS/device variation, landscape, resizing, hide/resume, process recreation and keyboard switching.
- [ ] Improve onboarding, settings clarity, recovery guidance and supported-language documentation.
- [ ] Expand vocabulary and concepts with regression coverage and measured ranking quality.
- [ ] Add deeper visual polish only within the verified performance budget; make costly effects optional.
- [ ] Prepare release artifacts, license notices, privacy/learning explanation, known limitations and a feedback loop.

**Acceptance:** every supported workflow in the release checklist has recorded device results; unresolved issues are explicitly scoped and communicated. The pilot gates alone do not establish release readiness.

## Next executable work

The first slice and local concept integration are complete. Use the [pilot protocol](docs/PILOT_PROTOCOL.md) when two physical Android phones and five new users are available. Record device measurements and participant observations before selecting a layout or beginning M4. The hallway currently changes layout; seamless forward travel and a down-to-forward gesture are not established.

Remote CI execution also remains pending publication of the local branch. It is separate from the human/device gate; do not report configured CI as a completed hosted run.

## Deferred work

Cloud sync, Room migration solely for scale, extra themes, particle trails, motion blur, large vocabulary expansion, package renaming and broad language support are deferred until a measured need or milestone justifies them. Preserve extension points, but do not let these tasks displace input correctness and the flight experience.

## Maintaining the plan

For each milestone, record the commit, what changed, automated results, device/OS details, observed behavior, remaining limitations and the next decision. Link that evidence from this file and refresh the HTML report when the underlying status changes. Keep failed or unavailable checks visible.

The report, plan, implementation and evidence are saved project artifacts. Local correctness checks support the pilot build; physical-device evaluation and the user study remain the next gate. Do not substitute additional features for that evidence.
