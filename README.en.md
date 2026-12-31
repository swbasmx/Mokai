<p align="center">
  <img src="design/flow.svg" alt="Mokai" width="120">
</p>

<h1 align="center">Mokai</h1>

<p align="center">
  Local, clear, and private personal finance on Android.
</p>

<p align="center">
  <a href="README.md">Español</a> · <a href="README.en.md">English</a> · <a href="https://github.com/swbasmx/Mokai">GitHub</a> · <a href="LICENSE">GPL-3.0</a> · Android 8+
</p>

---

## Screenshots

<p align="center">
  <a href="captures/deuda.jpg"><img src="captures/deuda.jpg" alt="Mokai debt account: Ferretería del Norte" width="30%"></a>
  &nbsp;
  <a href="captures/inversion.jpg"><img src="captures/inversion.jpg" alt="Mokai investment account: Cafetería" width="30%"></a>
  &nbsp;
  <a href="captures/ahorro.jpg"><img src="captures/ahorro.jpg" alt="Mokai savings account: Moto" width="30%"></a>
</p>
<p align="center"><sub>Ferretería del Norte · Cafetería · Moto</sub></p>

## What it offers

- **Local accounts** for debts, investments, and savings, with one currency per account and no automatic conversion.
- **Transactions and goals** with per-account history (most recent first, even on the same day), filters, and summaries.
- **Quick management** from Home with a per-account menu to edit or delete, plus compact actions in the top bar.
- **Optional gestures** in history: swipe right to repeat, swipe left to request deletion.
- **Private drafts** kept for up to 24 h and photo cropping.
- **Customization** with expandable app icons and interface density.
- **Trash** purged on open after 30 days.
- **Export** to PDF and CSV.
- **Optional lock** to protect access.
- **Backups**: optional automatic weekly/monthly backups, unencrypted, in a chosen folder (keeps the last 5); manual `.mokai` backups with optional encryption.
- No ads, no cloud accounts, and no Google Play.

## Download

Version **1.3.0**. Requires **Android 8+**.

- [Mokai-arm64-v8a.apk](https://github.com/swbasmx/Mokai/releases/latest/download/Mokai-arm64-v8a.apk) — 64-bit (arm64-v8a)
- [Mokai-armeabi-v7a.apk](https://github.com/swbasmx/Mokai/releases/latest/download/Mokai-armeabi-v7a.apk) — 32-bit (armeabi-v7a)

Before updating, create a backup in Settings and install the APK over the previous version without uninstalling. The SHA-256 checksum is available on [GitHub Releases](https://github.com/swbasmx/Mokai/releases/latest).

## Build

- Kotlin + Jetpack Compose
- JDK 17 · Android SDK 35 · Gradle 8.9

```bash
# 64-bit (arm64-v8a)
gradle testDebugUnitTest assembleDebug -Pabi=arm64-v8a

# 32-bit (armeabi-v7a)
gradle testDebugUnitTest assembleDebug -Pabi=armeabi-v7a
```

## Privacy

Mokai stores data on the device. The app does not encrypt local data on its own, and it uses no ads or remote accounts. External links open in the browser. See [PRIVACY.md](PRIVACY.md) for details.

## Languages

- Español: [README.md](README.md)
- English: [README.en.md](README.en.md)
