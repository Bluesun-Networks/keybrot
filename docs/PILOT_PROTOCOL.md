> Historical flight prototype. The [one-finger keyboard strategy](../STRATEGY.md) supersedes this document.

# Flight pilot protocol

Use the pilot to decide whether Keybrot's single-finger flight is understandable and worth developing. The current build supports explicit text and concept input; it has not established a speed, accessibility or comfort advantage. The next external gate needs **two physical Android phones and five people who have not used Keybrot**. Emulator evidence cannot supply those results.

## Prepare the session

Record the build commit, APK SHA-256, phone model, Android version, display refresh rate and thermal/power state. Use a dedicated test profile with synthetic text. Install the debug APK using [development instructions](DEVELOPMENT.md). Keep another keyboard available through the Keyboard button.

Use the same theme, standard density, learning off and haptic intensity for the two layout conditions. Disable the debug overlay while timing tasks. In Keybrot settings, choose sphere or hallway and reopen the keyboard to apply it. Reduced motion removes camera advance, spawn travel and focus attraction; record its use and keep it consistent between layouts. Allow people to stop if motion is uncomfortable.

Recruit five new participants. Alternate the first layout: sphere for participants 1, 3, 5; hallway for 2, 4. Run both layouts on the same phone for each participant. Spread participants across both phones. Do not recruit, message or upload recordings automatically.

## Consistent introduction

Read: “Drag in the flight area to aim at a letter. Hold briefly to select it, then lift your finger. Keep confirms exactly what you typed; Accept chooses the displayed word. Space adds a space. Undo removes the last character. Clear removes the current unfinished text. Append adds the displayed emoji. ABC / Flight changes between flight and ordinary keys. Keyboard switches to another installed keyboard.”

Give two minutes of practice. Record requests for help after this introduction. A literal-key fallback is allowed, but record it separately; success entirely through the fallback does not prove that flight works.

## Matched tasks

Run these tasks in each layout, once initially and once again after practice. Start each task in an empty field. Use local drafts; do not send messages.

1. Plain field: enter `hello there` using flight, accepting predictions if desired.
2. Multiline field: deliberately type `hellx`, correct it to `hello`, add a new line and enter `and beach`.
3. Message draft: enter `food 🍕 hello`. Use the food branch to append pizza; continue typing after it. Delete the emoji and add it again in a separate attempt.
4. Literal fallback: enter `Zyqra42!` using ABC / Flight, Shift and 123 / abc.
5. Hide, reopen, move the cursor, select and replace text, then switch to another keyboard and back. Record any misplaced or duplicated text.

Before the participant session, separately verify `a an and he hello the there be beach Zyqra42!` in plain and multiline fields, at minimal and standard density. Verify More exposes omitted letters. Use synthetic `secret` for a password check; do not record real passwords or personal messages.

## Recording sheet

Copy one table per participant. Use anonymous IDs; keep any recordings outside the repository unless participants consent to their intended use.

| Field | Result |
| --- | --- |
| Participant / phone / build | |
| Layout order / settings | |
| Task / attempt / layout | |
| Time from first contact to final Keep | |
| Exact final output? | |
| Unintended selections / correction actions | |
| Literal fallback count / facilitator rescues | |
| Control, enjoyment, fatigue (1–5 each) | |
| Motion discomfort / stopped early | |
| Would use again? Why? | |

Record actual output separately for synthetic tasks. Ask which layout better conveys continuous flight and which is easier to recover in. Do not count a preference as an objective performance result.

## Performance and lifecycle

On each physical phone, capture a five-minute representative flight session per layout. Record idle with the keyboard visible, literal mode, hidden keyboard and resume behavior. Check light and dark host content. Use Android profiling tools to measure application/GPU work and scheduling; record the tool and method with the result.

The debug build emits text-free `KeybrotMetrics` messages. Capture only that tag:

```bash
adb -s DEVICE_SERIAL logcat -v time -s KeybrotMetrics:I '*:S' > flight-metrics.log
```

Every 600 active frames produces median and p95 frame **intervals**, plus a count over 16.7 ms. These intervals include scheduling, presentation and stalls; they are not GPU execution times. `selection_contact_ms` measures touch-down to selection dispatch, including aiming/dwell; it is not touch-to-visible-text latency. Measure visible response separately. Do not merge per-window percentiles into an alleged session percentile. Keep all windows and identify warmup, pauses and layout changes.

Proposed gate at a 60 Hz target: p95 application frame time ≤16.7 ms during representative five-minute sessions, no sustained slowdown and no hidden-keyboard rendering. Report slow-frame share and thermal conditions. The emulator does not establish this gate.

## Trust checks before wider use

- Learning on: accept two words; confirm one count for their transition.
- Learning off: type a synthetic phrase; personal counts must remain unchanged and ranking must ignore stored boosts. Switching learning off retains old saved data for a later opt-in.
- Erase: remove learned words in settings, restart the app and IME, and confirm old counts do not return. New learning may start if learning is enabled.
- Password and no-personalized-learning fields: no personal collection or application, no suggestions, no visible prefix or prefix-dependent flight ordering.
- Switch fields, hide/reopen and rotate the phone; verify text stays in the intended editor. Test keyboard replacement and process recreation.

## Decision gate

At least four of five participants should complete the message, correction and concept journey without facilitator rescue after instruction, with exact final output. Report flight completion separately from fallback completion. Investigate repeated control loss or discomfort even if the numeric target passes.

- Accurate, comfortable and worth repeating: select the layout, update strategy and begin M4's scoped alpha checklist.
- Works only with coaching or fallback: simplify the interaction/onboarding and rerun the failed tasks.
- Repeated control loss: revise steering/selection before adding vocabulary or effects.

No layout winner or release decision has been recorded yet. The hallway is a forward layout experiment with the same steering and selection as the sphere, not the complete infinite-hallway design. Parent emergence and down-to-forward interaction still need evaluation and refinement.
