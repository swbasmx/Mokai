<p align="center">
  <img src="design/flow.svg" alt="Mokai" width="120">
</p>

# Mokai

[Español](README.md) · [GPL-3.0](LICENSE) · [Changelog](CHANGELOG.md)

A native Android app for managing personal finances locally, clearly, and privately.

## What it offers

- **Local accounts** for debts, investments, and savings.
- **One currency per account**, with no automatic conversion.
- **Transactions and goals** with history, filters, and summaries; progress integrated into the cover.
- **Search from the top bar** and compact circular actions.
- **Trash** purged on open after 30 days.
- **Export** to PDF and CSV.
- **Optional lock** to protect access.
- **Backups** as `.mokai` files, with an optional password.
- No ads, no cloud accounts, and no Google Play.

## Download

Version **1.1.0**. Requires **Android 8+**.

- [Mokai-armeabi-v7a.apk](https://github.com/swbasmx/Mokai/releases/latest/download/Mokai-armeabi-v7a.apk)

Use this APK on 32-bit Android. Before updating, create a backup in Settings and install the APK over the previous version without uninstalling. The SHA-256 checksum is available on [GitHub Releases](https://github.com/swbasmx/Mokai/releases/latest).

## Build

- Kotlin + Jetpack Compose
- JDK 17 · Android SDK 35 · Gradle 8.9

```bash
gradle testDebugUnitTest assembleDebug -Pabi=armeabi-v7a
```

## Privacy

Mokai stores data on the device. The app does not encrypt local data on its own, and it uses no ads or remote accounts. External links open in the browser. See [PRIVACY.md](PRIVACY.md) for details.

## Languages

- Español: [README.md](README.md)
- English: [README.en.md](README.en.md)
