# Input and learning contract

Keybrot is an experimental English input pilot with 1,006 bundled words and 47 concept entries in 10 suites. Unknown text stays reachable through the literal keys. Flight is a layout experiment, not a measured typing-speed improvement.

## Text controls

| Control | Effect |
| --- | --- |
| Steer, hold, lift | Select one flight letter or concept per contact |
| Keep | Commit exactly the unfinished text, without a space |
| Accept word / quick swipe up | Commit the displayed candidate, without a space |
| Space | Commit unfinished text and append one space |
| Undo / quick swipe down | Remove one code point from unfinished text; remove one grapheme or selection from committed text |
| Clear | Remove only unfinished text |
| Append emoji | Append the full emoji, separated from its trigger word by a space; an existing Space is reused |
| More | Page through omitted choices; density never removes letters |
| ABC / Flight | Toggle between flight and literal keys |
| 123 / abc, Shift | Switch symbols or letter case in the literal keys |
| Enter | Perform the editor's requested action, or add a newline |
| Keyboard | Open Android's keyboard picker |

Reaching a dictionary word does not commit it. For example, `he` stays unfinished while entering `hello`. Moving the cursor finishes the old composition; a new edit uses the current host selection. Leaving the editor also finishes composition. These implicit finishes do not collect word counts. The literal keys cover English letters and a basic symbol set, not every Unicode character or specialized field behavior.

## Ownership and ranking

The main-thread InputController owns composition, commits and learning. GL receives detached snapshots and returns revision-stamped choices. Old sessions and duplicate callbacks cannot commit against a newer revision. Physics, touch processing and rendering run on the GL thread.

A completed word's score is its bundled frequency + 10 × accepted word count + 5 × count following the previous accepted word. Completions rank the full prefix subtree before taking the top three; letter branches sum descendant scores, including concept frequencies. Ties are lexical. Each explicit accepted word contributes at most one transition. Unknown alphabetic words can accumulate counts, but are not automatically added to the bundled prediction dictionary.

## Privacy controls

Learning on collects local counts of explicitly accepted alphabetic words and successive word pairs. It applies these counts to rankings. Learning off stops collection, personal ranking and writes of learned counts; previously saved counts remain so they can be reused if learning is enabled again. **Erase learned words** clears saved and live counts. A generation check prevents an older in-memory copy from writing them back.

Password, visible-password, web-password, numeric-password and fields requesting no personalized learning disable collection and application of learned scores. They hide predictions and the composing display, and use a fixed alphabet order in flight. Android controls password masking in the host field.

Data stays in the app's private preferences. No Internet permission is requested. Manifest backup settings and cloud/device-transfer rules exclude preferences; vendor-specific behavior still belongs in physical-device validation. There is no cloud sync implementation. Debug frame/selection metrics contain timing and layout only, never typed text. The optional debug overlay is suppressed for private composing text.

Learning and erasure take effect while the service is alive. Theme, density, layout, reduced motion and haptic settings apply when the input view next opens. Turning haptics off or setting intensity to zero disables selection feedback.
