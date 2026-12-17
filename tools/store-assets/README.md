# Store assets

The app icon family and the Google Play listing graphics, built from code so they stay in step.

- **Icon:** a dusk sun sliced into layers by soft waves, standing for the layers of a scene.
  `icon/build-icon.ts` draws it once. The same geometry becomes:
  - the Android adaptive icon (vector foreground, background and monochrome layers);
  - the notification icon;
  - the Play icon (512 px);
  - the iOS icons (1024 px: light, dark and tinted);
  - the in-app mark and the media artwork.
- **Play graphics:**
  - 8 phone screenshots (1080×1920);
  - 8 tablet screenshots (2560×1440), the same set for the 7- and 10-inch sections;
  - the feature graphic (1024×500).

  They are written in the fastlane layout under `fastlane/metadata/android/en-US/images/`.

## Rebuild

```sh
cd tools/store-assets
npm install                      # TypeScript and Node types, for `npm run typecheck` only
./render.sh icons                # icon family -> androidApp, core/ui, iosApp, fastlane icon.png
./render.sh screens              # screenshots + feature graphic -> fastlane/
npm run typecheck
```

`render.sh` uses headless Google Chrome and nothing else. Node 26 runs the `.ts` files directly.

Review pages are written to `screens/out/` (git-ignored):
- `phone-sheet.png` and `tablet-sheet.png` show each set side by side, the way the store lines them up.
- Each slide's `.html` file opens in a browser.

## What goes on a slide

`screens/slides.ts` holds the copy and picks the capture for each slide. Two rules:

- **Real UI only.** Every screen and every enlarged callout is cropped from a real capture in
  `captures/`. Nothing is mocked or redrawn.
- **True claims only.** Each sentence describes something the app does today. There are no rankings
  ("#1", "best"), no sound counts (the catalog changes) and no prices.

## Retaking the captures

The captures are 1080×2400 (phone, `adb shell wm size 1080x2400`) and 2560×1600 (tablet, landscape).
Run one emulator at a time and use a debug build; it carries the same bundled sound pack as a
release build, so all built-in sounds appear. The device setup:

- dark theme: `adb shell cmd uimode night yes`;
- English;
- the device clock at 22:15 (`adb root`, `adb shell date`), so that Scenes opens with the Sleep group;
- SystemUI demo mode, with the clock at 22:15 and full battery and Wi-Fi.

The AI slide shows a sentence before it is sent, so no capture needs the API proxy.
