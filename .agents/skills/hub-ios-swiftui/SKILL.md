---
name: hub-ios-swiftui
description: Use when implementing or reviewing a native iOS user interface for Hub de Serviços in an existing Xcode project, especially SwiftUI screens, state, navigation, forms, and accessibility.
---

# Hub iOS with SwiftUI

## Project availability

- First check whether an iOS app/Xcode project exists. This repository currently has Android and Vue applications; do not create an iOS app or invent its bundle identifier, deployment target, signing setup, or architecture unless the user asks.
- If no iOS project exists, use this skill only for a separately requested iOS design/architecture proposal and state that implementation cannot be verified against a real target.

## Before changing code

- Read `.agents/AGENTS.md`, the iOS README, project settings, deployment target, and established navigation/state/API patterns.
- Check the Swift and Xcode versions used by CI and the project. Prefer APIs supported by the deployment target; do not assume the newest OS.

## Implementation rules

- Use SwiftUI when it matches the existing app. Keep view composition focused and separate persistent/domain data from transient UI state.
- Use the project's existing state architecture. Model one source of truth, explicit loading/error/empty/success states, and predictable navigation; do not introduce a global singleton or a new architecture framework for one screen.
- Use Swift concurrency with clear actor boundaries. Keep UI mutations on the main actor and move network or expensive work out of synchronous view updates.
- Use native controls and platform conventions. Support Dynamic Type, VoiceOver, keyboard/focus where applicable, localization, reduced motion, and light/dark appearance.
- Reuse the established API client and Codable contracts. Do not store secrets in the app, call payment-provider APIs directly, or log tokens, card data, or personal documents.
- Do not add packages or raise the deployment target without an explicit need and compatibility review.

## Verification

- Use the repository's Xcode scheme and configured destination. Run `xcodebuild` build/tests only when the project and signing/test setup support them.
- Distinguish compilation from simulator/device UI validation. Record unavailable Apple tooling or simulator destinations instead of claiming those checks passed.
