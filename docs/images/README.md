# CallGuard documentation screenshots

One PNG per app screen, rendered from the raw device captures in `docs/images/raw/`.
Every image is a 900x1200 canvas with the phone centred at the captures' true
0.45 ratio (1080x2400). Do not edit the PNGs by hand — edit `src/` and re-render.

| Image | Screen shown | Source capture |
| --- | --- | --- |
| `guard-home.png` | Guard tab: the Protected card, the counts for today, Last identified, and the Allow / Block Lists row | `raw/c-guard-home.png` |
| `incoming-call.png` | Ringing screen for a saved contact, with Answer and Decline | `raw/a-incoming-call.png` |
| `spam-call.png` | Ringing screen for an unknown caller, tagged Likely Spam · 100 | `raw/b-spam-call.png` |
| `keypad.png` | Keypad with a typed number and the Who is this? card above it: no match, spam score 100 | `raw/d-keypad-who.png` |
| `contacts.png` | Contacts list with the All and Favourites chips and the letter dots | `raw/e-contacts.png` |
| `messages.png` | Messages Inbox tab: four conversations with their kinds and unread counts, the Spam tab, and the kind chips | `raw/f-messages.png` |
| `settings.png` | Guard tab scrolled to the Protection switches | `raw/g-settings.png` |
| `active-call.png` | In-call screen: timer, Mute, Keypad, Speaker on, More and End call | `raw/h-active-call.png` |

## Notes on the captures

- The captures are in day mode, and the names and numbers are made up.
- `f-messages.png` shows no permission or default-app banner. The Inbox tab is
  selected, with 6 unread texts, and the Spam tab counts 5.
- `g-settings.png` shows every protection switch off except Show Card for Unknown.
  These are not all the defaults: see the [settings reference](../reference/settings.md).

## Rendering

```sh
docs/images/render.sh            # all eight
docs/images/render.sh keypad     # one shot by name
```

The script checks that the `.screen` box in `src/docs.css` still holds the 0.45
capture ratio before rendering. If that ratio drifts, `object-fit: cover` starts
cropping the top and bottom off the screenshots.
