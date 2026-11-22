# M2 concept and learning integration — 21 November 2026

The controller keeps concept choices available at completed/accepted words. Selecting a concept appends its entire Unicode string with an explicit separator; it does not insert a surrogate or reset before the choice. Native controls and a cached, Android-shaped GL texture path support full emoji strings.

Completions traverse the full prefix subtree before ranking. Word and branch scoring share base frequency plus 10 × word uses plus 5 × previous-word transition count; ties are lexical. One controller records each transition. Learning-off and private fields disable both collecting and applying personal scores. Password/no-personalized-learning fields suppress suggestions and mask the composing display.

Settings now share the repository's preference file, with one-time migration of old settings. Erase clears saved and live learning; a generation guard prevents stale data from being written back. Saved preferences are excluded from backup/transfer configuration. No network permission is present.

Validation: 45 JVM tests and two actual Android 15 editor journeys passed. The concept journey checks food → pizza, deletion, love → heart (variation selector sequence), deletion, learning-off, erasure, new learning after erase, and password exclusion. See the logs/XML in this directory. Later gesture regressions are recorded with the next verification run.

A related visible defect was corrected: the distance-field pass stored linear distances but took their square root again, leaving a glow over entire glyph cells. Removed that extra root, reduced node scale, and kept the zoom camera in front of the sphere surface. Visual inspection and device profiling remain separate gates.

Limits: native emoji selection/deletion is verified; accurate concept targeting in flight needs usability evaluation. Multi-code-point family strings are tested through the controller, while Android deletion currently has a verified variation-selector case. Physical-device behavior, user study, and full release-readiness remain unverified.

Expanded verification, light/dark rendering captures, full concept textures and process-restart erasure checks are recorded in [current pilot evidence](../pilot/README.md).
