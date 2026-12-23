# narwhal — Architecture, Schema, Default UI & MVP Spec

> [!NOTE]
> **Scope:** Full system architecture, data/UI/plugin schemas, core app flows, Default UI & Theme System, and phased MVP plan.

---

## 1. System Architecture

The system is split into two thin, opinionated halves connected by a single strict contract:

- **Android Microkernel Shell (`Kotlin + Jetpack Compose`):** Owns OS-level primitives (Universal Capture Bar, Share Sheet, Voice, Geofencing, WorkManager/Alarms, Notifications), local offline storage (`Room / SQLite`), the Theme Engine, and a **Native SDUI Renderer**.
- **Self-Hosted Microkernel Hub (`Rust + Axum + SQLx + Postgres`):** Owns the Unified Namespaced Store, Plugin Registry & Manifest Validator, SDUI rendering/template resolution, and a bidirectional **MCP Bridge** (acting as both an **MCP Server** for AI agents and an **MCP Client** for external services).

![Human + AI Microkernel Canvas Architecture](canvas-architecture.png)

### Key Architectural Principles
1. **No AI Inside the App:** `narwhal` stays a quiet, fast human personal dashboard. Coding agents live externally (for example, in Orca or Claude) and author or push plugins, SDUI layouts, and logic to the Rust Hub over MCP.
2. **Local-First Rendering & Outbox:** Plugin manifests and the latest SDUI payloads are cached in Android Room SQLite. Captures and checkbox toggles write locally first and sync to the Rust Hub when online.
3. **Zero-Rebuild Extensibility:** External agents register or update plugins on the Rust Hub as validated manifests, SDUI templates, and rules. The Android app renders them natively inside customizable category tabs without rebuilding the APK.
4. **Actor-Tagged Storage + Undo:** Every write to unified storage records `actor` (`human` | `agent:<name>` | `trigger:<id>`) in `record_audit` so external agent changes remain inspectable and reversible.

---

## 2. Core Microkernel Primitives

| Primitive | Owner | Responsibility |
|---|---|---|
| **Universal Inbox / Capture Bar** | Android Shell | Accepts text, shared URLs (Android Share Sheet), and voice. Runs local/cached capture rules to route items to the right plugin with a 1-tap override chip. |
| **Customizable Shell & Theme Engine** | Android Shell | Renders the home dashboard grid, layout density, and bottom dock slots using a synced `ThemeConfig` JSON. |
| **Native SDUI Renderer** | Android Shell | Translates validated SDUI JSON trees into native Jetpack Compose components (~10 base blocks + composed templates + sandboxed `html_embed` escape hatch). |
| **OS Trigger Bus** | Android Shell | Centralizes Android permissions once (`WorkManager` for cron, `AlarmManager` for exact timers, `GeofencingClient` for geofences, Notifications) and dispatches typed events to subscribed plugins. |
| **Unified Storage & Sync** | Android SQLite ↔ Rust Postgres | Single namespaced document/KV table `(plugin_id, collection, item_id, payload_json, actor, version, updated_at, deleted_at)`. One sync engine serves all plugins. |
| **Plugin Registry & MCP Bridge** | Rust Hub | Validates plugin manifests and permissions, exposes plugin actions/storage as MCP tools/resources, and connects to external MCP servers as data sources. |

---

## 3. Schema Specifications (v1)

All contracts are versioned (`schema_version: "1.0"`) and validated by Rust `serde` structs on the Hub before reaching the Android client.

### 3.1 Theme Configuration (`ThemeConfig`)
Plugins never hardcode colors or pixel sizes—they reference semantic tokens so switching themes reskins every built-in and remote plugin automatically.

```json
{
  "schema_version": "1.0",
  "id": "warm-paper",
  "name": "Warm Paper",
  "layout": {
    "mode": "grid",
    "columns": 2,
    "density": "comfortable",
    "dock_slots": ["inbox", "dashboard", "ai_proposals", "settings"]
  },
  "tokens": {
    "surface": "#FAF8F5",
    "surface_elevated": "#FFFFFF",
    "border": "#E5E0D8",
    "ink_primary": "#1C1917",
    "ink_muted": "#78716C",
    "accent": "#2563EB",
    "danger": "#DC2626",
    "radius_card_dp": 12,
    "radius_control_dp": 8,
    "font_display": "Geist",
    "font_mono": "JetBrainsMono"
  }
}
```

### 3.2 Plugin Manifest (`PluginManifest`)
Every plugin—whether built-in (Kotlin), server-hosted (Rust), or AI-authored—implements the same manifest contract with explicit capability permissions.

```json
{
  "schema_version": "1.0",
  "id": "read_later",
  "name": "Read Later",
  "version": "0.1.0",
  "runtime": "sdui_remote",
  "author": { "type": "human", "id": "owner" },
  "permissions": {
    "storage_namespaces": ["read_later"],
    "triggers": ["cron"],
    "network_domains": ["*"],
    "mcp_expose": true,
    "external_mcps": []
  },
  "capture_rules": [
    {
      "id": "article_url",
      "match": { "kind": "url", "regex": "^https?://.+" },
      "priority": 50,
      "mode": "claim",
      "action": "save_url"
    }
  ],
  "triggers": [
    { "id": "daily_digest", "kind": "cron", "expr": "0 20 * * *", "action": "build_digest" }
  ],
  "widgets": [
    { "id": "unread_card", "title": "Read Later", "default_span": 2, "refresh_sec": 300 }
  ],
  "actions": [
    { "id": "save_url", "mutates": true, "requires_approval": false },
    { "id": "mark_done", "mutates": true, "requires_approval": false }
  ]
}
```

### 3.3 SDUI Node & Action Schema (`SduiNode`, `SduiAction`)
The Android shell implements **10 base native Compose blocks** plus an optional sandboxed `html_embed` escape hatch:
`card` · `column` · `row` · `text` · `metric` · `badge` · `list` · `checklist_item` · `button` · `input` · (`html_embed`)

```json
{
  "schema_version": "1.0",
  "plugin_id": "read_later",
  "widget_id": "unread_card",
  "generated_at": "2026-12-23T13:15:00Z",
  "root": {
    "type": "card",
    "variant": "outlined",
    "title": "Read Later",
    "badge": { "label": "3 unread", "tone": "accent" },
    "children": [
      {
        "type": "list",
        "density": "compact",
        "items": [
          {
            "type": "row",
            "children": [
              { "type": "text", "value": "How SQLite Works", "style": "body" },
              {
                "type": "button",
                "label": "Done",
                "style": "ghost",
                "action": {
                  "kind": "plugin_op",
                  "plugin_id": "read_later",
                  "op": "mark_done",
                  "params": { "item_id": "art_42" },
                  "optimistic_hide": true
                }
              }
            ]
          }
        ]
      }
    ]
  }
}
```

**Supported `SduiAction` kinds:**
- `plugin_op`: Enqueues an operation to the local outbox → executed on Rust Hub (returns updated SDUI payload).
- `open_url`: Opens external link / Chrome Custom Tab.
- `open_detail`: Opens a full-screen SDUI view for that plugin.
- `prefill_capture`: Opens the Capture Bar pre-populated with a plugin target.

### 3.4 Unified Storage & Audit Schema (Postgres + SQLite Mirror)
One table handles storage for every plugin, giving automatic sync, conflict detection, and actor-level undo.

```sql
CREATE TABLE records (
    plugin_id   TEXT        NOT NULL,
    collection  TEXT        NOT NULL,
    item_id     TEXT        NOT NULL,
    payload     JSONB       NOT NULL,
    actor       TEXT        NOT NULL, -- 'human' | 'ai:<agent>' | 'trigger:<id>'
    version     BIGINT      NOT NULL DEFAULT 1,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at  TIMESTAMPTZ NULL,
    PRIMARY KEY (plugin_id, collection, item_id)
);

CREATE TABLE record_audit (
    audit_id    BIGSERIAL   PRIMARY KEY,
    plugin_id   TEXT        NOT NULL,
    collection  TEXT        NOT NULL,
    item_id     TEXT        NOT NULL,
    actor       TEXT        NOT NULL,
    prev_payload JSONB      NULL,
    next_payload JSONB      NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

On Android (`Room`), the mirror adds `sync_state ('synced' | 'pending' | 'conflict')` and an `outbox_ops` table for offline mutations.

### 3.5 MCP Surface (Rust Hub)
- **MCP Server (exposed to AI agents over Streamable HTTP / stdio):**
  - **Resources:** `canvas://layout`, `canvas://inbox`, `plugin://{plugin_id}/manifest`, `plugin://{plugin_id}/{collection}`
  - **Tools:**
    - `inbox.capture(content, kind, plugin_hint?)`
    - `storage.query(plugin_id, collection, filter)` / `storage.upsert(plugin_id, collection, item_id, payload)`
    - `plugin.invoke(plugin_id, op, params)`
    - `canvas.propose_widget(plugin_id, widget_sdui_json, reason)` *(lands in Human Approval slot)*
    - `canvas.register_plugin(manifest_json)` *(validated & staged for human enablement)*
- **MCP Client (Rust Hub → External MCPs):**
  - Subscribes to external MCP servers (e.g., GitHub, Calendar, Linear, Home Assistant) on a schedule or webhook, normalizes responses into `records`, and refreshes the corresponding SDUI cards.

---

## 4. Core App Flows

### Flow A: Universal Capture & Routing (Offline-First)
```mermaid
sequenceDiagram
    participant U as Human
    participant CB as Capture Bar (Android)
    participant DB as Room SQLite + Outbox
    participant Hub as Rust Hub (Axum)
    participant P as Plugin Handler

    U->>CB: Share URL / type note / voice
    CB->>CB: Match cached capture_rules by priority
    CB-->>U: Show top match + 1-tap override chip
    U->>CB: Confirm (or auto-save)
    CB->>DB: Save item + enqueue outbox_op
    CB-->>U: Instant optimistic UI update
    DB->>Hub: Sync outbox_op (when online)
    Hub->>P: Run plugin action + store in Postgres
    Hub-->>DB: Return fresh SDUI widget JSON + new version
```

### Flow B: Human ↔ AI Collaboration via MCP
```mermaid
sequenceDiagram
    participant AI as AI Agent (MCP Client)
    participant MCP as Rust Hub (MCP Server)
    participant PG as Postgres (records + audit)
    participant App as Android Shell

    AI->>MCP: Read canvas://inbox & plugin records
    AI->>MCP: canvas.propose_widget(manifest + SDUI JSON)
    MCP->>MCP: Validate serde schema & permissions
    MCP->>PG: Store proposal (actor="ai:agent")
    MCP-->>App: Push / sync proposal card
    App-->>App: Render in "AI Proposals" slot
    Note over App: Human taps "Pin to Dashboard" or "Dismiss"
    App->>MCP: Approve proposal -> activate plugin/widget
```

### Flow C: OS Trigger → Event Bus → Dashboard Update
```mermaid
sequenceDiagram
    participant OS as Android OS (Geofence / WorkManager)
    participant Bus as Trigger Bus (Android)
    participant Hub as Rust Hub
    participant App as SDUI Dashboard

    OS->>Bus: Fire trigger (e.g. arrived_home / cron_20:00)
    Bus->>Bus: Filter subscribed plugins from cached manifests
    Bus->>Hub: Dispatch typed event (or queue if offline)
    Hub->>Hub: Execute plugin op & regenerate widget SDUI
    Hub-->>App: Return updated card + optional notification
```

---

## 5. MVP Scope & Phased Roadmap

> [!IMPORTANT]
> Default UI design and visual polish are intentionally deferred until after the microkernel contract and vertical slice are proven.

### Phase 1 — Microkernel Vertical Slice (Core Plumbing)
- **Monorepo setup:** `backend/` (Rust: `axum`, `sqlx`, `serde`, `rmcp`), `android/` (Kotlin + Jetpack Compose + Room), `schema/` (shared JSON schemas & fixtures).
- **Unified Storage + Sync:** Postgres `records` + `record_audit`, Android Room mirror + `outbox_ops`, and `/v1/sync` delta endpoint.
- **Minimal Android Shell:** Barebones Capture Bar (text + Android Share Sheet) + Dashboard Grid reading cached SDUI JSON.

### Phase 2 — SDUI Renderer, Theme Engine & 2 Reference Plugins
- **SDUI Renderer:** Implement the 10 base native Compose blocks + action dispatcher (`plugin_op`, `open_url`, `open_detail`) + `ThemeConfig` token loader.
- **Reference Plugin 1 (Inbox / Personal Ops):** Plain-text fallback capture + checklist widget.
- **Reference Plugin 2 (Read Later):** URL capture rule + unread list widget + `mark_done` action.
- **Optional Escape Hatch:** Sandboxed `html_embed` block for custom one-off visuals.

### Phase 3 — MCP Bridge, AI Proposals & OS Triggers
- **Rust MCP Server:** Expose `inbox`, `storage`, `plugin.invoke`, `canvas.propose_widget`, and `canvas.register_plugin` over Streamable HTTP.
- **AI Approval Lane:** Dedicated slot in the Android shell to preview, pin, or reject AI-proposed widgets/plugins + 1-tap undo from `record_audit`.
- **OS Trigger Bus:** Wire `WorkManager` (cron) and `GeofencingClient` into the unified `dispatch(event)` pipeline.
- **External MCP Client:** Connect 1 external MCP server (e.g., Calendar or GitHub) to feed a live widget on the canvas.

---

## 6. Default UI, Mascot & Theme System (`narwhal`)

Full visual tokens and WCAG AA contrast ratios live in `DESIGN.md`.

### 6.1 Layout & Navigation
- **Visual Style:** Airy `awan.spacetrek.xyz` flow with borderless dotted-rule section headers, lowercase dotted-underlined `narwhal` header, line-art narwhal mascot mark, and zero nested card clutter.
- **Navigation (4A):** Customizable bottom tab bar with custom 16px line icons (`today`, `read`, `spend`, plus user-defined category tabs).
- **Home Tab (`Today`) MVP Plugins:**
  1. **#9 Commute Checker:** Top weather + route ETA block with arctic ASCII weather art (`Leave Now / Bring Rain Gear`).
  2. **#2 Personal Ops (Actionable Brief):** Calendar blocks, due alerts, and 1 to 3 top priorities.
  3. **#1 Minimal Habit Bar:** Compact horizontal row of checkboxes for daily 2-minute floor habits.

### 6.2 Three Built-in Signature Themes + Semantic Tokens
| Theme | Ground / Surface | Primary Ink / Muted | Primary Accent | Secondary Accent |
|---|---|---|---|---|
| **Polar Night** *(Default AMOLED)* | `#000000` / `#0D1117` | `#F0F6FC` / `#8B949E` | `#5EEAD4` (Aurora Teal) | `#E2C799` (Muted Tusk) |
| **Deep Sea** *(Dark Preset)* | `#0B1220` / `#131E32` | `#E6EDF5` / `#8B9EB7` | `#38BDF8` (Glacier Cyan) | `#F5C77E` (Ivory Tusk) |
| **Iceberg** *(Light Preset)* | `#F3F6FA` / `#FFFFFF` | `#0F1B2D` / `#5C6F89` | `#0284C7` / `#0369A1` (Fjord Blue) | `#D97706` / `#92400E` (Warm Amber) |

**Semantic Badges (Consistent Across All Themes):**
- Success / Habit Done: `#34D399` (Mint)
- Warning / Expiring Soon: `#FBBF24` (Amber)
- Alert / Overdue or High Spend: `#F87171` (Soft Coral)
