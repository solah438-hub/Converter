![LKR to MVR, an Android app by Ahmed Solah](docs/banner.svg)

<p align="center">
  <a href="https://github.com/solah438-hub/Converter/releases/latest/download/LKR-to-MVR.apk"><img alt="Download signed APK" src="https://img.shields.io/badge/Download_APK-70E4C5?style=for-the-badge&amp;logo=android&amp;logoColor=0D2329"></a>
  <a href="https://github.com/solah438-hub/Converter/releases"><img alt="Releases" src="https://img.shields.io/github/v/release/solah438-hub/Converter?style=for-the-badge&amp;color=FFE1A3&amp;labelColor=15292F"></a>
  <img alt="Android 8.0 or newer" src="https://img.shields.io/badge/Android-8.0%2B-203F42?style=for-the-badge">
</p>

Type a price in Sri Lankan rupees and the rufiyaa total rolls into place above it. Tap a preset for a common amount or copy the formatted result to share it.

**[Download the latest APK](https://github.com/solah438-hub/Converter/releases/latest/download/LKR-to-MVR.apk)** · [Release notes](CHANGELOG.md) · [Report an issue](https://github.com/solah438-hub/Converter/issues)

<img align="right" width="230" src="docs/converter.png" alt="LKR to MVR showing 1,000 rupees converted to 46.18 rufiyaa in dark mode">

## On your first trip

1. Open the APK on an Android 8.0 or newer device and confirm installation. Android may ask you to allow installs from your browser.
2. Open **LKR to MVR** while online once to save a rate. The bottom of the screen shows its source, date and last successful check.
3. Enter an amount or tap a shortcut. If you lose reception, the saved rate stays available. Tap refresh when you reconnect.

| In Settings | Choose |
| --- | --- |
| Appearance | Dark, light or system colours |
| Precision | 0, 2, 3 or 4 decimal places |
| Keyboard | The custom number pad opens on launch with subtle haptics by default. With **Open keyboard on launch** enabled, it also reopens when you return from the background. Hold backspace to delete continuously. You can turn off haptics or switch to the system keyboard. |
| Rates | Enable or disable daily background refresh |
| App updates | Check GitHub, review release notes and download a signed update |

<br clear="right">

## Where the numbers come from

[Frankfurter](https://api.frankfurter.dev/v2/rate/LKR/MVR) returns MVR per 1 LKR directly. If the request fails, [ExchangeRate-API](https://www.exchangerate-api.com/) supplies the [same pair](https://open.er-api.com/v6/latest/LKR). Both are reference rates. A bank, exchange counter or card issuer may apply a different rate or fee.

The app multiplies the entered amount by the rate using `BigDecimal`, then rounds once with `HALF_UP`. It rejects invalid, future-dated, excessively old or regressing quotes. WorkManager schedules network-connected refreshes roughly every 24 hours.

**Privacy** · Amounts stay on the device. Rate providers receive requests for the currency pair and GitHub receives release checks. No accounts, ads or analytics. Only tapping copy puts an amount on the clipboard.

## Build locally

Use JDK 21 and Android SDK 36 with Build Tools 36.0.0. Set `ANDROID_HOME` to your SDK directory.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

On Windows use `.\gradlew.bat`. Find the debug APK under `app/build/outputs/apk/debug/`.

| Source | Responsibility |
| --- | --- |
| [MainActivity](app/src/main/java/com/eclipsevault/lkrmvr/MainActivity.kt) and [Settings](app/src/main/java/com/eclipsevault/lkrmvr/Settings.kt) | Jetpack Compose, Material 3, editing and animation |
| [Money](app/src/main/java/com/eclipsevault/lkrmvr/Money.kt) | Quote validation, grouping and decimal arithmetic |
| [Rates](app/src/main/java/com/eclipsevault/lkrmvr/Rates.kt) | OkHttp, DataStore and WorkManager |
| [Updates](app/src/main/java/com/eclipsevault/lkrmvr/Updates.kt) | ViewModel, StateFlow, version checks and verified downloads |

## Publishing an update

Keep the original signing key and password backed up securely outside Git. Release signing uses `.private/release.p12` with alias `converter` and the password in `.private/password`. Without them the release build is unsigned.

1. Increase both `versionCode` and `versionName` in `app/build.gradle.kts`. Update the changelog.
2. Run `./gradlew :app:testDebugUnitTest :app:assembleRelease`. Verify the signature with `apksigner verify --verbose app/build/outputs/apk/release/app-release.apk`.
3. Publish a stable GitHub release tagged `vMAJOR.MINOR.PATCH` matching the app version. Mark it latest and attach exactly one signed APK named `LKR-to-MVR.apk`.

On launch the app checks the latest stable release. Downloads start on request. The app checks size, GitHub’s SHA-256 digest when supplied, package ID, version and signing certificate. Android asks for permission and final confirmation. Debug installations use a different certificate and cannot accept production updates.
