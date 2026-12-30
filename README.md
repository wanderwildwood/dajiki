<img src="screenshots/icon-512.png" width="96" alt="">

# Typewriter

A text editor that opens in landscape, for writing with a Bluetooth keyboard, with your writing kept as ordinary text files. For the [Mudita Kompakt](https://mudita.com/products/kompakt/) and other E Ink devices with Android 12 or later.

| | | | |
|---|---|---|---|
| ![Today's page](screenshots/1-page.png) | ![A folder of sheets](screenshots/2-files.png) | ![The days you wrote on](screenshots/3-days.png) | ![Search](screenshots/4-search.png) |

## Features

- **Landscape:** stays that way with nothing running behind it, or upright if you prefer.
- **Your folder:** plain `.txt` or `.md` files that a sync app can carry.
- **Diary:** a page for each day and a month view of the days you wrote.
- **Search:** every sheet at once.
- **Safe saving:** saves as you pause, and keeps both copies if a sheet changed elsewhere.
- **Writing space:** full screen, three text sizes, a word count and keyboard shortcuts.
- **Lock:** use the phone's screen lock for the diary or the whole app.

Everything it does, in detail: [the guide](docs/GUIDE.md).

## Good to know

- The lock only keeps out someone holding the phone. The files can still be read by other apps that see the folder.
- If your keyboard types the wrong letters, choose its layout under **Settings → Keyboard layout**.

## Install

Download [dajiki.apk](https://github.com/wanderwildwood/dajiki/releases/latest/download/dajiki.apk) and open it on the phone. For updates, use [InkWell](https://github.com/kongeskog/inkwell) or [Obtainium](https://github.com/ImranR98/Obtainium).

## Privacy

The app has no internet permission and asks for no permissions at all. Your writing stays in the folder you choose. The full list is in the [privacy policy](PRIVACY.md).

## Building

```
./gradlew assembleRelease
```

Without a signing key of your own in `signing/`, the APK comes out unsigned.

## Credits and license

Written from scratch, with Mudita's [MMD](https://github.com/mudita/MMD). The launcher icon's typewriter was drawn by claytonevandavis on the Mudita forum and is used with their permission. The other icons are from Material Symbols (Apache 2.0).

[GPL-3.0-only](LICENSE). Questions and ideas: [Discord](https://discord.gg/UMW8yJg7dQ).
