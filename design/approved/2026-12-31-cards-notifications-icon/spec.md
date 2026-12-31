# CallGuard: Clear Air Outside the App

Design for the caller card, the OTP card, the notifications and the app icon (#115). Approved on 2026-12-31.

The design changes the look and the words listed below. It does not change behaviour, data or permissions. Colours and type come from [the Clear Air spec](../2026-12-22-clear-air/spec.md). Code paths are under `app/src/main/java/com/callguard/`.

Pictures are in [png/](png/). The `day` and `night` prefix is the theme. The `-big` suffix is 200% text. Android XML files are in [assets/](assets/).
## Words that Change

All other words stay. Channel names and button names do not change. Stored values do not change.

| Where | What | Today | New |
|---|---|---|---|
| Caller card | Name of a caller with no name | UNKNOWN | Unknown Caller |
| Caller card | Name | ANITA RAO (capitals) | Anita Rao (as stored) |
| Caller card | Call line, own line | INCOMING CALL · number | Incoming call |
| Caller card | Silenced call | SILENCED CALL | Silenced call |
| Caller card | Calls from other apps | WHATSAPP CALL, WHATSAPP VIDEO CALL, WHATSAPP BUSINESS CALL | WhatsApp call, WhatsApp video call, WhatsApp Business call, WhatsApp Business video call |
| Caller card | Spam | Red dot, no words | Likely Spam |
| Caller card | Read by a screen reader | Incoming call from name, likely spam | Incoming call from name, number, likely spam |
| OTP card | Header | CALLGUARD and SMS • 14:32 | CallGuard and SMS · 14:32 |
| Caller ID notification | Title with no name | UNKNOWN | Unknown Caller |
| Caller ID notification | Saved contact | number · CONTACT · HIGH | number · Saved contact |
| Caller ID notification | Source and confidence | CNAP · HIGH | CNAP · High (also Google, Operator, App, Cache, Bundled, Online; Medium, Low) |
| Caller ID notification | No match | NO MATCH | No name found |
| Caller ID notification | Spam, now first | number · source · LIKELY SPAM · 90 | Likely Spam · 90 · number · source |
| Fallback notification | Spam and call line | LIKELY SPAM · WHATSAPP CALL · number | Likely Spam · WhatsApp call · number |
| Call notifications | Hidden number | PRIVATE NUMBER | Private number |

**Removed:** one word. A saved contact no longer shows High, because a saved contact is always High (`identity/Resolution.kt` line 50). **Added:** no new data. The caller card still shows name, number, call line and spam only.

## 1. Which Issue Builds What

| Issue | Part of this design | Pictures (`png/`) | Assets (`assets/`) | Note |
|---|---|---|---|---|
| #116 app icon | Section 7 | `*-icon*` | `ic_launcher.xml` (`mipmap-anydpi/`, also as `ic_launcher_round.xml`), `ic_launcher_foreground.xml` and `ic_launcher_monochrome.xml` (`drawable/`), `colors.xml` (`values/`) | `values/colors.xml` gets one colour |
| #117 cards | Sections 2 to 5 | `*-caller_*`, `*-card_caller_*`, `*-otp_*`, `*-card_otp_*` | `ic_card_*.xml` (`drawable/`) | `ic_card_*.xml` are new drawables |
| #118 notifications | Section 6 | `*-notif_*` | `ic_stat_*.xml` (`drawable/`) | `call/CallManager.kt` line 423 holds "PRIVATE NUMBER". #118 lists this file in its allowed paths. |

The asset folders in brackets are under `app/src/main/res/`.

## 2. Colours

Day or night follows the system. The values are the Clear Air tokens. Plain views read them from `ui/theme/Theme.kt` (see #117). No `Color.parseColor` in `bridge/`.

| Token | Day | Night | Use |
|---|---|---|---|
| island | `#FFFDF8` | `#1F1C22` | Card fill |
| raised | `#F2ECE0` | `#2A262E` | Avatar fill |
| edge | `#8B838F` | `#8A828D` | Card border 1 dp, dashed avatar edge |
| ink | `#2B2530` | `#F5EFE4` | Name, title, code, text with no code, initials |
| ink2 | `#665E6B` | `#ABA3AE` | Call line, number, snippet, time, unknown avatar, mark |
| primary | `#2B2530` | `#FBF6EC` | Copy OTP fill, notification accent |
| onPrimary | `#FBF6EC` | `#2B2530` | Copy OTP text and icon |
| danger | `#B3261E` | `#FF8A80` | Likely Spam text |
| dangerWash | `#F8E1DE` | `#3A1F22` | Likely Spam tag, spam wash |

### Text styles

Archivo and JetBrains Mono, the same font files as the app theme. On a TextView set `fontVariationSettings` with `'wght'` and `'wdth'`.

| Style | Font | Size / line | Weight, width, spacing | Largest scale |
|---|---|---|---|---|
| name | Archivo | 20 / 25 sp | 700, 114, -0.02 em | 1.5 |
| rowTitle | Archivo | 15 / 20 sp | 600, 114 | 2.0 |
| button | Archivo | 15.5 / 20 sp | 600, 114 | 2.0 |
| label | Archivo | 13 / 18 sp | 600, 92 | 2.0 |
| small | Archivo | 13 / 18 sp | 400, 92 | 2.0 |
| body | Archivo | 15 / 22 sp | 400, 92 | 2.0 |
| brand | Archivo | 13 / 18 sp | 700, 114 | 2.0 |
| number | JetBrains Mono | 15 / 20 sp | 500, -0.01 em | 2.0 |
| code | JetBrains Mono | 36 / 44 sp; 28 / 36 sp when longer than 6 | 600, 0.04 em | 1.3 |
| initials | Archivo | 13 / 16 sp | 600, 92 | 1.3 |

A capped style uses pixels: `px = dp * density * min(fontScale, cap)`. Text never has a fixed height.

## 3. Caller Card

### Window

| Value | New | Today |
|---|---|---|
| Horizontal margin | 16 dp each side | 16 dp |
| Position | Top gravity, `y = status bar height + 200 dp` | status bar height + 8 dp |
| Flags, auto close, tap, fade | Not changed: not focusable, closes after 6 s, tap closes, 160 ms fade | Same |

Why: the Phone app pop-up covered the old place (#117, #125). Measured on an emulator, Android 36, 1080 x 2400 at 420 dpi, default Phone app, screen unlocked. The status bar there is 55 dp, so the card starts at 255 dp, 35 dp under the large-text pop-up. Not measured on other phone brands.

Phone app pop-up, measured on the emulator:

- 100% text. Pop-up: 60 to 200 dp.
- 200% text. Pop-up: 60 to 220 dp.

The card starts under the pop-up and above the answer buttons of a full call screen. Tap the card to close it, as today. It also closes after 6 seconds.

| Part (top to bottom) | Size and style | Colour | Gap |
|---|---|---|---|
| Card | Radius 24 dp, border 1 dp, padding 16 dp, no shadow | island, edge |  |
| Avatar (left) | 40 x 40 dp circle, initials style. No name: `??`, 1.5 dp dashed edge, no fill. Hidden when fontScale is 1.5 or more | raised, ink. No name: edge, ink2 | 12 dp to the text |
| Call line | label. Incoming call, Silenced call, or the app call line | ink2 | first line |
| Name | name, 2 lines (3 when large), then ellipsis. No name: Unknown Caller | ink | 2 dp |
| Number | number, its own line, wraps, never cut, no line limit | ink2 | 4 dp |
| Spam tag (spam only) | label, min height 28 dp, side padding 12 dp, radius 6 dp: Likely Spam. No score | dangerWash, danger | 8 dp |

**Spam wash** (spam only): a top to bottom `GradientDrawable` in place of the island fill, stops 0, 0.22, 0.42, 0.62, 1.0. Day: `#F8E1DE`, `#FCF0EC`, `#FEFAF5`, `#FFFDF8`, `#FFFDF8`. Night: `#3A1F22`, `#2B1D22`, `#221C22`, `#1F1C22`, `#1F1C22`.

**Data:** the card needs to know that there is no name, for the `??` avatar. Pass a nullable name, or a flag from `identity.isKnown`. **Screen reader:** "Incoming call from {name}, {number}", plus ", likely spam".

### States

Pictures: `png/<day|night>-caller_<id>[-big].png` (the phone) and `png/<day|night>-card_caller_<id>[-big].png` (the card alone, on a narrow 360 dp screen).

| Id | State | Call line | Name | Number | Spam |
|---|---|---|---|---|---|
| `wa_spam` | WhatsApp, spam | WhatsApp call | Quick Loans Desk | +91 98765 00002 | Yes |
| `ph_in` | Phone call | Incoming call | Anita Rao | +91 98765 01234 | No |
| `ph_sil` | Silenced | Silenced call | Ravi Menon | +91 98765 02468 | No |
| `ph_spam` | Phone, spam | Silenced call | Prize Claim Centre | +91 98765 00006 | Yes |
| `unknown` | Unknown | Incoming call | Unknown Caller | +91 98765 07777 | No |
| `unknown_spam` | Unknown, spam | Incoming call | Unknown Caller | +91 98765 00004 | Yes |
| `wa_video` | WhatsApp video | WhatsApp video call | Meera Iyer | +91 98765 03690 | No |
| `wa_biz` | WhatsApp Business | WhatsApp Business call | Sharma Travels | +91 98765 01357 | No |
| `wa_biz_video` | Business video | WhatsApp Business video call | Sharma Travels | +91 98765 01357 | No |
| `long` | Long name | WhatsApp Business video call | Balasubramaniam Venkataraghavan Associates | +91 98765 08642 | Yes |

The `caller_<id>` frames show the card over a dark call screen. `caller_behind_light` (light call screen) and `caller_behind_banner` (screen on, call pop-up) show the same card over other screens. The grey shapes stand for another app. They are not part of the design.

## 4. OTP Card

| Part (top to bottom) | Size and style | Colour | Gap |
|---|---|---|---|
| Window | Margin 16 dp each side (today 12). `y = status bar height + 8 dp`, as today. No auto close |  |  |
| Card | Radius 24 dp, border 1 dp, padding: sides 16, top 4, bottom 16 dp | island, edge |  |
| Header | Min height 48 dp. `ic_card_mark` 16 dp, 8 dp, CallGuard (brand), 6 dp, SMS · time (small). Wraps when large | ink2, ink, ink2 |  |
| Close | 48 x 48 dp button, `ic_card_close` 24 dp, end margin -12 dp. Content description: Close | ink |  |
| Sender | 40 dp avatar (rules of section 3; `??` when the title has no letter), 12 dp, title (rowTitle, 2 lines) | raised, ink | 4 dp |
| Code | code style. The raw code, not grouped. Focusable for screen readers | ink | 12 dp |
| Snippet | small, 2 lines (3 when large) | ink2 | 4 dp |
| Text with no code | body, 3 lines (6 when large). No Copy button | ink | 8 dp |
| Copy OTP | Full width, min height 56 dp, fully round, `ic_card_copy` 20 dp, 8 dp, button style. After a tap: `ic_card_check` and Copied for 1.5 s | primary, onPrimary | 16 dp |

Unchanged: a tap on the card opens the thread and the card stays; only Close removes it; clipboard label and sensitive flag; content description "One-time code from {title}". The green slab, the side bar and the Doto and Space Mono fonts go away.

### States

Pictures: `png/<day|night>-otp_<id>[-big].png` (the phone) and `png/<day|night>-card_otp_<id>[-big].png` (the card alone, on a narrow 360 dp screen).

| Id | State | Sender | Code | Message | Button |
|---|---|---|---|---|---|
| `code` | 6-digit code | Nimbus Bank | 482915 | 482915 is your one-time code for a payment of Rs 1,250. Do not share it. | Copy OTP |
| `copied` | Copied | Nimbus Bank | 482915 | 482915 is your one-time code for a payment of Rs 1,250. Do not share it. | Copied |
| `long` | Long code | Nimbus Travel | G-482915 | Use G-482915 to confirm your booking. It ends in 10 minutes. | Copy OTP |
| `number` | Number as sender | +91 98765 04321 | 7319 | Use 7319 to sign in. It ends in 10 minutes. | Copy OTP |
| `nocode` | No code found | Nimbus Pay | None | Your one-time password is in the Nimbus app. Open the app to see it. Do not share it with anyone who calls you. | None |

Copy OTP and Close work as today. A tap on the rest of the card opens the text thread. The card stays until Close. The grey shapes stand for another app. They are not part of the design.

## 5. Large Text and Preview

- fontScale 1.5 or more: no avatar on either card.
- Fixed heights become minimum heights. Numbers wrap. Only names, titles and message text may end with an ellipsis.
- `OverlayCardPreview` draws the same card as section 3.

## 6. Notifications

- Android draws every layout. Keep channel IDs, channel names, importance, actions and tap targets.
- Accent: `setColor(primary)` on every notification, from `values` and `values-night` colour resources. Colour carries no meaning.
- Caller ID and blocked notices get `BigTextStyle` with the same text, so the whole line shows when open.
- No custom notification layout and no `setColorized`.
- In notification titles and text, put no-break spaces (U+00A0) inside a formatted number, so a line never splits it. Do not change `displayNumber` itself.

| Small icon | Used by |
|---|---|
| `ic_stat_callguard` | Caller ID, card fallback |
| `ic_stat_ringing` | Ringing and silenced calls |
| `ic_stat_call` | Call in progress (both forms), call ended |
| `ic_stat_block` | Blocked calls |
| `ic_stat_message` | New, one-time code, silenced, picture or group |

**Caller ID text order:** spam: `Likely Spam · score · number · source · confidence`. Else: `number · source · confidence`. Saved contact and no match have no confidence. Add a new label function for these words; do not change `SourceKind.label()`.

Files: [`assets/ic_stat_callguard.xml`](assets/ic_stat_callguard.xml), [`assets/ic_stat_ringing.xml`](assets/ic_stat_ringing.xml), [`assets/ic_stat_call.xml`](assets/ic_stat_call.xml), [`assets/ic_stat_block.xml`](assets/ic_stat_block.xml), [`assets/ic_stat_message.xml`](assets/ic_stat_message.xml).

### Every notification

Pictures: `png/<day|night>-notif_<group>[-big].png`. A `_end` picture shows the same list scrolled to its end. The shade in the pictures is a close copy of Android, not an exact one. CallGuard sets only the words, the small icon and the accent colour. Android draws the Answer, Decline and Hang up buttons of a call notification and picks their colours. Every small icon also changes from a stock Android icon.

#### Ringing call (`notif_ring`)

| Id | Notification | Channel | Small icon | Title | Text | Buttons | Today, when the words change |
|---|---|---|---|---|---|---|---|
| N1 | Pop-up, Android 12 and later | `incoming_calls` | `ic_stat_ringing` | Anita Rao | Incoming call | Decline, Answer | Same words |
| N2 | Plain: older Android, or CallGuard open | `incoming_calls_silent` | `ic_stat_ringing` | +91 98765 07777 | Incoming call | Decline, Answer | Same words |
| N3 | Silenced, hidden number | `silenced_calls` | `ic_stat_ringing` | Private number | Silenced call | Decline, Answer | Title PRIVATE NUMBER |

#### Call in progress (`notif_ongoing`)

| Id | Notification | Channel | Small icon | Title | Text | Buttons | Today, when the words change |
|---|---|---|---|---|---|---|---|
| N4 | Android 12 and later | `ongoing_calls` | `ic_stat_call` | Anita Rao | Ongoing call | Hang up | Same words |
| N5 | Plain form (on hold, calling) | `ongoing_calls` | `ic_stat_call` | Ravi Menon | On hold | Hang up | Same words |
| N6 | Call ended (shown for a moment) | `ongoing_calls` | `ic_stat_call` | Call ended | None | None | Same words |

#### Caller ID and blocked (`notif_screen`)

| Id | Notification | Channel | Small icon | Title | Text | Buttons | Today, when the words change |
|---|---|---|---|---|---|---|---|
| N7a | Caller ID, saved contact | `caller_id` | `ic_stat_callguard` | Anita Rao | +91 98765 01234 · Saved contact | None | +91 98765 01234 · CONTACT · HIGH |
| N7b | Caller ID, likely spam | `caller_id` | `ic_stat_callguard` | Quick Loans Desk | Likely Spam · 90 · +91 98765 00002 · CNAP · High | None | +91 98765 00002 · CNAP · HIGH · LIKELY SPAM · 90 |
| N7c | Caller ID, unknown | `caller_id` | `ic_stat_callguard` | Unknown Caller | +91 98765 07777 · No name found | None | UNKNOWN. +91 98765 07777 · NO MATCH |
| N8a | Blocked, with a name | `blocked` | `ic_stat_block` | Blocked Quick Loans Desk | Call rejected · +91 98765 00002 | None | Same words |
| N8b | Blocked, number only | `blocked` | `ic_stat_block` | Blocked +91 98765 07777 | Call rejected | None | Same words |
| N8c | Blocked, hidden number | `blocked` | `ic_stat_block` | Blocked private number | Call rejected | None | Same words |
| N9 | Stand-in when the card cannot show | `caller_id` | `ic_stat_callguard` | Quick Loans Desk | Likely Spam · WhatsApp call · +91 98765 00002 | None | LIKELY SPAM · WHATSAPP CALL · +91 98765 00002 |

#### Messages (`notif_messages`)

| Id | Notification | Channel | Small icon | Title | Text | Buttons | Today, when the words change |
|---|---|---|---|---|---|---|---|
| N10 | New text | `messages` | `ic_stat_message` | Anita Rao | I am at the gate. Please open. | Reply, Mark read | Same words |
| N11 | One-time code, card is showing | `otp_silent` | `ic_stat_message` | Nimbus Bank | 482915 is your one-time code. Do not share it. | Reply, Mark read, Close | Same words |
| N12 | Silenced text | `messages_silent` | `ic_stat_message` | +91 98765 04321 | An offer for you. Reply to know more. | Reply, Mark read | Same words |
| N13 | Picture or group message | `messages` | `ic_stat_message` | Picture or group message | A picture or group message arrived. CallGuard cannot show it yet. | None | Same words |

## 7. App Icon

- The mark is the CallGuard icon of the company brand set, in brand colours. Background `#FBF6EC`, no night variant.
- Mark size 48.5 x 49.8 dp on the 108 dp layer. Farthest point 26.6 dp from the centre (safe radius 33 dp).
- Monochrome layer: one ripple ring and gaps between the faces, so it reads in one colour.
- `ic_launcher_round.xml` is the same as `ic_launcher.xml`.

Files: [`assets/ic_launcher.xml`](assets/ic_launcher.xml), [`assets/colors.xml`](assets/colors.xml), [`assets/ic_launcher_foreground.xml`](assets/ic_launcher_foreground.xml), [`assets/ic_launcher_monochrome.xml`](assets/ic_launcher_monochrome.xml).

### Pictures

- `png/<day|night>-icon[-big].png`: the icon on a home screen.
- `png/<day|night>-icon_themed[-big].png`: the themed icon (Android 13 and later).
- `png/<day|night>-icon_sheet.png`: today and new, themed, the shapes that phones use, the sizes, the three layers and the notification icons. In the layers, the dashed circle is the 66 dp safe zone and the thin circle is the 72 dp area that a phone shows.

## 8. Card Drawables

Files: [`assets/ic_card_mark.xml`](assets/ic_card_mark.xml), [`assets/ic_card_close.xml`](assets/ic_card_close.xml), [`assets/ic_card_copy.xml`](assets/ic_card_copy.xml), [`assets/ic_card_check.xml`](assets/ic_card_check.xml).

## 9. Contrast (WCAG), from the tokens

Text needs 4.5 to 1 or more. Edges need 3 to 1 or more.

| Text or edge | On | Needs | Day | Night |
|---|---|---|---|---|
| ink | island | 4.5 | 14.65 | 14.71 |
| ink2 | island | 4.5 | 6.11 | 6.88 |
| ink | raised | 4.5 | 12.66 | 12.97 |
| ink | dangerWash | 4.5 | 11.93 | 13.12 |
| ink2 | dangerWash | 4.5 | 4.98 | 6.13 |
| danger | dangerWash | 4.5 | 5.23 | 6.58 |
| onPrimary | primary | 4.5 | 13.83 | 13.83 |
| edge | island | 3.0 | 3.60 | 4.54 |
| ink2 | island | 3.0 | 6.11 | 6.88 |

## 10. Not checked

- No Android build of this design exists yet. Fonts, wrapping and TalkBack on a device are not checked.
- The pop-up height is measured only with the AOSP Phone app on an emulator.
- The notification shade in the pictures is a close copy of Android, not Android.
