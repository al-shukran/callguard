# Changelog

All notable changes to CallGuard are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.4.0] - 2026-12-31

### Changed

- CallGuard has the Clear Air look: warm day and night colours that follow the system, Archivo and JetBrains Mono type, labels in title case or sentence case, and new cards, notifications and app icon.
- In Messages select mode, a top bar replaces the title, search field and caption. A bottom bar holds Mark read, Block, Delete and More, and each row shows a circle before the avatar (#103).

### Fixed

- On a short screen, such as a phone in landscape, the call screens, the Keypad tab and New Call keep their keys and buttons in reach (#153).
- On a short screen, such as a phone in landscape, a long-press sheet scrolls, so its last actions, such as Share and Delete, stay in reach (#158).
- On a short screen, such as a phone in landscape, the headers of Lists, Contacts and Recents scroll with the rows, so every row can be reached (#160).
- With the keyboard open, such as in landscape, the field being typed in and its button stay in view, and headers, counters and floating buttons give way (#162).
- A bottom sheet dims the whole window, including the tab bar and the status bar. Its panel sits at the bottom of the screen, and system Back closes the sheet.

## [0.3.1] - 2026-12-31

### Added

- On the Keypad, a long press on # types *, and a long press on 0 types +. A code that starts with * or # is shown as typed, with no +91 (#95).

### Changed

- The incoming-call preview uses made-up sample numbers (#97).

### Fixed

- On Android 10 to 13 with CallGuard as the dialer, Do Not Disturb no longer silences every call. In Priority mode, calls the Do Not Disturb policy allows ring (anyone, contacts or starred contacts, and repeat callers). An emergency call, or a call within 2 hours after an outgoing emergency call, rings in every mode. A call that Do Not Disturb silences shows as silenced on the call screen.
- The Guard footer shows the app version. It showed a fixed CALLGUARD 0.1.0 before (#96).
- The export button reads EXPORT ALL DATA, INCLUDING TEXTS, since the file holds message bodies. It read EXPORT LISTS & SETTINGS before.
- The CACHE row reads STORED ON THIS PHONE. It no longer says names are learned from calls and texts.
- The caller card is no longer covered by CallGuard's own caller ID pop-up (#125).
- A tel: link that holds * or # keeps those characters in the Keypad (#127).

### Security

- A link in a message draws in the same order as the address it opens: bidi override and isolate characters are removed from the text, and each link is drawn left to right inside a text that keeps the direction of its own first letter. The link row under a message wraps a long host instead of cutting it and draws its address left to right in a right-to-left layout too, and a user part before "@" in a link is not shown, so the bubble and the row name the host the link opens.
- App Bridge treats a WhatsApp notification as a call only when WhatsApp marks it as one (call category, CallStyle template, or Answer and Decline actions). Message text no longer makes a call, and a group chat or group call never shows a caller card or writes a call log entry. A number inside a "~" profile name is never read as the caller's number.
- Another app can no longer open a screen through Jetpack Navigation launch extras, so the incoming-call screen opens only from CallGuard's own caller ID card.
- The release notes come from the version's section of CHANGELOG.md, and a release stops when that section has no entries. The release build reads no Gradle cache, and CI fails when release.yml loses a release gate (#47).

## [0.3.0] - 2026-12-20

### Added

- An OTP text shows an on-screen card with the sender, the code and a COPY OTP row. The card stays until Close is tapped. Without the overlay permission, an ongoing notification with a Close action takes its place (#34, #35).
- OTP codes with letters and dashes, such as G-482913, are found next to OTP keywords.
- Links in message bubbles open on a tap. A link longer than 32 characters shows shortened, and a message with a link gets a link row (#34, #35).
- REPEAT CALLERS RING and DELIVERY WINDOW, both off by default. A repeat call within 5 minutes, or a call within 2 hours after a delivery text, rings through contacts only and silence mode (#14).

### Changed

- Emergency calls always ring. A call from an emergency number, a call in emergency callback mode, and any call within 2 hours after an outgoing emergency call skip every setting and list. Texts from an emergency number notify (#63).
- A call with a hidden or unreadable number is screened as PRIVATE, so contacts only, the block list and silence mode apply to it (#63).
- App Bridge reads WhatsApp notifications only from an app signed with WhatsApp's certificate (#64).

### Security

- An app without CALL_PHONE can no longer place a call through the dial screen, and the SMS receiver accepts texts only from the system (BROADCAST_SMS).
- The incoming-call number is read only from a launch by the caller ID card (#42).
- Carrier (CNAP) names are no longer cached, and a profile name is learned from the notification title only (#45, #46).
- App data is excluded from cloud backup and device-to-device transfer (#68).
- A release build without the keystore is unsigned instead of signed with the debug key (#48).
- Gradle checks the SHA-256 of every dependency and of the Gradle distribution (#44).
- The release job runs in the protected `release` environment with actions pinned to commit SHAs, and checks the signing certificate against the previous release (#47).

### Fixed

- EXPORT LISTS & SETTINGS asks where to save the file and keeps no copy in app storage (#65).
- Shortened message links keep the whole domain; only the path is cut (#66).
- A picture or group message posts a notice that CallGuard cannot show it (#67).
- Long dotted text no longer overflows the link pattern, and a classifier failure no longer drops the text (#43).
- A link that ends in a balanced ")" keeps it (#40).
- Contact initials show a whole emoji or flag (#33).
- A CALL with no number no longer dials the number on screen.

## [0.2.0] - 2026-11-06

### Added

- Filter each Messages tab by kind, such as OTP, banks, or promotions.
- Select many conversations and mark them read, block, allow, mark spam or not spam, or delete them at once (#12).
- SPAM and NOT SPAM marks teach the on-phone classifier, and it keeps what it learned.

### Changed

- The Quiet Inbox tab is now Spam. A text from a stranger that scores as spam lands there, even when it arrived before CallGuard was the default SMS app. Inbox rows show the kind; Spam rows show the kind and the spam score.

### Fixed

- A classifier timing test no longer fails on slow CI runners (#26).

## [0.1.1] - 2026-11-06

### Added

- Texts that ring. The Guard tab has a TEXTS THAT RING section with one switch for each kind of text.
- ALWAYS RING and MUTE SENDER in a conversation. A muted sender stays in the inbox with no sound.
- Each new text is sorted into a kind and scored for spam on the phone.
- Contributor rules in `AGENTS.md`, a testing standard, and issue and pull request templates.

### Changed

- The bottom bar reads Keypad, Recents, Messages, Contacts, and Guard.
- Settings now live on the Guard screen, below the protection status. The separate Settings screen is gone.
- Texts from people who are not your contacts ring by default when they are one-time codes, bank, government, service, or delivery texts. Personal texts and promotions from strangers do not ring by default. Scams never ring.
- CI runs its checks as parallel jobs. Emulator tests run on `master`, nightly, and on a `/instrumented` pull request comment.

### Fixed

- Returning to Messages, or switching to its tab, shows the last list at once instead of an empty list. A burst of message changes reloads the list once.

## [0.1.0] - 2026-11-06

CallGuard was extracted from a monorepo, so the git history starts at the import. This entry lists the milestones of the branch the app was built on, in the order they landed.

### Added

- Android app scaffold with Kotlin, Jetpack Compose, and the dot-matrix theme.
- Domain core, data layer, and unit tests for both.
- UI mockups for home, recents, lookup, messages, lists, settings, and the incoming call card.
- Home, recents, and lookup wired to the core, plus toll-free number normalization and debug seed data.
- Contacts-only blocking, on by default once Contacts access is granted.
- App Bridge: WhatsApp notification listener, notification parser, and overlay card.
- Call screening service with CNAP, the deadline fallback, and the caller ID card, plus support for running as the default SMS app.
- Full phone and SMS app: dialer, in-call UI, keypad, contacts, merged recents, conversations, and inline reply.
- Launcher icon: dot-matrix shield, with adaptive, round, and themed variants.
- Play Store asset set: icon, feature graphic, and six screenshots.
