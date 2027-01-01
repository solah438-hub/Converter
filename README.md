![LKR to MVR, an Android app by Ahmed Solah](docs/banner.svg)

<p align="center">
  <a href="https://github.com/solah438-hub/Converter/releases/latest/download/LKR-to-MVR.apk"><img alt="Download signed APK" src="https://img.shields.io/badge/Download_APK-70E4C5?style=for-the-badge&amp;logo=android&amp;logoColor=0D2329"></a>
  <a href="https://github.com/solah438-hub/Converter/releases"><img alt="Releases" src="https://img.shields.io/github/v/release/solah438-hub/Converter?style=for-the-badge&amp;color=FFE1A3&amp;labelColor=15292F"></a>
  <img alt="Android 8.0 or newer" src="https://img.shields.io/badge/Android-8.0%2B-203F42?style=for-the-badge">
</p>

<p align="center">
  Enter a price in Sri Lankan rupees and see the total in Maldivian rufiyaa as you type.
</p>

<p align="center">
  <a href="https://github.com/solah438-hub/Converter/releases/latest/download/LKR-to-MVR.apk"><strong>Download the latest APK</strong></a>
  &nbsp; · &nbsp; <a href="CHANGELOG.md">Release notes</a>
  &nbsp; · &nbsp; <a href="https://github.com/solah438-hub/Converter/issues">Report an issue</a>
</p>

<p align="center">
  <a href="docs/converter.png"><img src="docs/converter.png" width="268" alt="Dark mode conversion screen showing 1,000 LKR as 46.18 MVR at the displayed rate"></a>
  <br>
  <sub>Dark mode · Tap the screenshot to enlarge</sub>
</p>

## Get started

1. **Install the APK** on Android 8.0 or later. Android may ask you to allow installs from your browser.
2. **Open the app online once** to save a rate. Its source, date and last successful check appear at the bottom of the screen.
3. **Enter a price** or tap a preset. Tap the copy icon beside the result to share the formatted MVR amount.

### Comparing several prices?

Switch back to the converter and the previous amount is selected. Start typing to replace it, or tap within the amount to edit a single digit. Hold backspace to delete continuously.

## Settings

Under **Settings → Amount entry**, all four switches are on by default.

| Switch | What it does |
| :--- | :--- |
| **Custom number pad** | Uses the themed keypad. Turn it off to use your Android keyboard. |
| **Number pad haptics** | Adds subtle feedback to custom keys. |
| **Open keyboard on launch** | Opens the keyboard at startup and reopens the custom pad when you return. |
| **Select amount on return** | Selects the previous price so your next entry replaces it. |

You can also choose a **dark, light or system theme**, display **0, 2, 3 or 4 decimal places**, and manage daily rate refreshes.

## Rates and offline use

[Frankfurter](https://api.frankfurter.dev/v2/rate/LKR/MVR) supplies the number of MVR per LKR. [ExchangeRate-API](https://www.exchangerate-api.com/) provides the [fallback rate](https://open.er-api.com/v6/latest/LKR). Banks and exchange counters may use different rates or charge fees.

- **Offline** · The last valid rate stays available. Tap refresh when you reconnect.
- **Accuracy** · The app multiplies the LKR amount by the rate using `BigDecimal` and rounds once with `HALF_UP`. It rejects invalid, future-dated, excessively old or regressing quotes.
- **Refreshes** · WorkManager schedules a refresh roughly every 24 hours when connected and daily updates are enabled.

## Privacy and updates

Amounts stay on your device. Rate providers receive requests for the currency pair and GitHub receives release checks. The app has no accounts, ads or analytics.

Open **Settings → App updates** to review release notes and download an update. The app also checks GitHub on launch. It checks the APK size, GitHub’s SHA-256 digest when supplied, package ID, version and signing certificate. Android asks you to confirm installation.

## Developer guide

<details>
<summary><strong>Build locally and explore the source</strong></summary>

Use JDK 21 and Android SDK 36 with Build Tools 36.0.0. Set `ANDROID_HOME` to your SDK directory.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

On Windows use `.\gradlew.bat`. Find the debug APK under `app/build/outputs/apk/debug/`.

| Source | Responsibility |
| --- | --- |
| [MainActivity](app/src/main/java/com/eclipsevault/lkrmvr/MainActivity.kt) and [Settings](app/src/main/java/com/eclipsevault/lkrmvr/Settings.kt) | Jetpack Compose, Material 3, editing and animation |
| [Keypad](app/src/main/java/com/eclipsevault/lkrmvr/Keypad.kt) | Custom number pad, haptics and repeat deletion |
| [Money](app/src/main/java/com/eclipsevault/lkrmvr/Money.kt) | Quote validation, grouping and decimal arithmetic |
| [Rates](app/src/main/java/com/eclipsevault/lkrmvr/Rates.kt) | OkHttp, DataStore and WorkManager |
| [Updates](app/src/main/java/com/eclipsevault/lkrmvr/Updates.kt) | ViewModel, StateFlow, version checks and verified downloads |

</details>

<details>
<summary><strong>Publish a signed update</strong></summary>

Keep the original signing key and password backed up securely outside Git. Release signing uses `.private/release.p12` with alias `converter` and the password in `.private/password`. Without them the release build is unsigned.

1. Increase both `versionCode` and `versionName` in `app/build.gradle.kts`. Update the changelog.
2. Run `./gradlew :app:testDebugUnitTest :app:assembleRelease`. Verify the signature with `apksigner verify --verbose app/build/outputs/apk/release/app-release.apk`.
3. Publish a stable GitHub release tagged `vMAJOR.MINOR.PATCH` matching the app version. Mark it latest and attach exactly one signed APK named `LKR-to-MVR.apk`.

Debug builds use a different certificate and cannot accept production updates.

</details>
