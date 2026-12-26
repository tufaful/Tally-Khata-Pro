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
- Keep UI labels cleanly separated by selected language (Bangla or English) using the bundled Hind Siliguri typography, and ensure interactive controls preserve at least a `48.dp` touch target.
- Keep `MainActivity` extending `FragmentActivity` with an explicit `androidx.fragment:fragment` (`>= 1.3.0`) dependency so `BiometricPrompt` and `ActivityResultRegistry` 32-bit request codes coexist safely without crashes; use the one-shot auto-lock suppression hooks when launching external pickers or system intents.
- Avoid unsafe non-null assertions (`!!`) and surface actionable feedback (such as a `Toast` or snackbar) instead of silently swallowing user-facing errors.
- Keep all business data strictly offline and privacy-first; never add trackers or hardcode secrets.
- Update or add unit/Robolectric tests when changing business logic, Room queries, backup serialization, or security helpers.
- Verify the project builds and all unit tests pass before opening a pull request:
  ```bash
  ./gradlew assembleDebug
  ./gradlew :app:testDebugUnitTest
  ```

## Submitting a Pull Request

1. Keep commits focused with clear, descriptive messages.
2. Fill out the pull request template describing your changes and how they were tested.
3. By submitting a contribution, you agree that your contribution will be licensed under the **Apache License 2.0**.
