# TallyKhata Pro 📒✨

[![GitHub Repo](https://img.shields.io/badge/GitHub-Tally--Khata--Pro-181717.svg?style=flat&logo=github)](https://github.com/tufaful/Tally-Khata-Pro)
[![Latest Release](https://img.shields.io/github/v/release/tufaful/Tally-Khata-Pro?style=flat&logo=github)](https://github.com/tufaful/Tally-Khata-Pro/releases)
[![Stars](https://img.shields.io/github/stars/tufaful/Tally-Khata-Pro?style=flat&logo=github)](https://github.com/tufaful/Tally-Khata-Pro/stargazers)
[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](https://github.com/tufaful/Tally-Khata-Pro/blob/main/LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%207.0+-3DDC84.svg?style=flat&logo=android)](https://www.android.com/)
[![Language](https://img.shields.io/badge/Kotlin-2.2+-7F52FF.svg?style=flat&logo=kotlin)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4.svg?style=flat&logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![Database](https://img.shields.io/badge/Storage-Room%20DB-009688.svg?style=flat)](https://developer.android.com/training/data-storage/room)
[![Design](https://img.shields.io/badge/Style-Material%20Design%203-FF7043.svg?style=flat)](https://m3.material.io/)

> **TallyKhata Pro** is a modern, offline-first digital ledger, bookkeeping, and customer credit management Android application built with Kotlin and Jetpack Compose. Engineered for shopkeepers, small business owners, freelancers, and individuals seeking private, fast, and reliable financial accounting.

## 📌 Table of Contents
- [Overview](#-overview)
- [Key Features](#-key-features)
- [How to Install & Run](#-how-to-install--run)
  - [Option 1: Install from GitHub Releases](#-option-1-install-from-github-releases)
  - [Option 2: Build from Source (For Developers)](#-option-2-build-from-source-for-developers)
- [Tech Stack & Architecture](#-tech-stack--architecture)
- [Project Structure](#-project-structure)
- [Privacy & Security](#-privacy--security)
- [Contributing](#-contributing)
- [License](#-license)

---

## 📌 Overview
TallyKhata Pro replaces traditional paper ledgers with a lightning-fast, secure, and intuitive mobile experience. Built with an offline-first philosophy, all financial balances, transactions, customer records, and audit logs remain strictly confidential on your local device—no internet connection required.

### Highlights:
- **100% Offline & Private:** Zero third-party telemetry, ads, or unauthorized cloud tracking. Your business data stays strictly yours.
- **Accurate Balance Calculation:** Automatically computes real-time dues, receivables, and payables across all customers.
- **Voice Transaction Support:** Speak natural phrases to quickly populate amounts and transaction notes.
- **Digital Receipts:** Generate printable, professional transaction vouchers to share with customers via WhatsApp, Messenger, or SMS.
- **Bilingual Experience:** Full Bangla & English support with bundled **Hind Siliguri** typography and tabular numerals (`tnum`) for neatly aligned financial amounts.
- **Built-in Recycle Bin:** Safely restore accidentally deleted customer accounts or transactions within 30 days.

---

## 🚀 Key Features

| Feature | Description |
| :--- | :--- |
| **Multi-Khata Management** | Organize separate ledgers for multiple stores, wholesale businesses, or personal accounts. |
| **Customer Credit Ledger** | Keep detailed records of balances, contact numbers, transaction history, and custom notes. |
| **Smart Voice Entry** | Speech-to-text input supporting Bangla/English phrases, word amounts (including lakh), comma-formatted numbers, searchable customer picker, and safe confirmation review. |
| **Built-in Calculator** | Quick inline arithmetic and itemized `Qty × Price − Discount` calculation with proper rounding and comma support. |
| **Digital Memo & Voucher** | One-tap digital PDF receipt generation with ellipsized layout, post-save snackbar shortcut, and instant sharing with error feedback. |
| **Dedicated PDF & CSV Reports** | Multi-page A4 PDF report template (`ReportPdfGenerator`) with KPI summary cards and 50-page truncation notice, plus formula-safe CSV export. |
| **Receipt Photo Attachments** | Zero-permission Android Photo Picker (`PickVisualMedia`), app-private storage, EXIF orientation correction, error-state preview, and automatic orphan cleanup. |
| **Due Payment Reminders** | Local scheduled notification alerts with future-time validation, reboot rescheduling, and cross-khata customer deep-linking. |
| **Interactive Charts** | Animated credit and payment bar charts with chronological day buckets, compact month labels, TalkBack semantics, and virtualized report lists. |
| **Recycle Bin (Trash)** | Soft-delete protection allowing 30-day recovery of deleted customers and transactions, plus permanent cleanup of associated attachments and reminders. |
| **Audit Logs & History** | Comprehensive chronological timeline of all ledger edits and entry changes. |
| **Automated & Manual Backup** | Background auto-backup scheduling, Android 11+ Scoped Storage writability fallback, cache-first SAF import validation, and SHA-256 checksums. |
| **Hardened PIN Lock Security** | Salted PBKDF2-HMAC-SHA256 PIN hashing with atomic failed-attempt tracking and persistent brute-force lockout. |
| **Privacy Mode & Screen Guard** | Mask financial balances in public and block screenshots/task-switcher previews via `FLAG_SECURE`. |
| **Bilingual M3 Design** | Clean Bangla & English Material Design 3 UI with an Emerald Teal brand palette, dedicated `onCredit`/`onPayment` dark-mode contrast tokens, bundled Hind Siliguri font, and light/dark modes. |

---

## 💻 How to Install & Run

### 📲 Option 1: Install from GitHub Releases

1. **Download the APK:**
   * On your Android phone, visit: **[GitHub Releases](https://github.com/tufaful/Tally-Khata-Pro/releases)**.
   * Tap on the latest release and download the `TallyKhataPro-vX.X.X-release.apk` (or debug build).
2. **Install on Phone:**
   * Open your phone's **Files** or **Downloads** app and tap the downloaded APK file.
   * If prompted by Android with *"Install unknown apps"*, tap **Settings** and grant permission for your browser or file manager.
   * Tap **Install**.
3. **Launch:**
   * Open **TallyKhata Pro** from your app drawer and enjoy!

---

### 🛠 Option 2: Build from Source (For Developers)

#### Prerequisites
- **Android Studio:** Ladybug (2024.2+) or newer
- **JDK:** OpenJDK 17 or 21
- **Android SDK:**
  - `minSdk`: 24 (Android 7.0 Nougat)
  - `targetSdk`: 36 (Android 16)
  - `compileSdk`: 36

#### Steps to Build

1. **Clone the repository:**
   ```bash
   # HTTPS (Recommended)
   git clone https://github.com/tufaful/Tally-Khata-Pro.git

   # SSH
   git clone git@github.com:tufaful/Tally-Khata-Pro.git

   # GitHub CLI
   gh repo clone tufaful/Tally-Khata-Pro

   cd Tally-Khata-Pro
   ```

2. **Open in Android Studio:**
   * Select **File > Open** and choose the `Tally-Khata-Pro` directory.
   * Wait for Gradle to finish syncing project dependencies.

3. **Build the Debug APK:**
   ```bash
   ./gradlew assembleDebug
   ```
   The compiled APK will be generated at:
   `app/build/outputs/apk/debug/app-debug.apk`

4. **Run Unit Tests:**
   ```bash
   ./gradlew :app:testDebugUnitTest --tests "com.example.SecurityUtilsUnitTest" --tests "com.example.VoiceTransactionParserUnitTest" --tests "com.example.ExampleUnitTest" --tests "com.example.EditTransactionTest"
   ```

> **Note:** An `.env.example` placeholder file is included in the repository root for the Secrets Gradle Plugin; no API keys are required because the app runs completely offline.

---

## 🛠 Tech Stack & Architecture

- **Language:** [Kotlin 2.2+](https://kotlinlang.org/) (Coroutines, StateFlow, Flow)
- **UI Framework:** [Jetpack Compose](https://developer.android.com/jetpack/compose) with Material Design 3 (M3) & custom semantic theme tokens (`TallyTheme.colors`)
- **Typography:** Bundled **Hind Siliguri** (`res/font/hind_siliguri.ttf`) with tabular numerals (`tnum`) for crisp Bangla & English readability
- **Architecture Pattern:** MVVM (Model-View-ViewModel) with Clean Unidirectional Data Flow
- **Local Persistence:** [Room Database 2.7](https://developer.android.com/training/data-storage/room) (SQLite ORM) with DAOs and atomic `withTransaction` operations
- **Preferences:** [Jetpack DataStore 1.1](https://developer.android.com/topic/libraries/architecture/datastore) for app preferences & security states
- **Asynchronous Processing:** Kotlin Coroutines (`viewModelScope`, `Dispatchers.IO`, `Dispatchers.Default`)
- **Build System:** Gradle (Kotlin DSL - `.gradle.kts`), AGP 9.1+, KSP, and R8 code/resource shrinking for release builds

---

## 📂 Project Structure

```text
app/src/main/
├── java/com/example/
│   ├── data/
│   │   ├── dao/                   # AuditLog, Backup, Customer, Khata, Reminder & Transaction DAOs
│   │   ├── database/              # Room database configuration (AppDatabase)
│   │   ├── entities/              # Room entities (Khata, Customer, Transaction, Reminder, AuditLog, Backup)
│   │   ├── preferences/           # Salted PIN hashing, DataStore preferences & lockout state
│   │   └── repository/            # Repository layer with atomic db.withTransaction operations
│   ├── domain/
│   │   ├── backup/                # LocalBackupManager with SHA-256 verification, Scoped Storage fallback & cache-first import
│   │   ├── calculator/            # CalculatorEngine with rounding, comma support & parenthesis checks
│   │   ├── csv/                   # CsvExportHelper with spreadsheet formula injection protection
│   │   ├── model/                 # Domain models, enums (AppLanguage, AppThemeMode) & summaries
│   │   ├── parser/                # VoiceTransactionParser for Bangla/English voice entries (digits, lakh, safe matching)
│   │   ├── pdf/                   # ReceiptPdfGenerator (slips) & ReportPdfGenerator (multi-page A4 reports)
│   │   ├── scheduler/             # Reminder & auto-backup alarm schedulers and boot receiver
│   │   ├── security/              # PBKDF2 hashing, phone/filename sanitizers & path verifiers
│   │   ├── storage/               # AttachmentStorageManager for app-private photos & orphan cleanup
│   │   └── utils/                 # BanglaUtils for numeral/currency formatting & localization
│   ├── ui/
│   │   ├── audit/                 # AuditLogScreen for ledger change history
│   │   ├── backup/                # BackupScreen & AutoRestoreBackupDialog
│   │   ├── common/                # Shared M3 headers, ledger rows, EXIF-aware AttachmentImage & empty states
│   │   ├── customer/              # Customer list, detail ledger view & AddCustomerDialog
│   │   ├── home/                  # Dashboard summary cards, quick actions & animated 7-day chart
│   │   ├── khata/                 # KhataManagementDialog for multi-ledger switching
│   │   ├── navigation/            # TallyNavHost & bottom navigation bar
│   │   ├── onboarding/            # OnboardingScreen with initial language & shop setup
│   │   ├── receipt/               # Digital receipt preview & share dialog
│   │   ├── reminders/             # Due payment reminders screen with future-time & notification checks
│   │   ├── reports/               # Financial reports, virtualized list, animated charts, CSV & PDF export
│   │   ├── security/              # PinLockScreen with live lockout countdown timer
│   │   ├── settings/              # Business profile, theme, language, PIN lock (enable/change/disable) & About dialog
│   │   ├── theme/                 # M3 ColorScheme, TallyTheme semantic colors (`onCredit`/`onPayment`), Typography & Shapes
│   │   ├── transaction/           # Add, Edit & Options dialogs with attachment lifecycle cleanup
│   │   ├── trash/                 # Recycle bin with 30-day restore/cleanup
│   │   ├── voice/                 # VoiceEntryDialog with searchable customer picker
│   │   ├── MainViewModel.kt       # Central state holder with background calculation
│   │   └── MainViewModelFactory.kt
│   └── MainActivity.kt            # WindowManager FLAG_SECURE & lifecycle-aware locking
└── res/
    ├── drawable/
    │   └── ic_stat_reminder.xml   # Notification status icon for scheduled reminders
    └── font/
        └── hind_siliguri.ttf      # Bundled Bangla & English UI font
```

---

## 🔒 Privacy & Security

TallyKhata Pro is engineered with strict privacy safeguards:

- **100% On-Device Storage:** All financial records reside strictly in a local SQLite Room database.
- **Salted PBKDF2-HMAC-SHA256 PIN Hashing:** Passcodes are derived with unique 16-byte random salts and 100,000 iterations. Plaintext PINs are never persisted or exposed.
- **Persistent Brute-Force Lockout:** Repeated wrong PIN attempts trigger atomic attempt updates and an automatic exponential backoff lockout preserved across app restarts.
- **Task Switcher & Screenshot Guard:** Dynamic `FLAG_SECURE` blocks screen capture and obscures financial figures in Android's Recents screen when PIN Lock or Privacy Mode is active.
- **Integrity-Verified Backups:** Backup files enforce directory boundary confinement, cache-first import validation, strict size caps, and SHA-256 payload checksum validation.
- **Scoped Attachment Storage:** Receipt photos use the zero-permission Android Photo Picker, are copied into app-private `filesDir/attachments/` with strict path confinement on restore, and orphaned files are cleaned up on discard/replace/permanent deletion.
- **Spreadsheet Formula Injection Defense:** CSV exports sanitize leading formula triggers (`=`, `+`, `-`, `@`) and apply RFC-4180 quote escaping.
- **Strict FileProvider Scoping:** Shareable content is confined strictly to temporary cache directories with automatic 24-hour cleanup and explicit share-failure feedback.
- **Disabled Cloud Backup Extraction:** Unencrypted Android OS system backups and device transfers are explicitly disabled for ledger and preference files.

---

## 🤝 Contributing

Contributions, feature suggestions, and bug reports are welcome! Please read [CONTRIBUTING.md](https://github.com/tufaful/Tally-Khata-Pro/blob/main/CONTRIBUTING.md) before submitting changes.
1. Fork the [Repository](https://github.com/tufaful/Tally-Khata-Pro/fork).
2. Create your Feature Branch (`git checkout -b feature/AmazingFeature`).
3. Commit your Changes (`git commit -m 'Add some AmazingFeature'`).
4. Push to the Branch (`git push origin feature/AmazingFeature`).
5. Open a [Pull Request](https://github.com/tufaful/Tally-Khata-Pro/pulls).

For issues, questions, or ideas, feel free to open a ticket on [GitHub Issues](https://github.com/tufaful/Tally-Khata-Pro/issues). To report a security issue privately, see [SECURITY.md](https://github.com/tufaful/Tally-Khata-Pro/blob/main/SECURITY.md).

---

## 📄 License

Copyright 2026 **Tufaful Ambia**

Licensed under the **Apache License, Version 2.0** (the "License"); you may not use this project except in compliance with the License. See the [LICENSE](https://github.com/tufaful/Tally-Khata-Pro/blob/main/LICENSE) and [NOTICE](https://github.com/tufaful/Tally-Khata-Pro/blob/main/NOTICE) files for full details.

---

<p align="center">
  <b>TallyKhata Pro</b> • Developed by <b>Tufaful Ambia</b> • Built with Kotlin & Jetpack Compose
</p>
