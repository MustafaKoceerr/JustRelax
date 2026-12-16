<img src="fastlane/metadata/android/en-US/images/featureGraphic.png" alt="JustRelax: layer sounds into your own calm" width="100%">

# JustRelax

A relaxing-sounds app: open it, tap a ready-made scene and it plays. Layer rain, waves, fire and birds into your own scene, let AI build one from a sentence, and fall asleep as the scene fades out with the timer.

[![Get it on Google Play](https://img.shields.io/badge/Google%20Play-JustRelax-3ddc84?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=com.mustafakoceerr.justrelax)
[![CI](https://github.com/MustafaKoceerr/JustRelax/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/MustafaKoceerr/JustRelax/actions/workflows/ci.yml)
![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin%20Multiplatform-2.4.20-7f52ff?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285f4?logo=jetpackcompose&logoColor=white)
![SwiftUI](https://img.shields.io/badge/SwiftUI-iOS%2027-f05138?logo=swift&logoColor=white)

## What it does

<table>
  <tr>
    <td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_layers.png" width="200" alt="Your calm, layer by layer"></td>
    <td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_ai.png" width="200" alt="Describe a moment, hear it"></td>
    <td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_sleep.png" width="200" alt="Sleep timer"></td>
    <td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/7_your_sounds.png" width="200" alt="Bring your own sounds"></td>
  </tr>
</table>

- **Three tabs: Scenes, Sounds, AI.** The app opens on Scenes. Tap a card and it plays; tap again and it stops. The last scene waits, paused, the next time you open the app.
- **19 ready-made scenes**, grouped as Sleep, Focus and Unwind, such as "Tent in the rain" and "Rainy café". Open the player to change each sound's level and how often it comes, and save the result as your own scene.
- **Scenes, not loops.** Steady sounds (rain, a fan) loop seamlessly. Others (thunder, an owl) drift in now and then, at a frequency you choose.
- **Falling asleep with the scene.** Pick a sleep timer in the player. In its last part the scene dozes off: thunder and owls thin out and stop, rain and waves fade slowly.
- **Sounds come with the app.** 51 sounds ship inside the Android app, so the first tap plays without a connection. Add your own from a file or from Freesound.org (trim and loop them) on the Sounds tab.
- **AI scenes.** Describe a place or a feeling, and a scene is built from the sounds on your device. The notice under the text box says what is sent to OpenAI.
- Playback continues in the background, with lock-screen controls.
- 12 languages, light and dark themes, phone and tablet layouts. No ads and no subscription.

## Why I built it

I started JustRelax in November 2025 as my first app on Google Play. Version 1 worked, but it was a plain sound player and it didn't stand out.

In October 2026 I rebuilt it from the ground up. I had two goals: make it something I want to fall asleep to, and use it to practise modern mobile development the way the platforms intend it:
- one real media player instead of workarounds;
- Google's architecture guidance;
- adaptive layouts;
- a shared Kotlin core with a native UI on each platform.

I measured instead of guessing, with Macrobenchmark and Perfetto traces on a real phone. I shipped it as 3.0.0. The next version reworks the first minute: three tabs instead of five, ready-made scenes, and the sounds inside the app.

## How it works

```mermaid
flowchart LR
  UI["Compose (Android)<br/>SwiftUI (iOS)"] --> VM["Shared Kotlin ViewModels"]
  VM --> Repo["Repositories"]
  VM --> Player["Soundscape player<br/>Media3 / AVAudioEngine"]
  Repo --> DB[("SQLDelight")]
  Repo --> CDN["Cloudflare R2 CDN<br/>sound pack"]
  Repo --> Worker["Cloudflare Worker"]
  Worker --> AI["OpenAI"]
  Worker --> FS["Freesound"]
```

- **Kotlin Multiplatform, native UI.**
  - ViewModels, repositories and the audio engine's logic are shared Kotlin.
  - Android draws them with Jetpack Compose and iOS with SwiftUI; SKIE turns Flows into Swift async sequences.
- **One real player.**
  - On Android, the mixer is a single Media3 `Player` inside a `MediaSessionService`. Audio focus, headphone unplugging, background playback and system media controls all come from the platform.
  - On iOS, the same scene plays on one `AVAudioEngine`.
- **Offline-first data.**
  - The sound catalog is cached in SQLDelight. On Android it is read from the APK, so every sound plays without a connection; iOS still syncs it from a Cloudflare R2 CDN.
  - The architecture follows [Now in Android](https://github.com/android/nowinandroid): UI → data layers, with unidirectional `StateFlow` state.
- **No API keys in the app.**
  - AI and Freesound requests go through a Cloudflare Worker (TypeScript).
  - The Worker opens short sessions only for apps that pass Play Integrity (App Attest on iOS), and it rate-limits each install.
- **Assets from code.**
  - The icon family and these store graphics are generated by a TypeScript script and rendered with headless Chrome ([`tools/store-assets`](tools/store-assets/README.md)).
  - The sound pack is built by a Python pipeline ([`tools/sound-pipeline`](tools/sound-pipeline/README.md)).
- **Modules.**
  - `core:*` holds the models, data, playback engine, network, database and shared UI pieces.
  - `feature:home` (Scenes), `library` (Sounds), `scene` (the player and sleep timer), `ai`, `settings`, `splash`, `mysounds` and `freesound` each have shared logic and an Android `ui` module.
  - `feature:mixer`, `timer` and `saved` no longer have an Android `ui` module; their shared code stays for the iOS app.

## Tech stack

| Area | Technology |
|---|---|
| Language and build | Kotlin 2.4.20, Kotlin Multiplatform, Gradle convention plugins (`build-logic`), AGP 9 |
| Android UI | Jetpack Compose (BOM 2026.09.00), Material 3, Material 3 Adaptive, Navigation 3 |
| iOS UI | SwiftUI (iOS 27, Swift 6), SKIE |
| State and DI | ViewModel + `StateFlow`, Kotlin Coroutines, Koin |
| Data | SQLDelight, DataStore, Ktor, kotlinx.serialization, Okio |
| Audio | Media3 (ExoPlayer, MediaSession, Transformer), SoundPool, AVAudioEngine |
| Backend | Cloudflare Workers (TypeScript), Cloudflare R2, OpenAI API, Freesound API |
| Security | Play Integrity, App Attest; secrets only on the server |
| Observability | Firebase Analytics and Crashlytics, only after the user agrees |
| Performance | Macrobenchmark, Baseline Profiles, Perfetto |
| Tests and CI | kotlin.test, Turbine, Robolectric, Compose UI tests, Ktor MockEngine, Swift Testing, vitest, Python unittest, GitHub Actions |

## Quality

- **Tests:** Kotlin unit tests, plus Swift, Worker (vitest) and sound-pipeline tests. All of them run in CI on every pull request, together with the iOS build and the database migration check.
- **Startup:** a Baseline Profile brought cold start from 764 ms to 571 ms on a Samsung Galaxy A52, measured on 3.0.0 ([results](docs/perf/results.md)).
- **Privacy:** no ads, no tracking, and analytics only with consent ([privacy policy and terms](docs/legal)).

## Build

```sh
./gradlew :androidApp:installDebug                  # run on a device or emulator
./gradlew testAndroidHostTest testDebugUnitTest     # Kotlin unit tests
./gradlew :core:database:verifySqlDelightMigration  # database migrations
```

- **iOS:** pass `-Pjustrelax.ios.enabled=true` (or set it in `gradle.properties`) and open `iosApp/` in Xcode 27.
- **Strings:** Android's `strings.xml` files are the source. Run `python3 tools/strings/strings.py xcstrings` to update the iOS String Catalog.
- **More docs:**
  - the API Worker: [`server/api-proxy`](server/api-proxy/README.md);
  - the sound pack: [`tools/sound-pipeline`](tools/sound-pipeline/README.md);
  - the store graphics: [`tools/store-assets`](tools/store-assets/README.md).

## License

[Apache License 2.0](LICENSE)
