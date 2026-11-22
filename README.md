# Keybrot — The Mandelbrot Keyboard

**A 3D flight simulator for ideas.** Keybrot is an experimental Android keyboard (IME) exploring single-finger movement through letters, words and concepts.

The goal is continuous flight with the host conversation still visible. The current pilot offers a transparent sphere, a forward hallway experiment and explicit controls for committing text, correcting mistakes and choosing emoji.

## Project status and next steps

The current build is an experimental **reliable input pilot**. Explicit composition, correction, literal keys, full emoji insertion and learning controls have local automated coverage. Physical-phone performance and new-user usability remain open gates.

- [Visual project status report](reports/project-status.html) — current evidence and next decision, updated 21 November 2026.
- [Implementation plan](IMPLEMENTATION_PLAN.md) — milestone status and acceptance checks.
- [Input and learning contract](docs/INPUT_AND_LEARNING.md) — controls, ranking and privacy behavior.
- [Flight pilot protocol](docs/PILOT_PROTOCOL.md) — two-phone, five-person comparison.
- [Initial assessment](reports/initial-assessment.html) and [dictionary audit](reports/audit.json) — historical findings, preserved separately.

## How it works

1. **Steer and hold** in the transparent flight area to select a letter. Lift before selecting again. Sphere is the baseline; a hallway experiment is available in settings.
2. **Compose intentionally.** `he` stays unfinished while you continue to `hello`. Keep confirms exact text; Accept chooses the displayed completion. Neither inserts an implicit space.
3. **Correct and continue.** Undo removes one unfinished character or the last committed grapheme. Clear removes the unfinished text. Space adds a space. A quick upward swipe accepts the top visible prediction; downward swipe undoes.
4. **Choose a concept.** Enter `food`, press Keep, then Append 🍕. The full emoji is inserted with a separator, and you can continue typing. The same concept choices have full-string textures in flight.
5. **Use literal keys when needed.** ABC / Flight opens ordinary letters; Shift changes case, 123 / abc opens numbers and punctuation. Enter follows the host field's editor action. Keyboard opens Android's keyboard picker.

The vision remains continuous flight from letters into ideas. The hallway setting is a narrow layout experiment; a seamless infinite hallway and an enjoyable flight-only workflow still need validation.

## Architecture

The main-thread `InputController` owns unfinished text, explicit actions and learning. The service applies those actions to Android's editor and sends immutable snapshots to the renderer. Revision tokens reject stale or duplicate GL selections. Touch, physics and rendering share the GL thread.

- Kotlin, Android IME, OpenGL ES 3.0.
- SDF letters with contrasting outlines; full-string Android emoji textures.
- Sphere and hallway layouts with the same actions and dictionary.
- Complete-subtree ranking, local frequency/context learning and explicit erasure.
- Text-free timing measurements in debug builds. A 60 FPS target is not a measured phone result.

## Building

See the [verified development setup](docs/DEVELOPMENT.md) for JDK/SDK requirements, checks, emulator setup and CI.

```bash
# Clone
git clone https://github.com/Bluesun-Networks/keybrot.git
cd keybrot

# Build debug APK
./gradlew assembleDebug

# Install on device
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Setup on Device

1. **Settings → System → Languages & Input → On-screen keyboard**
2. Enable **"Keybrot Keyboard"**
3. Open any text field, switch to Keybrot via keyboard selector

## Development Notes

- **Updating the IME:** Reinstall the debug APK, restart the app/service, and reselect Keybrot if needed. See the verified setup guide; version bumps are for releases, not every debug build.
- **Debug Overlay:** Configurable in settings; timing logs are emitted only in debug builds. Private fields suppress composing text and suggestions.
- **Physics Tuning:** All constants in `DivePhysics.kt` companion object are adjustable.

## Project Structure

```
app/src/main/java/com/zooptype/ztype/
├── engine/          # OpenGL renderer, IME service, shaders, SDF atlas
├── input/           # Single composition owner, privacy policy, immutable snapshots
├── metrics/         # Bounded, text-free frame interval summaries
├── trie/            # HybridTrie, TrieNode, TrieNavigator
├── physics/         # DivePhysics (camera, velocity, magnetism, zoom)
├── gesture/         # GestureProcessor (swipe up/down, touch delegation)
├── node/            # SphereNode, NodeLayoutEngine (sphere / hallway)
├── theme/           # ThemeEngine (Cyber, Glass, Solarized)
├── haptics/         # HapticEngine (contextual vibrations)
├── debug/           # DebugOverlay (FPS, vectors, trie state)
├── persistence/     # UserDataRepository, SyncInterface
└── settings/        # ZTypeSettingsActivity
```

## License

Licensed under AGPL-3.0. See [LICENSE](LICENSE).
