# CallGuard Play Store graphics

## Files
- `icon-512.png`: 512 x 512 app icon, 32-bit PNG. Sources: `src/icon.svg` (the launcher cube on paper) and `src/icon-512.html`.
- `feature-graphic.png`: 1024 x 500, no alpha. Source: `src/feature.html`.
- `screenshots/01.png` to `06.png`: 1080 x 1920, no alpha. Sources: `src/slide-01.html` to `src/slide-06.html`.
- `../assets/social-preview.png`: 1280 x 640, a copy of the approved `../assets/banner.png`.
- `src/store.css`, `src/slide.css`, `src/slide.js`: shared styles and the phone frame of the slides. The font loads from `../../app/src/main/res/font/`.
- `src/rgba.py`: gives the icon its alpha channel.
- `raw/`: emulator captures used by the templates.
- `listing.md`: Play listing copy.
- `render.sh`: re-renders everything.

## Editing captions
Open `src/slide-0N.html` and change the `<h1>` (two lines at most). The caption must be true on the screen under it. Then re-render.

## Re-rendering
Needs Google Chrome at `/Applications/Google Chrome.app` and `python3`.

    sh store/render.sh              # all graphics
    sh store/render.sh slide-03     # one slide

The slides use a shared phone frame that is not part of this repository. `render.sh` looks for
`design/_shared/LOCKED-device-frame-*` in the folders next to the checkout; set `FRAME_DIR` to the folder that holds
`frame.css` when it is somewhere else.

## Raw captures
Android emulator, 1080 x 2400, day theme, made-up data. The slides cut off the status and navigation bars.

- `a-incoming-call.png` (slide 1): the app's Preview Call screen, a caller who is not a contact.
- `b-spam-call.png` (slide 2): a ringing call marked Likely Spam.
- `g-settings.png` (slide 3): Guard, the Protection switches with Contacts Only on.
- `d-keypad-who.png` (slide 4): keypad with a number and the Who is this card.
- `f-messages.png` (slide 5): Messages with the Inbox and Spam tabs.
- `h-active-call.png` (slide 6): an active call.
- `caller-card.png` (feature graphic): the caller card over a plain page, cut to its edges.
- `c-guard-home.png`, `e-contacts.png`: Guard home and Contacts, not used by a picture.
