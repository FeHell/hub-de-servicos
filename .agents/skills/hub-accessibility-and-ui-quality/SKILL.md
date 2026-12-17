---
name: hub-accessibility-and-ui-quality
description: Use for UI work across the Vue admin panel and mobile apps, especially screen organization, forms, navigation, responsive behavior, accessibility, and visual acceptance.
---

# Hub accessibility and UI quality

## Screen design

- Organize tasks into clear sections or steps when a screen has multiple decisions. Use progressive disclosure so users see only the information needed for the current choice while keeping the next action understandable.
- Keep labels, action names, summaries, validation and payment status consistent across platforms. Do not force identical layouts when platform conventions differ.
- Provide an explicit path forward/back, preserve draft choices when moving between steps or screens, and prevent accidental data loss.
- Include loading, no-data, recoverable error, validation, pending, success, and disabled states where relevant. Error copy should identify the next useful action.
- Reuse project design tokens and controls. Do not add new visual dependencies for a one-screen refinement.

## Accessibility

- Web: semantic structure, associated labels/errors, keyboard operation, visible focus, sufficient contrast, reduced-motion support, and responsive zoom/layout.
- Android: meaningful labels/content descriptions, TalkBack focus order, announced validation/status changes, adequate touch targets, and support for font scaling/insets.
- iOS: VoiceOver labels/traits, Dynamic Type, native focus and controls, adequate hit areas, and reduced motion.
- Do not convey meaning only through color, icon, position, or animation. Keep animated success effects optional or reduced when the OS preference requests it.

## Acceptance

- Inspect the actual rendered UI at narrow and wide sizes or on the relevant emulator/device when visual quality is part of the request.
- Exercise keyboard/focus, scroll, back navigation, validation, loading and error states—not just the happy-path screenshot.
- Report UI scenarios that could not be executed. A build, static test, or mock does not prove visual accessibility.
