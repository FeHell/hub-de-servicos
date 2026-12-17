---
name: hub-api-client-integration
description: Use when a Vue, Android, or iOS change calls or consumes Hub de Serviços backend APIs, including authentication, payments, schedules, profile data, errors, and retries.
---

# Hub API client integration

## Before changing a client

- Read `.agents/AGENTS.md`, the relevant backend README/spec, controller/DTO/service, and the client API contract.
- Trace request and response data end to end. Confirm null/omitted/empty semantics, date/time zone, decimal or centavo units, pagination, auth, and status transitions.

## Implementation rules

- Treat the backend contract as authoritative for pricing, eligibility, authorization, payment status, validation and persistence. Client validation improves feedback but never replaces backend validation.
- Reuse the existing HTTP/API client, session and error translation. Do not create a parallel networking stack or bypass the backend to call Stone/Pagar.me, Firebase Admin, or other server integrations.
- Preserve idempotency keys across retries of the same operation. Generate a new key only when the semantic request changes or the prior operation is terminal, according to the existing flow.
- Represent loading, pending, success and failure explicitly. Do not show success until the backend confirms it; handle unknown/timeout outcomes by consulting the existing operation before retrying.
- Keep API payloads limited to required fields. Never log or persist raw card number, CVV, secret keys, access tokens, CPF/CNPJ, or full address data in diagnostics.
- Respect the single global `DEV_MODE` rule: environment selection and credentials belong to the backend configuration. Do not add a client-side per-feature switch.
- Avoid silent fallback values for remote configuration or business data. Make unavailable/invalid data visible and block unsafe actions.

## Verification

- Prefer contract/unit tests with controlled HTTP responses. Integration tests that write PostgreSQL require an explicitly confirmed isolated destination.
- Check request serialization and response parsing, including omitted/null fields, time zone, duplicate requests, provider-pending responses, and safe error messages.
- Follow the migration and `ddl-auto: validate` gate in `.agents/AGENTS.md` whenever backend persistence changes.
