# Tune what CallGuard blocks

You set how unknown callers, spam, and non-contact texts are handled from the toggles under **Protection** and **Texts That Ring** on the **Guard** tab. You need the call screening role granted for any call rule to run, and Contacts access for Contacts Only to do anything.

Every rule lives on this one screen. The numbers themselves live in the allow and block lists, covered in [Manage the allow and block lists](../how-to/manage-lists.md).

## The controls

| Row | Default | What it does |
|---|---|---|
| **Contacts Only** | On | Blocks calls and texts from numbers that are not in your contacts, unless a kind in **Texts That Ring** rings. |
| **Silence Mode** | Off | Mutes unknown calls and unknown texts. With **Unknown Callers** set to **Block**, rejects unknown calls. |
| **Ignore Mode** | Off | Sends texts from non-contacts to the Spam tab with no alert. |
| **Unknown Callers** | Silence | Picks between silencing and rejecting an unknown call. |
| **Block Spam** | Off | Rejects calls scored 70 or more. |
| **Show Card for Unknown** | On | Draws the caller card over other apps for unknown numbers. |

Every setting, with its storage key and its default, is in the [settings reference](../reference/settings.md).

Silence Mode is the master switch for unknown callers, and it also applies to texts even though its subtitle mentions calls only. A text whose kind rings is not silenced. The **Unknown Callers** choice between **Silence** and **Block** takes effect only while Silence Mode is on, and only for a call with no contact match and no name from any source.

**Block Spam** affects calls only. A text that looks like spam goes to the Spam tab whether the toggle is on or off.

A call that scores 70 or more arrives flagged. With CallGuard as the default phone app, the ringing screen shows **Likely Spam** and the score:

![Ringing screen for an unknown caller tagged Likely Spam with score 100, with Answer and Decline](../images/spam-call.png)

## How a call is decided

CallGuard applies the rules in this order and stops at the first match:

1. Number in the block list: reject.
2. Number in the allow list: ring.
3. Contacts Only, and the caller is not a contact: reject.
4. Spam score of 70 or more with **Block Spam** on: reject.
5. Spam score of 70 or more: mute.
6. Not a contact, no name, and Silence Mode on: mute or reject, per **Unknown Callers**.
7. Anything else: ring.

## How a text is decided

Texts use their own order, which is set out in [How CallGuard decides which texts ring](../explanation/message-filtering.md). The **Texts That Ring** switches matter most here. A text from someone who is not a contact rings when its kind is on, unless it looks like spam, even with **Contacts Only** or **Silence Mode** on.

## Contacts Only needs Contacts access

The rule is on by default, and it cannot work without `READ_CONTACTS`. While the permission is missing, the app drops the rule before deciding, so a call is never blocked by a check it cannot run, and the row shows a **Grant contacts** button. Tap it to grant.

Android forwards calls from your contacts to a third-party screening service as well, so the platform does not filter them out before the app sees them. Confirmed on API 36 with CallGuard holding `ROLE_CALL_SCREENING`: a call from a saved contact was bound to `CallGuardScreeningService` and screened, and Telecom's own record for that call carried `mIsInContacts=true`. Contacts ring because the contacts-only rule never blocks a contact, not because the platform skips them.

## When the answer arrives late

The screening service has 2500 ms (`SCREENING_DEADLINE_MILLIS`) to answer an incoming call. If name resolution and spam scoring take longer, the call is answered on the block list alone: a block-listed number is still rejected, and everything else rings. The late result is dropped, and the call log records the answer that went out. No setting changes this.

## Verify

Call your device from another phone whose number you added to the block list. The call does not ring, and the **Recents** row for it carries a **Blocked** tag. Call again from a saved contact with Contacts Only on: it rings normally.

## Troubleshooting

- **Unknown callers still reach the phone with Silence Mode on**: **Unknown Callers** is set to **Silence**, so the call arrives without sound and stays in the call log. Set it to **Block** to reject those calls.
- **Nothing is blocked and the screening role is held**: Contacts Only does nothing without `READ_CONTACTS`. Grant Contacts access and try again.
- **A number you allow-listed was still blocked**: the block list is checked first, and a number cannot sit on both lists. See [Manage the allow and block lists](../how-to/manage-lists.md).

## Related

- [Manage the allow and block lists](../how-to/manage-lists.md)
- [Make CallGuard the default phone app](../how-to/set-as-default-dialer.md)
