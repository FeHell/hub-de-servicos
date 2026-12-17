---
name: hub-vue-frontend
description: Use when implementing, reviewing, or debugging UI, routing, state, or forms in hub-de-servicos-front. Applies this repository's Vue 3, TypeScript, Vite, Vue Router, Pinia, and Vitest conventions.
---

# Hub Vue frontend

## Before changing code

- Read `.agents/AGENTS.md` and `hub-de-servicos-front/README.md`.
- Inspect the target module, existing shared components, API services, styles, and nearby tests before choosing a pattern.
- Treat the installed versions in `hub-de-servicos-front/package.json` and the existing code as the compatibility boundary. Do not upgrade frameworks or add dependencies for a local UI task without a concrete requirement.

## Implementation rules

- Use Vue 3 Single File Components and the Composition API in the style already used by the target module. Prefer typed `<script setup lang="ts">` for new components; do not mass-convert established components.
- Keep screens in their feature module. Keep HTTP calls in `src/services` or the module's API service, state transitions in stores/composables, and presentation in components.
- Reuse `src/components`, `src/styles/tokens`, and `src/styles/themes`. Do not duplicate button, input, dialog, or spacing conventions with one-off markup.
- Preserve router guards, application permissions, session handling, query parameters, and existing API contracts. Never put access tokens or secrets in browser storage or `VITE_` variables.
- Model loading, empty, success, validation, and error states explicitly. Preserve entered form data after recoverable failures and prevent stale asynchronous responses from replacing newer results.
- Support keyboard use, visible focus, semantic labels, responsive layouts, and reduced motion. Associate field errors with their inputs.
- Keep formatting and localized labels consistent with the project's Portuguese interface and enum translation catalog.

## Verification

- Use the scripts present in `package.json`: `npm run typecheck`, `npm run lint`, `npm run format:check`, `npm test`, and `npm run build`, as applicable and authorized for the task.
- Do not claim visual behavior was verified from a build. Use the browser/UI for visual acceptance when the task requires it.
- Follow `.agents/AGENTS.md` and the task's explicit authorization for tests or external changes.
