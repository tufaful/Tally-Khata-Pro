# Contributing to TallyKhata Pro

Thank you for your interest in contributing to **TallyKhata Pro**!

## Getting Started

1. Fork the repository on GitHub and clone your fork locally.
2. Open the project in Android Studio (Ladybug 2024.2+ with JDK 21).
3. Create a feature or fix branch from `main`:
   ```bash
   git checkout -b fix/short-description
   ```

## Development Guidelines

- Follow standard Kotlin and Jetpack Compose Material 3 conventions using `MaterialTheme.colorScheme` and `TallyTheme.colors` (including `onCredit`/`onPayment` for accessible dark-mode contrast) instead of hardcoded colors.
- Keep UI labels cleanly separated by selected language (Bangla or English) using the bundled Hind Siliguri typography.
- Avoid unsafe non-null assertions (`!!`) and surface actionable feedback (such as a `Toast`) instead of silently swallowing user-facing errors.
- Keep all business data strictly offline and privacy-first; never add trackers or hardcode secrets.
- Update or add unit tests when changing business logic or security helpers.
- Verify the project builds and unit tests pass before opening a pull request:
  ```bash
  ./gradlew assembleDebug
  ./gradlew :app:testDebugUnitTest --tests "com.example.SecurityUtilsUnitTest" --tests "com.example.VoiceTransactionParserUnitTest" --tests "com.example.ExampleUnitTest" --tests "com.example.EditTransactionTest"
  ```

## Submitting a Pull Request

1. Keep commits focused with clear, descriptive messages.
2. Fill out the pull request template describing your changes and how they were tested.
3. By submitting a contribution, you agree that your contribution will be licensed under the **Apache License 2.0**.
