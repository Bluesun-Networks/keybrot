# Input and learning

## One-finger input

The IME reserves the keyboard panel's height and shades the rest of the host window. Tapping the shaded region dismisses the keyboard. The host keeps the current text. A drag rotates a rigid globe around screen axes. Release velocity sets the spin, which decays over time. Reduced motion keeps direct dragging and disables coasting and transitions.

In Letters and ABC 123, tapping an initial letter sets an Android composing span. Tap a continuation or swipe toward one of three word positions. The best candidate is above the prefix, the second is upper left and the third is upper right. Tapping a word has the same effect. A single commit replaces the composing span with the selected spelling followed by one space. The next word begins on the original globe. An exact word can still have longer continuations.

**Keep** or a tap on the central prefix commits exact text. **Space** also inserts a space. **Keys** opens a literal keyboard with a symbol page, including punctuation and digits. Emoji choices on this page append the full sequence to its trigger word with a separator. **Enter** uses the host action or inserts a newline. Undo edits the prefix, then the selection or last committed grapheme. Down clears only the unfinished span. Moving the cursor or leaving an editor finishes composition without learning it.

An upward hold opens a mode wheel. Changing modes preserves the composing span. Numbers and Hex permit unrestricted sequences of their own digits. Body & feelings, Travel and My phrases insert complete messages followed by a space. Switching to a phrase board and choosing a tile preserves unfinished text and separates it from the message. Custom phrases are saved separately in settings.

## Ranking and display

The input controller owns composition and learning on the IME main thread. The sphere draws from a revision-stamped snapshot and uses the same projected targets for touch and accessibility. Old callbacks cannot select against a newer snapshot.

The keyboard reads a compact, sorted vocabulary alongside its small core trie. A binary search locates the prefix range. One pass totals the branch weights and selects the strongest word on each branch and the top completions. Matching personal words are considered separately so they can overtake those candidates. The generator caps supplemental frequencies below the main one-letter shortcuts and assigns missing frequencies a base of 1.

For every matching word the score is the bundled frequency plus 10 times the personal count plus 5 times its count after the previous accepted word. New user spellings start at base 1. The three highest scoring words are shown, with alphabetical tie breaking. A branch sums the scores of its words, excluding emoji. Distance, key size and connection intensity use the branch score relative to the highest branch score. A branch takes the category of its top word. The settings legend explains the categories. Unclassified words use a neutral color.

## Privacy

With learning enabled the IME saves accepted A–Z spellings and word pairs to local app preferences. Phrase tiles and spellings containing punctuation do not train predictions. Disabling learning removes personal words, weights and context from predictions and stops saving new counts. Re-enabling restores saved counts. Erase removes the stored counts and in-memory personal paths. A generation check prevents stale writes. The app requests no Internet permission, and preferences are excluded from backup.

Password and no-personalized-learning fields have a fixed layout, no phrase boards, no displayed prefix, no suggestions and no learning. The host controls password masking. Settings apply when the keyboard reopens. Learning and erasure also take effect during an input session.
