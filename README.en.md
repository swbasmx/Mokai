<p align="center">
  <img src="design/flow.svg" alt="Mokai logo" width="120">
</p>

<h1 align="center">Mokai</h1>

<p align="center">A simple Android app to keep track of your money on your own phone.</p>

<p align="center">
  <a href="README.md">Español</a> · <a href="README.en.md">English</a> · <a href="https://github.com/swbasmx/Mokai">GitHub</a> · <a href="LICENSE">GPL-3.0</a>
</p>

---

## What is Mokai?

Mokai is a free, open-source money tracker for Android. Enter payments, expenses and deposits by hand to see what you owe, how much a project has cost or how close you are to a savings goal. It works offline, with no ads, bank connection or sign-up.

An account in Mokai is a separate record for one debt, project or savings goal. Each has its own currency. Mokai keeps totals separate and does not convert currencies.

## Screenshots

<p align="center">
  <a href="captures/inicio.jpg"><img src="captures/inicio.jpg" alt="Mokai home screen showing account overview" width="23%"></a>
  <a href="captures/deuda.jpg"><img src="captures/deuda.jpg" alt="Mokai debt account example for a hardware store" width="23%"></a>
  <a href="captures/inversion.jpg"><img src="captures/inversion.jpg" alt="Mokai account example for a coffee shop with spent amounts" width="23%"></a>
  <a href="captures/ahorro.jpg"><img src="captures/ahorro.jpg" alt="Mokai savings account example for a motorcycle goal" width="23%"></a>
</p>

<p align="center"><sub>Home · Debts · Investments · Savings — Tap a screenshot to enlarge it.</sub></p>

## Which account should I choose?

| Account | Example from the screenshots |
|---|---|
| **Debt** | You owe a hardware store $100. Record a $40 payment and the balance drops to $60. You can also track money people owe you. |
| **Investment** | Your coffee shop costs $1,500 for staff, $2,500 for materials and $2,000 for rent. Track each category separately and see the **$6,000** total. |
| **Savings** | You've saved $1,989 toward a $250,000 motorcycle. You can also track deposits and withdrawals without setting a goal. |

## Getting started

1. Download and install the APK for your phone (see below).
2. From **Home**, tap **+ Add**, choose an account type, enter a name and currency, then save.
3. For the coffee shop example, open the investment, tap **+** beside the sections and add **Rent**. Select it, tap **Expense**, enter the amount and date, then save.
4. Tap a transaction to edit it. Use **⋮** on Home to edit or delete an account. Deleted items are recoverable for 30 days in **Settings → Trash**.

## Download and update

Version **1.3.0**. Requires **Android 8+**.

- [Mokai-arm64-v8a.apk](https://github.com/swbasmx/Mokai/releases/latest/download/Mokai-arm64-v8a.apk) — 64-bit (most modern phones)
- [Mokai-armeabi-v7a.apk](https://github.com/swbasmx/Mokai/releases/latest/download/Mokai-armeabi-v7a.apk) — 32-bit (older phones)

Before updating, create a backup in Settings and install the new APK over the current version without uninstalling. The SHA-256 checksum is on [GitHub Releases](https://github.com/swbasmx/Mokai/releases/latest).

## Backups

- **Manual backups:** save a `.mokai` file from Settings. You can protect it with a password. To switch phones, transfer the file and open it under **Settings → Backups**. Check the preview before confirming: restoring replaces the data on the destination phone.
- **Automatic backups:** optional weekly or monthly copies to a folder you choose. These are not encrypted and Mokai keeps the last 5.

## Links

- [GitHub repository](https://github.com/swbasmx/Mokai)
- [Privacy details](PRIVACY.md)
- [License (GPL-3.0)](LICENSE)

<details>
<summary>Build from source (optional)</summary>

Requires Kotlin + Jetpack Compose, JDK 17, Android SDK 35, and Gradle 8.9.

```bash
# 64-bit (arm64-v8a)
gradle testDebugUnitTest assembleDebug -Pabi=arm64-v8a

# 32-bit (armeabi-v7a)
gradle testDebugUnitTest assembleDebug -Pabi=armeabi-v7a
```

</details>
