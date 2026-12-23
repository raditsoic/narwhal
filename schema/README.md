# Narwhal Shared Contract (`schema/`)

Versioned (`schema_version: "1.0"`) JSON Schema definitions and canonical fixtures shared between the Rust Hub (`backend/`) and the Android Microkernel Shell (`android/`).

## Files
- `theme-config.schema.json` — Theme tokens, layout mode, and semantic palette (`Polar Night`, `Deep Sea`, `Iceberg`).
- `plugin-manifest.schema.json` — Plugin identity, capability permissions, capture rules, triggers, widgets, and actions.
- `sdui.schema.json` — Server-Driven UI widget envelope (`SduiPayload`), node tree (`SduiNode`), and action contract (`SduiAction`).
- `tab-config.schema.json` — Bottom navigation tab definitions (4A customizable tab bar).
- `sync-batch.schema.json` — Outbox sync request/response contract (`/v1/sync`).
- `fixtures/` — Canonical JSON fixtures validated by `cargo test` in `backend/`.
