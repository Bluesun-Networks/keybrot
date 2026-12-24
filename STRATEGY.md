# One-finger typing

A person should be able to find a starting letter, narrow the choices and finish a word with one finger. Measure success by how easily people can write what they mean, correct an error and return to their conversation.

## Interaction priorities

- **Predictable starting positions.** Put letters and digits on a globe. Dragging follows the finger, flicking adds momentum and touching stops it. Return to a familiar orientation after completing a word.
- **Only useful paths.** After a letter, show every continuation from the bundled and enabled personal dictionaries. Put likely choices near the prefix. Reinforce probability with size and line intensity so color is optional.
- **Shortcuts with a tap equivalent.** Put up to three complete words at the edge. A flick in the indicated direction or a tap inserts the word and a space. Exact spelling, corrections and mode switching must remain accessible without timed gestures.
- **Communication beyond spelling.** Use the same keyboard wheel for character sets and whole messages. People can save the phrases they actually use with family, carers and others.
- **Control over personal data.** Keep learning local, optional and erasable. Private fields exclude learned choices and stored phrases.

See the [typing guide](README.md), [input contract](docs/INPUT_AND_LEARNING.md) and [build guide](docs/DEVELOPMENT.md). The numbered design briefs and the [flight implementation plan](IMPLEMENTATION_PLAN.md) describe the earlier prototype.

## What to measure on a phone

Use a local draft with sample text. Start with learning off, then repeat with learning on. Record phone size, hand, key size, motion preference and spin sensitivity.

1. Find **L** and finish **like**, **look** and **love**. Compare tapping a suggestion with flicking. Check the text and trailing spaces.
2. Rotate to a hidden letter. Try a slow drag, a fast flick and a stop. Record overshoots, mistaken taps and how often a restart is needed.
3. Intentionally choose a wrong letter, undo it, then reset an unfinished word. Check that earlier words stay intact.
4. Spell a new name with Keys. Accept it, then check whether the next attempt is easier with learning on.
5. Switch to a care phrase and a travel phrase. Save a frequently used message and retrieve it from My phrases. Check that the label makes the complete message clear before selecting it.

Compare time per correct word, corrections, missed targets and reported effort across repeated attempts and the person's usual input method. Ask people who use communication aids about phrase wording, reach and fatigue. Automated editor tests establish text behavior. They cannot establish typing speed or comfort.
