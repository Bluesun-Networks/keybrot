# Building and checking Keybrot

This is the current development setup. The original `GETTING_STARTED.md` remains a design/architecture reference. For observed results and limitations, see [M0 evidence](../reports/m0/README.md).

## Required tools

- JDK 17 (Temurin 17.0.21.1+2 used for the baseline).
- Android SDK command-line tools 19.0 (Google download build `13114758` used here).
- SDK platform `platforms;android-35`, `build-tools;34.0.0`, and `platform-tools`.
- The checked-in Gradle wrapper: Gradle 8.11.1, Android Gradle Plugin 8.7.3, Kotlin 2.1.0. Do not install a separate Gradle version.

Official references: [command-line tools download](https://developer.android.com/studio#command-line-tools-only), [SDK package installation](https://developer.android.com/tools/sdkmanager). Follow the SDK package license prompts during setup.

Set `JAVA_HOME` to your JDK installation and `ANDROID_HOME` to your SDK root. Add the JDK `bin`, SDK `platform-tools` and versioned command-line tools `bin` directories to the current shell's PATH. These can be session-local; no global shell changes are required.

On the machine used for M0, Java was installed with `mise install java@temurin-17`. The SDK is under `~/.local/share/keybrot/android-sdk`:

```bash
export JAVA_HOME="$(mise where java@temurin-17)"
export ANDROID_HOME="$HOME/.local/share/keybrot/android-sdk"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/19.0/bin:$PATH"

sdkmanager 'platform-tools' 'platforms;android-35' 'build-tools;34.0.0'
java -version
./gradlew --version
```

Use your own installed JDK/SDK paths on other machines. No absolute machine paths or SDK binaries belong in Git. Gradle's wrapper distribution is SHA-256 verified by `gradle-wrapper.properties`.

## Local checks

From the repository root:

```bash
./gradlew testDebugUnitTest assembleDebug lintDebug --continue --console=plain
```

For a clean-output rebuild:

```bash
./gradlew clean testDebugUnitTest assembleDebug lintDebug --continue --console=plain
```

`--continue` lets independent build/lint tasks finish if tests fail; a failed check still makes the command fail. Do not skip tests or suppress lint errors to obtain a passing build.

Outputs:

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Unit-test HTML: `app/build/reports/tests/testDebugUnitTest/index.html`
- Unit-test XML: `app/build/test-results/testDebugUnitTest/`
- Lint report: `app/build/reports/lint-results-debug.html` (XML alongside it)

The [Android baseline workflow](../.github/workflows/android.yml) runs equivalent checks on pushes to `main`/`codex/**`, pull requests and manual dispatch. It retains APK and reports for 14 days, including results from failed jobs. Device behavior is a separate check; this workflow does not certify rendering or usability.

## Dedicated emulator

The baseline uses an Android 15 / API 35 Google APIs x86_64 image and the Pixel 6 hardware profile. KVM must be available for accelerated Linux emulation.

```bash
sdkmanager 'emulator' 'system-images;android-35;google_apis;x86_64'
export ANDROID_AVD_HOME="$HOME/.local/share/keybrot/avd"
mkdir -p "$ANDROID_AVD_HOME"
printf 'no\n' | avdmanager create avd \
  --name keybrot_m0_api35 \
  --package 'system-images;android-35;google_apis;x86_64' \
  --device pixel_6 \
  --path "$ANDROID_AVD_HOME/keybrot_m0_api35.avd"

"$ANDROID_HOME/emulator/emulator" -avd keybrot_m0_api35 \
  -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect
```

Keep the emulator command running in another terminal; omit `-no-window` for an interactive window. Use the same `ANDROID_AVD_HOME` for creation and launch. Record actual emulator/image revisions because unversioned SDK package names can resolve to newer revisions later.

In the working terminal:

```bash
adb devices -l
adb -s emulator-5554 shell getprop sys.boot_completed
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell ime enable com.zooptype.ztype/.engine.ZTypeIMEService
adb -s emulator-5554 shell ime set com.zooptype.ztype/.engine.ZTypeIMEService
adb -s emulator-5554 shell am start -n com.zooptype.ztype/.settings.ZTypeSettingsActivity
```

Replace `emulator-5554` with the serial from `adb devices`. On a personal phone, enable and choose Keybrot through Android's keyboard settings instead of changing the default with unattended commands.

Focus **Try Keybrot here**. Check dragging, flick inertia, tapping L, word completion, downward reset, a held upward swipe, the dimmed dismissal area, reopening and switching apps.

For updates, install with `adb install -r`, restart the app/service and reselect the IME if necessary. Force-stop switched the default away from Keybrot in this emulator, so reselecting was necessary. A version bump is not required for every local debug build; increment versions intentionally for releases. Recheck rendering after replacing the APK.

Stop the dedicated emulator when finished:

```bash
adb -s emulator-5554 emu kill
```

## Actual editor regression checks

Use a dedicated emulator or test profile. This suite installs a debug-only host, switches the default IME, changes test settings and clears synthetic learning data. It is not intended for a personal keyboard profile. Each journey restores the previous default IME.

```bash
./gradlew testDebugUnitTest assembleDebug lintDebug connectedDebugAndroidTest --continue --console=plain
```

The instrumented journeys inspect text in real Android editor fields. They cover sphere selection, completion, reset, the mode wheel, phrase boards, dismissal, literal input, cursor replacement, emoji, learning and privacy. Test result XML is under `app/build/outputs/androidTest-results/connected/debug/`. The debug-only InputTestActivity is excluded from release builds.

Connected tests may uninstall the app afterward. Reinstall the generated APK for manual checks. Measure typing accuracy, speed, fatigue and comfort on physical phones separately.

## English dictionary

Run `python3 tools/build_english.py` from the project root to regenerate the supplement and its notices after updating the core dictionary, concept triggers or word sources. The script downloads pinned, checksum-verified inputs. Both outputs are checked in. Builds and the installed keyboard require no dictionary download.

The source lists are SCOWL's large US and UK spellings and SymSpell's English frequency dictionary. The generator folds case, keeps ASCII alphabetic spellings of two or more letters, skips all-caps abbreviations, adds selected contractions and mobile terms, and excludes the core words and concept triggers. See [source attribution and licenses](../app/src/main/assets/english-notices.txt).

The `KBD1` file starts with the four-byte signature and a big-endian 32-bit entry count. Each of the next count + 1 big-endian integers stores a byte offset in the upper 24 bits and a score in the low 8 bits. The final offset marks the end of the sorted, concatenated ASCII spellings. Offsets are relative to the start of this text.
