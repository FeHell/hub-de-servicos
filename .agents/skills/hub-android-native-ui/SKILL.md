---
name: hub-android-native-ui
description: Use when implementing or reviewing screens, forms, navigation, accessibility, or interaction in hub-de-servicos-android. This app is Kotlin Android using native Views and a custom state/model flow, not Jetpack Compose.
---

# Hub Android native UI

## Before changing code

- Read `.agents/AGENTS.md` and `hub-de-servicos-android/README.md`.
- Inspect `MainActivity`, the relevant `*View.kt`, `AutenticacaoModel`, API contracts, string resources, and tests before editing.
- Confirm the actual Android Gradle Plugin, Kotlin, SDK, and minimum API from Gradle files. Do not assume a newer Android API is available.

## Implementation rules

- Preserve the app's Kotlin and Android Views architecture. Screens are built with native `View` subclasses and programmatic layouts; do not introduce Compose, Fragments, Navigation, DI frameworks, or new dependencies as part of a feature unless separately required and approved.
- Keep screen rendering and callbacks consistent with the existing `Estado`/`AutenticacaoModel` flow. Keep networking in API clients and business rules in the model/backend rather than inside view click listeners.
- Preserve draft state across navigation to profile/card screens, loading states, authentication, retries, and payment status transitions.
- Use Android resources for user-visible strings. Respect density, window insets, IME/keyboard behavior, orientation and narrow screens.
- Make controls accessible with labels/content descriptions, useful focus order, adequate touch targets, and TalkBack-compatible state announcements. Avoid relying on color alone.
- Input masks must preserve cursor and editing behavior; do not implement recursive `TextWatcher` replacements without a re-entry guard.
- Never log credentials, card data, CPF/CNPJ, access tokens, or full personal addresses. Use backend error messages only after safe parsing.
- Backend integrations use the API client. The backend's global `DEV_MODE` selects provider credentials; do not add per-feature environment switches or call payment providers directly from Android.

## Verification

- Build with the Gradle wrapper and compile relevant JVM/instrumentation test sources. Execute only tests authorized by `.agents/AGENTS.md` and the user; never point integration tests at an unconfirmed PostgreSQL database.
- For visual acceptance, inspect the running emulator/device at the relevant screen and exercise keyboard, navigation, and state transitions. A successful APK build alone is not visual verification.
- Record emulator/runner failures honestly in the activity's `validation.md`.
