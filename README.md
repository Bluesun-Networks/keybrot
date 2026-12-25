# Keybrot

Keybrot is a one-finger Android keyboard. Flick a globe to find a letter, tap it, then follow the likely next letters or flick toward a whole word. The keyboard works locally in ordinary Android text fields.

## Try it

1. Install the debug APK using the [build guide](docs/DEVELOPMENT.md). Open **Keybrot**, tap **Enable Keybrot**, enable the keyboard in Android, and use **Choose keyboard** to select it.
2. Tap **Try Keybrot here**. The app dims behind a globe of letters and digits. Drag to turn the sphere or flick to let it coast. Touch to stop it.
3. Tap **L**. The prefix appears in the middle. Only possible next letters remain. Closer, larger keys with brighter lines represent more likely paths. The colors describe the strongest word on each path.
4. Flick up toward **like**, diagonally toward a side word, or tap a suggestion. The keyboard inserts that word and one space and returns home. Rankings can change as it learns.
5. To spell something new, tap **Keys** and finish with **Keep** or **Space**. With learning enabled, new English spellings become available on the sphere.

## Controls

| Gesture or control | Effect |
| --- | --- |
| Swipe up and hold, or tap the mode name | Open the keyboard wheel |
| Swipe down | Reset the globe and discard only the unfinished input |
| Swipe left while choosing letters | Undo one letter |
| Tap the center prefix or Keep | Commit exactly what you typed |
| Space | Finish the current input and add a space |
| ⇧ / ⌫ / ↵ | Toggle capitals, delete, or perform the editor action |
| Keys / Sphere | Switch between literal keys and the current board |
| Keyboard icon | Choose another Android input method |
| Tap the dimmed area or ⌄ | Close the keyboard |

The wheel offers **Letters**, **ABC 123**, **Numbers**, **Hex**, **Body & feelings**, **Travel**, and **My phrases**. Tap a phrase to insert it and a space. Edit up to eight phrases in Keybrot. **Appearance → Surface curvature** adjusts how much keys bend near the rim. Set it to zero for the original round keys. The app also controls the starting keyboard, appearance, motion, touch feedback and personal dictionary.

## English dictionary

Keybrot includes **146,186 offline spellings**. The sphere supports US and British English, inflected words, common contractions such as **didn’t** and **we’re**, and everyday phone vocabulary. Use the apostrophe key when it appears among the continuations. For a missing name or spelling, switch to **Keys** at any point without losing the letters already entered.

The expanded dictionary combines [SCOWL spelling lists](https://github.com/en-wl/wordlist-diff/tree/rel-2026.02.25) and [SymSpell frequency data](https://github.com/wolfgarbe/SymSpell#frequency-dictionary) with the original vocabulary. See the [notices packaged in the APK](app/src/main/assets/english-notices.txt) and [regeneration instructions](docs/DEVELOPMENT.md#english-dictionary).

See the [input and learning contract](docs/INPUT_AND_LEARNING.md) for ranking, privacy and editing details. The original design notes, flight comparison plan and pilot reports document earlier experiments.

Licensed under [AGPL-3.0](LICENSE).
