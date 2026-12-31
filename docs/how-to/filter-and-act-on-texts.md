# Filter texts by kind and act on many at once

Narrow the **Messages** list to the kinds of text you want, then mark read, block, allow, mark spam, or delete many conversations in one step. Mark read and delete change the texts only when CallGuard is the default SMS app; see [Make CallGuard the default SMS app](set-as-default-sms-app.md).

## The two tabs

**Inbox** holds the texts that reached you. **Spam** holds spam, held-back, and blocked senders, with no alerts. A sender goes to **Spam** when its newest text scores 60 or more for spam, when you mark it spam, or when the filter rules held it back. The allow list and a **Not spam** mark keep a sender in **Inbox**. A contact never moves to **Spam** on its score alone.

Each row shows the kind of its newest received text under the time, such as `Banks`. On the **Spam** tab the row also shows the spam score, such as `Scam · 87`.

## Filter by kind

1. Open the **Messages** tab and pick **Inbox** or **Spam**.
2. In the chip row under the tabs, tap one or more kinds, such as **OTP** or **Banks**. The row lists only the kinds that the open tab holds.
3. Tap a chip again to drop it. With no chip on, every kind shows.

Switching tabs clears the chips. A conversation with only texts you sent has no kind, so it is hidden while a chip is on. When nothing matches, the list says `No matches`.

## Act on many conversations

1. Tap **Select** at the right end of the line under the tabs.
2. Tap each conversation you want. A filled circle with a check marks it. Tap **Select all** to pick every visible conversation, and tap it again to clear them.
3. Tap an action in the bar at the bottom. **More** opens a menu with the last three rows:

| Action | What it does |
|---|---|
| **Mark read** | Marks the texts read and clears their notifications. |
| **Block** | Adds the senders to the block list. |
| **Delete** | Asks first, then deletes the conversations from the phone. |
| **More**, **Allow sender** (**Move to inbox** on the Spam tab) | Adds the senders to the allow list. |
| **More**, **Mark as spam** | Marks the numbers as spam and moves the conversations to **Spam**. |
| **More**, **Not spam** | Marks the numbers as not spam and moves the conversations to **Inbox**. |

The action applies only to picked conversations that the chips still show. Selection ends after the action. To leave without acting, tap the X button or press Back.

## Verify

After **Mark as spam**, the picked conversations leave **Inbox** and move to **Spam**. After **Delete**, the conversations are gone from both tabs.

## Troubleshooting

- **The action buttons are dim**: no visible conversation is picked. Pick one, or clear the chips so the picked ones show again.
- **A spam-marked sender is still in Inbox**: the sender is on the allow list, which wins over a spam mark. Remove it first; see [Manage the allow and block lists](manage-lists.md).
- **Mark read leaves the texts unread**: CallGuard is not the default SMS app, so it clears the notification but cannot change the texts.

## Related

- [Why some texts ring and others stay quiet](../explanation/message-filtering.md): the kinds, the spam score, and what a spam mark changes.
- [Manage the allow and block lists](manage-lists.md)
