# M1 first verified slice — 21 November 2026

Implemented a main-thread input controller and detached render snapshots. Touch/physics/gesture processing runs only on the GL thread. Revision-stamped actions reject duplicated and stale selections; each contact may emit one dive or one swipe, not both.

Dictionary terminals no longer commit automatically. Keep commits exact text, Accept commits the visible candidate, Space is explicit, Undo removes one composing character, and Clear only clears composition. A complete literal alphabet/symbol route and More pagination preserve access at low density. Native controls include Shift, Enter and keyboard switching. The IME has a bounded flight area and respects navigation-bar insets.

Validation: 39 JVM tests and one Android 15 emulator UI journey passed; see [checks](checks.log) and XML results. The UI journey types through `he` to `hello`, corrects `hellx`, enters `there` and the unknown string `zyqra42!`, and checks multiline input and field separation in an actual host editor. Controller tests cover terminal-prefix cases, exact versus predicted acceptance, low-density reachability, stale/duplicate actions, cursor reset and failed editor operations.

The Android test found a bottom-row/navigation-bar overlap; inset handling corrected it before this result. Device performance, complete concept input, settings/learning integration, comprehensive cursor/selection behavior and visuals still need the next work. This is a verified slice, not completion of every pilot gate.
