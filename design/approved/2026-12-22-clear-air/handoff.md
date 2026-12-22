# CallGuard Redesign: Handoff

## Purpose

This folder is the build handoff for the Clear Air redesign of CallGuard. Tickets point here. An engineer can build each screen from these files without a guess.

## Scope

In scope: every screen of the app, in day and night, at normal size and at 200% font. Not in scope: the caller card, the OTP card, notifications and the app icon. This folder holds design only. It changes no app code.

## Map

```text
2026-12-22-clear-air/
  handoff.md   start here: tickets, files, tests, checks
  spec.md      the contract: decisions, colours, type, components, screens
  png/         238 frames: <day|night>-<id>[-big].png
  fonts/       the two fonts and their licences
```

## Read in this order

- To build a ticket: this file, then in [spec.md](spec.md): "Rules for the whole build", "Changes to what the user sees or does", "Frames that are wrong or incomplete", your screen, "Large font" and "Accessibility".
- To review a change: the same two tables in [spec.md](spec.md), then "Checks" below.
- Frames are in [png/](png/). Font files are in [fonts/](fonts/).

## Tickets

Build ticket 1, then ticket 2. Tickets 3 to 9 change different files, so they can run at the same time. Ticket 10 is last.

In each issue, name the files and test files of the ticket as its allowed paths. `AGENTS.md` asks for this.

Code paths are under `app/src/main/java/com/callguard/`. Test paths are under `app/src/test/java/com/callguard/`.

| Ticket | Work | Files | Frame ids | Tests that need new text |
|---|---|---|---|---|
| 1 | Colours that follow day and night, fonts, system bars | `ui/theme/Theme.kt`, `MainActivity.kt`, `call/InCallActivity.kt`, `app/src/main/res`, `app/src/main/assets` | all | none |
| 2 | Shared components, tab bar, in-call and New Call keys, date and source words | `ui/components/Components.kt`, `ui/AppNav.kt`, `ui/Format.kt`, `ui/call/DialPad.kt` | all | `ui/FormatTest.kt` ("YESTERDAY"), `ui/screens/HomeScreenTest.kt` |
| 3 | Keypad and New Call | `ui/screens/KeypadScreen.kt`, `ui/call/DialScreen.kt` | `keypad*`, `dial*` | none |
| 4 | Recents | `ui/screens/RecentsScreen.kt` | `recents*` | none |
| 5 | Messages list and select mode | `ui/screens/MessagesScreen.kt`, `ui/screens/MessagesBulk.kt`, `messaging/MessageListFilter.kt` | `messages*`, `msg_*` | `ui/screens/MessagesEmptyLabelTest.kt`, `messaging/MessageListFilterTest.kt` |
| 6 | New Message and Thread | `ui/screens/ComposeScreen.kt`, `ui/screens/ThreadScreen.kt`, `ui/LinkedText.kt` | `compose*`, `thread*` | none |
| 7 | Contacts | `ui/screens/ContactsScreen.kt` | `contact*` | none |
| 8 | Guard and Lists | `ui/screens/HomeScreen.kt`, `ui/screens/SettingsSections.kt`, `ui/screens/ListsScreen.kt` | `guard*`, `lists*` | `ui/screens/HomeScreenTest.kt`, `ui/screens/SettingsSectionsTest.kt` |
| 9 | Ringing, In call, Incoming preview | `ui/call/InCallScreen.kt`, `ui/screens/IncomingCallScreen.kt` | `ring_*`, `call_*`, `incall*`, `incoming*` | none |
| 10 | Screenshots and how-to text that quote old labels | `README.md`, `docs/` but not `docs/blueprint/` | all | none |

Notes for the test changes:

- Change the expected text to the new case. Do not delete a check.
- Shared parts put some titles and labels in capitals. So ticket 2 can break a test of a screen. Change that test in the same pull request.
- `SettingsSectionsTest` reads the source file. It looks for `title = "CACHE"` and for a `label` that starts with `EXPORT` and holds `TEXTS`. Change these to `Cache`, `Export` and `Texts`.
- Do not change stored values or the tests that check them (`ALLOWED`, `SILENCED`, `BLOCKED`, `MISSED`, `OUTGOING`). Do not change `CallerIdCardTest`; it checks the caller card.
- Ticket 9 changes the screen that answers calls. Keep the Answer, Decline and End call actions as they are.

## Checks for every ticket

1. Each screen matches its frames in day and night: order, layout, spacing, colour and type. Compare by eye. Where [spec.md](spec.md) says a frame is wrong, check the spec.
2. Each state that the spec lists for the screen exists.
3. At 200% font on a 360 x 740 dp screen, nothing is cut off and no text covers other text. Phone numbers show in full. Answer, Decline and End call show without a scroll.
4. Touch targets are at least 48 x 48 dp. Every icon button has a content description.
5. Day and night both work after a system theme change.
6. All data in tests and screenshots is made up. Phone numbers use the `+91 98765 0xxxx` pattern.
7. These pass: `./gradlew ktlintCheck detekt lint testDebugUnitTest assembleDebug`. Do not make a new detekt baseline.

## Tests for four reported problems

Each test must fail if the problem comes back. Put each one in the ticket named.

| Problem | Test | Ticket |
|---|---|---|
| Message select mode had too many buttons | In select mode, the bar shows Mark read, Block, Delete and More, and no other action. Mark as spam and Not spam show only after More | 5 |
| The thread menu looked odd | A long press on a bubble shows the selection bar. No menu opens: no menu item "Copy", "Resend" or "Delete" exists. The More menu in the top bar still opens | 6 |
| Contacts looked unfinished with a total | Contacts shows no text that contains "Total". The chips All and Favourites exist. No Favourite toggle exists | 7 |
| The in-call screen was not clear | Mute, Keypad, Speaker, More, End call and the status word show. Add call, Hold and Video show only after More. At 200% font, End call still shows | 9 |

## Final check, after ticket 9

- `rg -n "Color[(]0x" app/src/main/java/com/callguard -g "!**/theme/**" -g "!**/bridge/**"` finds nothing.
- `rg -n "DotFont" app/src/main/java/com/callguard` finds nothing.
- `rg -n "uppercase[(]" app/src/main/java/com/callguard/ui` finds only initials, the eyebrow style and the match on the stored outcome in `OutcomeTag`.
- No screen still has the old black and red look in day or night, except the caller card.
