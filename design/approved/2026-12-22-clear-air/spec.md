# CallGuard in Clear Air: Spec

This file is the contract for the build. If a frame and this file do not agree, follow this file. Start with [handoff.md](handoff.md).

## Rules for the whole build

- This is a change to the user interface only. Do not change behaviour, data, defaults, gestures, permissions or wording, except where this file says so.
- Code paths are under `app/src/main/java/com/callguard/`. Line numbers are at commit 7c645ee.
- Do not add a dependency.
- Frames are `png/<day|night>-<id>.png`. They show a 411 x 917 dp screen at 1.5 px for each dp. Do not build the phone shell, the status bar or the gesture bar.
- Frames that end in `-big.png` show a 360 x 740 dp screen at 200% font.
- A list clips at the tab bar, as today. Do not add a fade. Some frames end on a whole row only to keep the picture clean.
- All names, numbers and texts in the frames are made up.

## Decisions

- Decision (2026-12-22): CallGuard uses Clear Air colours and type. Day and night follow the system setting.
- Decision (2026-12-22): Names show as typed, not in capitals. Doto and Space Mono leave the app screens.
- Decision (2026-12-22): In a call, Add call, Hold and Video are under More.
- Decision (2026-12-22): In message select mode, the bottom bar shows Mark read, Block, Delete and More.
- Decision (2026-12-22): Holding a message bubble selects it. No menu opens.
- Decision (2026-12-22): Contacts shows no total. Two chips, All and Favourites, replace the Favourite toggle.

## Changes to what the user sees or does

Colour, type and shape change on every screen. These also change:

| Area | Today | Build | Frames |
|---|---|---|---|
| In call | A second row has Add call, Hold and Video | A More button opens a sheet with these three | `call_more`, `call_more_held` |
| Message select mode | A bottom panel has Read, Block, Allow, Spam, Not spam, Delete | A bar has Mark read, Block, Delete, More | `messages_select`, `msg_select_more_all`, `msg_select_confirm` |
| Message select mode, top | Title and search stay above the list. The avatar turns into a circle mark | A top bar takes the place of the title, the search field and the caption. A search typed before stays applied. The circle mark sits before the avatar | `messages_select` |
| Hold a bubble | A menu opens with Copy, Resend, Delete | The bubble is selected. The top bar shows Copy, Resend (failed texts only) and Delete | `thread_bubble`, `thread_resend` |
| Contacts | "Total: N" and a Favourite toggle | All and Favourites chips. No total | `contacts`, `contacts_fav` |
| Lists | The add button is next to the search field | A round + button at the bottom right | `lists_note` |
| New Call | No back button | A back arrow and the title New Call. It does the same as system Back | `dial` |
| All screens | Labels in capitals | Title case or sentence case, as in the frames | all |

## Frames that are wrong or incomplete

Build the right column.

| Frames | The frame shows | Build |
|---|---|---|
| `guard_end` | "Export Lists & Settings" | "Export All Data, Including Texts", as in `guard_data` |
| `messages_spam` | "Quiet" under the time | The kind and the score, as in `msg_spam_score` |
| `messages_spam` | No Move to inbox on the Blocked row | Move to inbox on every Spam row, as in `msg_spam_score` |
| `recents_sheet` | No Edit and no Delete | Both, as in `recents_sheet_all` |
| `messages_select_more` | Two menu items | All items, as in `msg_select_more_all` |
| `dial_default` | No keypad | The keypad stays, as in `dial_default_pad` |
| `incall_pad` | Letters on the keys and no source tag | Digits only and the source tag, as in `incall_pad_source` |
| `lists`, `lists_block`, `lists_add` | No tab bar | The tab bar stays, with Guard selected, as in `lists_note` |
| `guard_todo` | "2 to set up" over 3 open rows | Count every open row ("3 to set up" here), as the code does |
| `contacts`, `contact_sheet`, `contact_delete` and other Contacts frames | 6 letter dots | One dot for each letter from A to Z |
| All frames | Light grey hints in search and message fields, the number hint and the Guard footer | Colour `ink2` |
| All day frames | Edge colour #8E8692 | Colour #8B838F |
| `msg_nomatch` | No clear button in the search field | Keep the X button while the field has text |
| `messages_sheet`, `messages_delete`, `msg_banner_default` | No kind chips | The kind chips stay, as in `messages` |
| `thread_failed`, `thread_states`, `thread_resend` | A filled error mark | `ErrorOutline`, as today |

## Colour

Add these tokens to `ui/theme/Theme.kt`.

| Token | Day | Night | Use |
|---|---|---|---|
| `paper` | #FBF6EC | #151317 | Screen background |
| `island` | #FFFDF8 | #1F1C22 | Cards, sheets, dialogs, menus, select bars |
| `raised` | #F2ECE0 | #2A262E | Chips, fields, avatars, keys, round buttons |
| `hairline` | #E6DDCC | #36313B | Card borders and dividers |
| `ink` | #2B2530 | #F5EFE4 | Main text and icons |
| `ink2` | #665E6B | #ABA3AE | Second text, hints, quiet tags |
| `ink3` | #8E8692 | #8A828D | Disabled and decoration only. Never for text that must be read |
| `edge` | #8B838F | #8A828D | Borders of outline buttons, switches and fields |
| `primary` | #2B2530 | #FBF6EC | Filled buttons, selected chips |
| `onPrimary` | #FBF6EC | #2B2530 | Text on `primary` |
| `spark` | #F2A14A | #F2A14A | Tab line, caret, letter dot, selected bubble line. Never text |
| `caution` | #94500C | #F2A14A | Warning text |
| `cautionWash` | #FAE8D2 | #382A1F | Warning background |
| `safe` | #2A56A8 | #8DBBFF | Saved contact, granted, on call, links |
| `safeWash` | #E3EAF6 | #1E2A3D | Safe tag background |
| `danger` | #B3261E | #FF8A80 | Spam, block, delete, missed, errors |
| `dangerWash` | #F8E1DE | #3A1F22 | Danger tag and spam background |
| `onDanger` | #FFFDF8 | #2B2530 | Text on `danger` |
| `scrim` | #2B2530 at 34% | #050406 at 58% | Behind sheets and dialogs |

### Old colour names

Use this table as the start. The component table below wins when it says something else.

| `CgColors` | Token |
|---|---|
| `Black` | `paper` |
| `Surface` | `raised` |
| `SurfaceHigh` | `island` for sheets and menus, `raised` for controls |
| `Divider` | `hairline` |
| `Red` | `danger`, or `dangerWash` for soft backgrounds |
| `White` | `ink` for text and icons, `primary` for fills |
| `TextDim` | `ink2` |
| `TextFaint` | `ink2` for text, `edge` for lines, `ink3` for disabled |
| `Green` | `safe` |
| `Amber` | `caution` |

### Colours outside `CgColors`

| Place | Build |
|---|---|
| `ui/call/InCallScreen.kt:121`, `ui/screens/IncomingCallScreen.kt:92` (glow) | The spam wash from the Ringing notes. No glow in other cases |
| `ui/call/InCallScreen.kt:393-395`, `ui/screens/IncomingCallScreen.kt:281-283` (rings) | `ink` at 6% and 12% |
| `ui/screens/ThreadScreen.kt:559-560` (links) | `safe` on received, `onPrimary` on sent and pending, `danger` on failed |
| `ui/components/Components.kt:561`, `ui/screens/MessagesScreen.kt:338` (scrims) | `scrim` |
| `MainActivity.kt:34-36`, `call/InCallActivity.kt:68-70` (black system bars) | `enableEdgeToEdge()` with defaults, as `DialActivity` does |
| `app/src/main/res/values/themes.xml` (black window) | Day `paper`. Add `values-night` with night `paper` |
| Draw code in `InCallScreen.kt`, `IncomingCallScreen.kt` and the dashed outline in `Components.kt` | Read the token in composable code, then give it to the draw code |

- `CgColors` is one fixed object with about 350 uses. Make the colours follow day and night, for example with a `CompositionLocal`.
- Make a light and a dark Material `ColorScheme` from the tokens, so that dialogs, menus and switches follow too.
- `bridge/OverlayCard.kt` has its own colours and fonts. Do not change it.

## Type

Copy [archivo_variable.ttf](fonts/archivo_variable.ttf) and [jetbrains_mono_variable.ttf](fonts/jetbrains_mono_variable.ttf) to `app/src/main/res/font/`. Copy [OFL-Archivo.txt](fonts/OFL-Archivo.txt) and [OFL-JetBrainsMono.txt](fonts/OFL-JetBrainsMono.txt) to `app/src/main/assets/licenses/`. Set weight and width with `FontVariation` (`@OptIn(ExperimentalTextApi::class)`).

Width is the `wdth` axis of Archivo. Line height and size are in sp. Tracking is in em.

| Style | Font | Width | Weight | Size / line | Tracking | Use |
|---|---|---|---|---|---|---|
| `display` | Archivo | 114 | 700 | 32 / 36 | -0.035 | Screen titles |
| `callerName` | Archivo | 114 | 700 | 34 / 38 | -0.035 | Name on a call screen |
| `titleL` | Archivo | 114 | 700 | 20 / 25 | -0.02 | Top bar, sheet and dialog titles |
| `rowTitle` | Archivo | 114 | 600 | 15 / 20 | 0 | Row titles, setting names |
| `button` | Archivo | 114 | 600 | 15.5 / 20 | 0 | Large buttons |
| `body` | Archivo | 92 | 400 | 15 / 22 | 0 | Bubble text, fields |
| `small` | Archivo | 92 | 400 | 13 / 18 | 0 | Second lines |
| `label` | Archivo | 92 | 600 | 13 / 18 | 0 | Chips, small buttons, large tags |
| `tabLabel` | Archivo | 92 | 600 | 12 / 16 | 0 | Tab bar |
| `eyebrow` | Archivo | 92 | 600 | 11 / 14 | 0.09 | Section labels, in capitals |
| `tag` | Archivo | 92 | 600 | 11 / 14 | 0 | Tags |
| `number` | JetBrains Mono | - | 500 | 15 / 20 | -0.01 | Phone numbers |
| `numberL` | JetBrains Mono | - | 500 | 26 / 32 | -0.02 | Typed number, call timer |
| `stat` | JetBrains Mono | - | 600 | 28 / 32 | -0.03 | Today counts |
| `time` | JetBrains Mono | - | 500 | 12 / 16 | 0 | Times, counters, links |
| `sourceTag` | JetBrains Mono | - | 500 | 10.5 / 14 | 0 | Source tags in lists |
| `keyDigit` | JetBrains Mono | - | 500 | 30 / 32 | 0 | Keypad digits |
| `keyLetters` | JetBrains Mono | - | 500 | 8 / 10 | 0.15 | Keypad letters, capitals |
| `dtmfDigit` | JetBrains Mono | - | 500 | 26 / 28 | 0 | In-call and New Call keys |

Keep `doto_black` and the two `space_mono` files for the overlay card. Delete `doto_bold` when nothing uses it.

## Space, shape and size

- Space steps: 4, 8, 12, 16, 20, 24, 32, 48 dp. The side gutter is 20 dp.
- Corners: tag 6, menu 12, dialog field 16, card 24, sheet top and dialog 28, bubble 20. Buttons, chips and search fields are fully round.
- Borders are 1 dp. There is no inset shadow. Only menus have a drop shadow.
- Every touch target is at least 48 x 48 dp. A chip or small button that looks smaller gets a larger touch area.

## Icons

Use Material icons. The app already depends on `material-icons-extended`.

| Use | Icon |
|---|---|
| Tabs | As today: `Dialpad`, `History`, `AutoMirrored.Filled.Message`, `Contacts`, `Shield` |
| Mark read | `DoneAll` (new) |
| Copy | `ContentCopy` (new) |
| Resend and send | `AutoMirrored.Filled.Send` |
| Sent, Sending, Failed | `Done`, `Schedule`, `ErrorOutline`, as today |
| Everything else | The icon the code uses today |

Icons are 24 dp. In large tags they are 14 dp, in status lines 12 dp, and in End call and Decline 28 dp. The drag handle in Identity Sources stays as today, in `ink2`.

## Components

Change these once in `ui/components/Components.kt`, or in the file that owns them.

| Component | Build |
|---|---|
| Screen title | `display`, 20 dp sides, 12 dp under the top inset. Subtitle `small` `ink2`, 2 dp below |
| Top bar | 64 dp high. 48 dp icon buttons, `titleL` title, 8 dp gaps. In select mode it is `island` with a 1 dp `hairline` bottom |
| Section label | `eyebrow` in `ink2`. Padding: 20 top, 20 sides, 8 bottom |
| Card | `island`, radius 24, 1 dp `hairline`, 20 dp side margin, 1 dp dividers between rows |
| Row | At least 64 dp. Padding 12 x 20, or 12 x 16 in a card. 12 dp gaps. The end column is right-aligned with a 4 dp gap |
| Setting row | At least 72 dp. Padding 12 x 16 |
| Avatar | 40 dp circle in `raised`, initials 13 sp 600. Call screens: 96 dp, initials 30 sp. Unknown sender: "??", dashed 1.5 dp `edge`, `ink2`, no fill |
| Tag | 22 dp high, radius 6, 8 dp sides. Plain: `raised`. Safe: `safeWash` and `safe`. Danger: `dangerWash` and `danger`. Strong danger: `danger` and `onDanger`. Quiet: 1 dp `edge`, `ink2`. Source: 1 dp `hairline`, `ink2`, `sourceTag`. Large (call screens): 28 dp high, 12 dp sides, `label` |
| Chip | 36 dp high, 14 dp sides, 8 dp gap. `raised`. Selected: `primary` |
| Search field | 52 dp high, `raised`, 18 dp sides, 10 dp gap. Hint `ink2`. Caret `spark` |
| Filled button | 56 dp high, `primary`. Small: 44 dp. Danger: `danger` |
| Outline button | 48 dp high, 1 dp `edge`. Small: 36 dp high, 14 dp sides. Danger: `danger` text and border. "+ Add contact" has a dashed `danger` border |
| Text button | 44 dp high, 16 dp sides |
| Link button | `label` in `ink`, underlined. Used for "Select" and "Select all" |
| Switch | 52 x 32 dp. Off: 2 dp `edge`, `raised` track, 16 dp `ink2` thumb. On: `primary` track, 24 dp `onPrimary` thumb |
| Segmented control | 44 dp high, `raised`, 4 dp padding. The selected part is `primary` |
| Tab bar | 72 dp high, `paper`, 1 dp top `hairline`. The selected icon sits in a 56 x 32 dp `raised` pill. Selected `ink`, others `ink2` |
| Floating button | 56 dp, `primary`, 20 dp from the right, above the tab bar. The list under it has 96 dp of bottom padding, so the last row can scroll clear |
| Sheet | `island`, top radius 28. Padding: 12 top, 20 sides, 28 bottom. Handle 36 x 4 dp in `edge`. Title `titleL`, then the number. Actions in 3 columns: a 52 dp round button with a label 6 dp below. Danger action: `dangerWash` and `danger`. Disabled: 38% |
| Dialog | `island`, radius 28, padding 24, 24 dp from the screen sides, 1 dp `hairline`. Buttons at the end, 8 dp apart, 24 dp under the text |
| Menu | `island`, 1 dp `edge`, radius 12, at least 200 dp wide, 48 dp items |
| Empty state | `small` in `ink2`, centred, 64 dp from the top of the list |

## Screens

### App shell

Code: `ui/AppNav.kt`, `ui/theme/Theme.kt`, `MainActivity.kt`.

- Background `paper`. Insets as today.
- Tab bar labels: Keypad, Recents, Messages, Contacts, Guard. The tab bar shows on the same screens as today.

### Keypad

Code: `ui/screens/KeypadScreen.kt`. Frames: `keypad`, `keypad_typed`, `keypad_lookup`, `keypad_empty`, `keypad_nomatch`.

1. Suggestions area, 240 dp. Rows of 60 dp: avatar (or "#"), name, number in `number`, and a "Call" outline pill (32 dp). Empty: "No recent calls" or "No matches".
2. The typed number in `numberL`, centred, 8 dp under the list, at least 40 dp high.
3. When a number is typed: "Who is this?" (outline) and "+ Add contact" (dashed danger), 36 dp high, 12 dp apart.
4. Keys: 72 dp circles in `raised`, rows 12 dp apart, 20 dp side padding. Digits `keyDigit`, letters `keyLetters` in `ink2`. Key 1 shows the voicemail icon.
5. Row 4 of the keys, as today: "#" (no fill, 1.5 dp `edge` outline), 0, and Backspace (`dangerWash` and `danger`; a long press clears).
6. Bottom row: Recents and Contacts with no fill, Call 76 dp in `primary`.

The lookup card takes the place of the suggestions: `island`, radius 28, padding 20, margin 12 x 20. It shows "Who is this?" and a source tag, the name in `titleL`, the number, two columns (Confidence and Spam score) and a 6 dp score bar. The bar is `safe` below the spam limit and `danger` at or above it. Keys keep their size, place and behaviour. Only their colour and type change.

### Recents

Code: `ui/screens/RecentsScreen.kt`. Frames: `recents`, `recents_filter`, `recents_empty`, `recents_perm`, `recents_perm_rows`, `recents_kinds`, `recents_sheet_all`.

- Title "Recents". Subtitle "N calls today · M blocked". Chips: All, Silenced, Blocked, Spam.
- Day labels (eyebrow): Today, Yesterday, then the date.
- Row: avatar, name, then "number · time · duration" in `time`. No name: "Unknown number". A missed call has its name in `danger`.
- Row end: the outcome tag, then the source tag "Source · Confidence" when there is a source.
- Tags: Allowed, Outgoing, Incoming are plain. Silenced and Rejected are quiet. Blocked is strong danger. Spam and Missed are danger.
- Sheet actions, in this order: Call, Text, Mark spam, Block, Allow, Edit, Share, Delete. Block and Delete are danger. Delete shows only for a call that CallGuard logged, as today.
- No call log access and no rows: "Phone call history is off" and a filled "Allow call log" button. With rows: the same text and an outline button, in a card above the list.
- Empty: "No calls yet". A filter with no rows: "Nothing in this filter".

### Messages

Code: `ui/screens/MessagesScreen.kt`, `ui/screens/MessagesBulk.kt`, `messaging/MessageListFilter.kt`. Frames: `messages`, `messages_spam`, `msg_spam_score`, `messages_sheet`, `messages_delete`, `messages_select`, `msg_select_none`, `msg_select_confirm`, `msg_select_more_all`, `msg_banner_default`, `msg_banner_read`, `msg_empty`, `msg_nomatch`, `msg_spam_empty`.

- Title "Messages". Subtitle "Screened by CallGuard · N unread", or "Screened by CallGuard" when N is 0.
- Search field "Search".
- Banners show only when needed, between search and tabs, default app first. Each is a card with 16 dp padding, `small` `ink2` text and a full-width outline button. "Non-contact texts can be held back only when CallGuard is the default SMS app" with "Set as default SMS app to block texts". "Grant Read SMS to see your text conversations" with "Grant Read SMS".
- Tabs Inbox and Spam, 44 dp, `rowTitle`. The selected tab is `ink` with a 3 dp `spark` line under its middle half. A 20 dp `danger` count shows when it is above 0.
- Caption in `small` `ink2` with "Select" at the end: "From contacts & trusted senders · Red count is unread" or "Spam, held-back & blocked senders · No alerts".
- Kind chips under the caption, as today, in the Chip style. The row scrolls sideways.
- Row: avatar, name (weight 700 when unread, 600 when read), one line of the last text in `small` `ink2`. Row end: time (`ink2`, also when unread), kind, red unread count.
- Spam tab row end: time, then "Kind · score" (`danger` when it is spam). A second line has the Quiet or Blocked tag and a small "Move to inbox" outline button. In select mode there is no button.
- The floating + button opens New Message.
- Long press opens the sheet, as today. First line: Mark read, Block. Second line: Allow (Spam tab: Move to inbox), Always ring (or Stop always ringing), Mute sender (or Unmute). Third line: Call, Delete conversation. Each line spreads its buttons evenly, as in `messages_sheet`.
- Delete in the sheet asks first, inside the sheet: "Delete this conversation? Texts leave this phone." in `small` `danger`, then Cancel (outline) and Delete (danger).
- Select mode: an `island` top bar with X (content description "Done"), "N selected" and "Select all". It takes the place of the title, search field and caption; a search typed before stays applied. "Select all" picks every row shown, or clears them when all are picked. X and system Back end select mode. Each row gets a 28 dp circle before the avatar. The bar above the tab bar is `island` with a 1 dp `hairline` top. It has Mark read, Block, Delete and More: icon over label, 56 dp high, Delete in `danger`. With 0 selected, all four are at 38% and do nothing.
- More opens a menu above the bar: Allow sender (Spam tab: Move to inbox), Mark as spam, Not spam. Each does what the old Allow or Inbox, Spam and Not spam buttons did.
- Delete in the bar asks first, in the bar: "Delete N conversations? Texts leave this phone." (for one: "1 conversation"), then Cancel and Delete.
- Empty: "No texts yet", "No matches" or "No spam".

### New Message

Code: `ui/screens/ComposeScreen.kt`. Frames: `compose`, `compose_empty`, `compose_nomatch`.

- Top bar: back, "New Message". No tab bar.
- "To" (eyebrow), then the field "Name or number".
- Rows: "Send to {number}" with "New number" and a dashed "#" avatar, then contacts.
- Empty: "Start typing a name or number". No match: "No contact matches". Without contacts access: "Allow contacts to search names" and a filled "Grant contacts" button, then the no-match text.

### Thread

Code: `ui/screens/ThreadScreen.kt`, `ui/LinkedText.kt`. Frames: `thread`, `thread_typing`, `thread_states`, `thread_menu`, `thread_bubble`, `thread_resend`, `thread_failed`, `thread_sendfail`, `thread_perm`.

- Top bar: back, name in `titleL` (with the number under it when there is a name), Call, More. No tab bar.
- The More menu keeps Allow Sender and Block Sender (danger). Both still show the system toast ("Sender allowed", "Sender blocked").
- Day label: eyebrow, centred.
- Bubble: at most 290 dp wide, padding 10 x 14, radius 20 with one 6 dp corner at the bottom (left for received, right for sent).
- Received: `raised` and `ink`. Sent: `primary` and `onPrimary`. Pending: `primary` at 72% over `paper`. Failed: `dangerWash`, `danger` text and a 1 dp `danger` border.
- Under a bubble: the time, then Sent, Sending or Failed with its icon. Failed is `danger`.
- A link in the text is underlined. The link row under it has a 2 dp bar, a 14 dp link icon and the address in `time`; it wraps. Received: link and bar `safe`, address `ink2`. Sent: link and bar `onPrimary`, address `onPrimary` at 75%. Pending: all `onPrimary`. Failed: all `danger`.
- Hold a bubble: it gets a 2 dp `spark` line, 2 dp outside. The top bar becomes X, "1 selected", Copy, Resend (failed only), Delete. One bubble is selected at a time; holding another one moves the selection. X and system Back end it.
- Compose bar: padding 8 top, 12 sides and bottom. The field is at least 52 dp high, radius 26, `raised`, hint "Message", and grows to 5 lines. Send is 52 dp in `primary`. Keyboard handling as today.
- Counter above the field, right-aligned, only when there is text: "N left · 1 part" or "N left · 2 parts", with "· Unicode" when needed. It is `caution` for more than 1 part.
- "Send failed · check SMS permission" in `small` `danger` above the counter.
- No Read SMS access: "Read SMS permission needed" and a filled "Grant Read SMS" button, centred.

### Contacts

Code: `ui/screens/ContactsScreen.kt`. Frames: `contacts`, `contacts_fav`, `contact_sheet`, `contact_sheet_starred`, `contact_delete`, `contacts_perm`, `contacts_empty`, `contacts_nomatch`.

- Title "Contacts" with a 48 dp round + button in `raised` at the end (content description "New contact").
- Search field "Search". Chips All and Favourites; one is always selected. No total.
- Letter sections (eyebrow). Row: avatar, name, number in `number` `ink2`.
- Letter scroller at the right edge: one dot for each letter A to Z, 4 dp in `ink3`; the active dot is 6 dp in `spark`. Space the dots to fit the list height. Keep the 28 dp touch strip, tap and drag. Hide it when the list is empty.
- Sheet: Call, Text, Video call (disabled), Add to fav. (or Unfavourite with a filled star), Edit, Share, Delete (danger).
- Delete dialog: "Delete Contact?", "{name} is removed from this phone.", Cancel, Delete (danger text).
- No access: "Contacts stay on this phone. Allow access to see them here." and "Allow contacts". Empty: "No contacts yet". No match: "Nothing matches".

### Guard

Code: `ui/screens/HomeScreen.kt`, `ui/screens/SettingsSections.kt`. Frames: `guard`, `guard_mid`, `guard_end`, `guard_todo`, `guard_need_contacts`, `guard_delivery`, `guard_sources`, `guard_bridge`, `guard_data`, `guard_denied`, `guard_none`, `guard_clear`, `guard_reset`.

One screen that scrolls, in this order:

1. Title "CallGuard", subtitle "India · Caller ID + spam shield".
2. Protection card (margin 12 x 20, padding 16 top, 20 sides, 8 bottom, radius 28): "Protection" (eyebrow) and "All on" or "Action needed"; then "Protected" or "N to set up" in `titleL`; then rows "Call screening role", "WhatsApp bridge", and "Contacts access" (only when Contacts Only is on and access is missing). Each row has an "On" safe tag, or a small "Set up" or "Grant contacts" button. N counts every open row.
3. "Today": Identified, Silenced, Blocked. Number in `stat` (Blocked in `danger`), label under it in `label` `ink2`.
4. "Last identified": a card with up to 3 rows, or "Nothing identified yet".
5. "Lists": a card row "Allow / Block Lists", "Numbers that always ring, or never", with a chevron.
6. "Protection": Contacts Only, Silence Mode, Ignore Mode, Unknown Callers (with a Silence / Block segmented control), Block Spam, Show Card for Unknown, Repeat Callers Ring, Delivery Window. "Grant contacts" sits under Contacts Only when needed.
7. "Texts That Ring": "Texts from contacts always ring. These switches decide texts from everyone else.", then OTP, Banks & Investments, Government, Service & Bills, Delivery, Personal, Promotions.
8. "Identity Sources · Order", numbers 01 to 08 in `time`, 22 dp wide: CNAP, Contacts, Google Contacts (switch), Operator Service (quiet tag "Unavailable" when there is no signal), App Profile, Cache, Bundled DB v1, Online Lookup (switch). Order and drag work as today.
9. "App Bridge": WhatsApp, WhatsApp Business.
10. "Permissions": Default Phone App, Default SMS App, Call Screening Role (Held or Not held), Contacts, SMS, Notifications, Overlay, Notification Access (Granted or Not granted). A good state is a safe tag. A bad state is a danger tag.
11. "Data": "Export All Data, Including Texts", "Clear Cache & Logs" (both outline, full width), "Reset All" (danger outline). Then the version line in `time` `ink2` and the "Preview Call" text button, as today.

The second line of each row is in the frames. Dialogs: "Clear Cache & Logs?", "Call and message logs and learned names go. Your lists, spam marks and settings stay.", Cancel and Clear (danger). "Reset All?", "Lists and settings go back to defaults. Logs and learned names are cleared. Your spam marks stay.", Cancel and Reset (danger).

### Lists

Code: `ui/screens/ListsScreen.kt`. Frames: `lists_note`, `lists_empty`, `lists`, `lists_block`, `lists_add`, `lists_add_error`, `lists_add_dup`.

- Back arrow, title "Lists". Segmented control "Allow · n" and "Block · n".
- "Always ring & text through" or "Never ring, never text" (eyebrow). Search "Search name or number". "Total n" in `label` `ink2`. After a change, a note: "Added X to Block" or "Moved X from Allow to Block".
- Row: avatar (or "#"), name or number, a second line (number, "Not in contacts" or "Sender ID") and an X button that removes it.
- The + button opens "Add Number": Allow or Block, the label "Number or Sender ID", a field (`paper`, 1 dp `edge`, radius 16, `number`), an error line, Cancel and Add. Errors: "Enter a phone number or sender ID", "Already in Allow" or "Already in Block".
- Empty: "Nothing here".

### New Call

Code: `ui/call/DialScreen.kt`, `ui/call/DialPad.kt`, `call/DialActivity.kt`. Frames: `dial`, `dial_default_pad`, `dial_message`.

- Top bar: back, "New Call".
- When CallGuard is not the default phone app: a full-width danger button "Set as default phone".
- The number in `numberL`. Hint "Enter number" in `ink2`.
- A message under it in `small` `danger`: "Calls need the phone permission." or "This number cannot be called."
- Keys: digits only, 68 dp, rows 12 dp apart, 24 dp between keys.
- Bottom: Call 84 dp in `primary` in the middle, Backspace 56 dp in `dangerWash` at the right. Both are at 35% when the number is empty.

### Ringing

Code: `ui/call/InCallScreen.kt` (`RingingContent`). The default phone app shows this screen, also for a second call. Frames: `ring_saved`, `ring_unknown`, `ring_spam`, `ring_silenced`, `ring_hidden`, `ring_long`.

All parts are centred, from top to bottom:

1. Source line (eyebrow, `ink2`), 28 dp under the top inset: "Saved contact", "{Source} · {Confidence}", "No name found" or "Hidden number".
2. The name in `callerName`, 48 dp below, on two lines as today. A long name may use 3 lines and get smaller, down to 24 sp. Never cut it. No name: "Unknown Caller". Hidden: "Private Number".
3. The number in `number`, 8 dp below. A hidden caller has no number.
4. A large tag, 12 dp below: quiet "is calling…" or "Silenced · is calling…", or danger "Likely Spam · {score}". Spam wins over Silenced.
5. Answer: rings of 200 dp (`ink` 6%) and 140 dp (`ink` 12%), a button of 88 dp in `primary`, and the label "Answer" 8 dp below. The rings do not move.
6. Decline: a danger pill, 64 dp high, with icon and word, 16 dp under the rings area and 28 dp above the bottom inset. It is always on screen.

Spam background, from top to bottom: `dangerWash` at 0%, `dangerWash` at 45% strength over `paper` at 22% of the height, 12% strength at 42%, then `paper` from 62%.

There is no Block, Silence or Allow here. Those are on the incoming preview.

The source words on call screens: a saved contact (`LOCAL_CONTACT`) shows "Saved contact". Other sources show "{Source} · {Confidence}" with CNAP, Google, Operator, App, Cache, Bundled, Online and High, Medium, Low. Lists and lookup keep "Contact · High".

### In call

Code: `ui/call/InCallScreen.kt` (`ActiveContent`). Frames: `incall`, `call_calling`, `call_hold`, `call_ended`, `call_muted`, `call_unknown`, `incall_pad_source`, `call_more`, `call_more_held`.

- Avatar 96 dp, 44 dp under the top inset. Name in `callerName` (at most 2 lines), the number, then the source: a safe "Saved contact" tag with a check, or a quiet "Source · Confidence" tag.
- No name: a dashed "??" avatar, the number in `numberL`, and a quiet "No name found" tag. Hidden: "Private number" and "Hidden number".
- Status, 32 dp below: an 8 dp dot and a word, with the timer in `numberL` under it when connected. "Calling…", "Incoming", "Connected", "On hold" and "Ended" have an `ink3` dot. "On call" has a `safe` dot.
- Controls: 72 dp round buttons with labels: Mute (Unmute), Keypad, Speaker, More. A button that is on is `primary`. More is `primary` while the call is on hold.
- "End call": a danger pill, 64 dp high, radius 32, 36 dp sides, 36 dp above and 28 dp below.
- More sheet: name and number, then Add call, Hold (Resume when held; disabled when the call cannot be held) and Video (disabled, as today).
- Keypad open: a small header (40 dp avatar, name in `titleL`, status line, source tag), the typed digits in `numberL`, keys with digits only, a "Hide keypad" text button with the dialpad icon, then End call.

### Incoming preview

Code: `ui/screens/IncomingCallScreen.kt`. Frames: `incoming`, `incoming_spam`, `incoming_silenced`. This screen opens from the notification and from Preview Call.

- The top part is as on Ringing, with the source line 32 dp under the top inset. The rings have the same sizes, with no "Answer" label. The middle button answers, as today (content description "Answer").
- Block, Silence and Allow: 52 dp round buttons, 48 dp apart, with labels below.
- "Show Bridge Card" or "Hide Bridge Card": a small outline button, 20 dp above and 24 dp below. The card itself keeps today's look.
- Every control does what it does today.

## Text case

- Copy the case of the frames. Screen titles, card row titles and setting names are in title case. Body text and most buttons are in sentence case.
- Remove `.uppercase()` from labels and names. Capitals stay for eyebrows (by style) and for initials.
- `ui/Format.kt`: return "Yesterday" and "Today". Keep the case of week days and dates.
- `messaging/MessageListFilter.kt`: `kindLabel` returns OTP, Banks, Government, Service, Delivery, Personal, Promotions, Scam.
- Do not change stored values such as `ALLOWED`, `SILENCED`, `BLOCKED`, `MISSED` and `OUTGOING`. Change only the words on screen.
- Words that change: "Read" becomes "Mark read". "Spam" (the button) becomes "Mark as spam". In the bulk menu, "Inbox" becomes "Move to inbox" and "Allow" becomes "Allow sender". "All" in select mode becomes "Select all", and "Done" becomes the X button. "Saved contact" and "On call" are new.

## Large font

These rules apply when the system font scale is 1.5 or more. The `-big` frames show them.

- Cap at 1.5x: screen titles, caller name, typed number, top bar text, and the keypad number line with its two buttons.
- Cap at 1.3x: key digits and letters, tab labels, initials, labels under round buttons.
- All other text grows to 2x.
- To cap a part, give it a `LocalDensity` with `fontScale = min(fontScale, cap)`.
- Fixed heights become minimum heights.
- Time, tags and buttons at a row end move under the text. Switches and the X button stay at the end.
- Row titles and the name in a top bar may use 2 lines. Phone numbers wrap and are never cut.
- Today counts stack. The protection card header wraps. Dialog buttons stack, at the end. A sheet or dialog that is taller than the screen scrolls.
- Chips scroll sideways. In Lists, the header scrolls with the list.
- In call: no avatar. The top part scrolls. Controls and End call stay in place.
- Ringing: no rings around Answer.
- Keypad: the suggestions or the lookup card take the space that is left, and scroll. The keys do not move. At 200% on a 360 x 740 dp screen, only the top of the first row or of the card shows. This is the same layout as today, not a defect.

## Motion

- Press: scale 0.98, `spring(dampingRatio = 1f, stiffness = 1400f)`, on rows, buttons, chips and keys.
- Forward to a new screen: 240 ms, `CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)`, slide 8% and fade. Back: 200 ms, reversed.
- Sheet: `spring(dampingRatio = 0.9f, stiffness = 520f)`, scrim fade 200 ms.
- Dialog: fade and scale 0.96 to 1, 200 ms, `CubicBezierEasing(0.2f, 0f, 0f, 1f)`.
- Tab pill: 150 ms fade, no slide. Switch colour and segmented selection: 100 ms.
- The rings have no pulse. The approved motion table says to keep today's pulse, but the code has none.
- When the system turns animations off: 100 ms fades only.

## Accessibility

- Text that must be read uses `ink`, `ink2`, `safe`, `danger`, `caution` or the text colour of its fill. `ink3` is for disabled and decoration.
- Colour is never the only sign. Every state also has a word or a shape.
- `spark` is never text and never the only sign: the selected tab also changes text colour.
- Every icon button keeps its content description. Buttons with new icons or places use: "Done", "Mark read", "Copy", "Resend", "More".
- Right-to-left layout is not designed. The app has no right-to-left strings today.

Contrast of the text pairs and edges, computed from the token values. Text needs 4.5 or more. Edges need 3 or more.

| Pair | Day | Night |
|---|---|---|
| `ink` on `paper`, `island`, `raised` | 12.6 or more | 12.9 or more |
| `ink2` on `paper`, `island`, `raised` | 5.2 or more | 6.0 or more |
| `ink2` on `dangerWash` | 5.0 | 6.1 |
| `onPrimary` on `primary` | 13.8 | 13.8 |
| `onPrimary` on a pending bubble | 5.7 | 7.4 |
| Sent link address (75%) on `primary` | 8.4 | 6.3 |
| `danger` on `paper` and `island` | 6.0 or more | 7.3 or more |
| `danger` on `dangerWash` | 5.2 | 6.6 |
| `onDanger` on `danger` | 6.4 | 6.5 |
| `safe` on `paper`, `island`, `raised` | 5.9 or more | 7.5 or more |
| `safe` on `safeWash` | 5.8 | 7.3 |
| `caution` on `paper` and `cautionWash` | 5.1 or more | 6.5 or more |
| `edge` on `paper`, `island`, `raised` | 3.1 or more | 4.0 or more |

## Not part of this work

The caller card (`bridge/OverlayCard.kt`), the OTP card, notifications and the app icon have no frames. They keep today's look.

No ticket changes `store/` or `docs/blueprint/`. `AGENTS.md` lists them as off-limits paths. The store pictures keep today's look until a task names them.
