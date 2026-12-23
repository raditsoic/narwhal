# DESIGN.md: narwhal

## 1. Product Identity & Visual Direction
- **Product:** `narwhal`, a microkernel / plugin-based personal Android dashboard backed by a self-hosted Rust hub. There is no AI chat or AI UI inside the app; external coding agents author and push plugins, SDUI layouts, and logic to the Rust hub over MCP.
- **Layout Direction:** Inspired by `awan.spacetrek.xyz` with a crisp terminal and technical register: airy vertical stream, borderless sections separated by dotted rules, lowercase dotted-underlined `narwhal` header, monospace technical metadata, and ASCII weather art inside `#9 Commute Checker`.
- **Navigation (4A):** Customizable bottom tab bar with crisp 16px custom line icons (`today`, `read`, `spend`, plus user-defined category tabs).
- **Home Tab (`Today`) MVP Composition:**
  1. **#9 Commute Checker:** Top weather + route ETA block with arctic ASCII weather art and actionable prompt (`Leave Now / Bring Rain Gear`).
  2. **#2 Personal Ops (Actionable Brief):** Only what needs attention now: upcoming calendar blocks, due alerts, and 1 to 3 top priorities.
  3. **#1 Minimal Habit Bar:** Compact horizontal row of checkboxes for daily 2-minute floor habits.
- **Dial:** `ENERGY 2 / RHYTHM 2 / MOTION 1`
  - **ENERGY 2 (Balanced):** Quiet surfaces, borderless structure, one primary accent plus warm tusk secondary highlights.
  - **RHYTHM 2 (Consistent with breaks):** Full-width vertical stream for Commute and Actionable Brief, shifting to a compact horizontal strip for Floor Habits.
  - **MOTION 1 (Calm):** Hover, active, and focus feedback only; zero ambient loops; zero transitions under `prefers-reduced-motion: reduce`.

## 2. Three Signature Themes (WCAG AA Verified)

### 1. Polar Night (AMOLED Minimal, Default)
| Token | Hex | Role | Verified Contrast |
|---|---|---|---|
| `--n-bg` | `#000000` | True Black OLED ground | Base |
| `--n-surface` | `#0D1117` | Charcoal surfaces & dock | Base elevated |
| `--n-divider` | `#21262D` | Hairline dividers | Structural |
| `--n-ctrl` | `#5E6773` | Interactive control borders | 3.66:1 / 3.30:1 (PASS >= 3.0) |
| `--n-ink` | `#F0F6FC` | Crisp White primary text | 19.29:1 / 17.39:1 (PASS) |
| `--n-muted` | `#8B949E` | Neutral muted text | 6.83:1 / 6.15:1 (PASS) |
| `--n-accent` | `#5EEAD4` | Aurora Teal primary accent | 14.20:1 / 12.79:1 (PASS) |
| `--n-tusk` | `#E2C799` | Muted Tusk secondary accent | 12.86:1 / 11.59:1 (PASS) |

### 2. Deep Sea (Signature Dark Preset)
| Token | Hex | Role | Verified Contrast |
|---|---|---|---|
| `--n-bg` | `#0B1220` | Abyssal Navy ground | Base |
| `--n-surface` | `#131E32` | Deep Slate Blue surfaces & dock | Base elevated |
| `--n-divider` | `#1F304D` | Subtle Steel hairline dividers | Structural |
| `--n-ctrl` | `#5B7294` | Interactive button & input borders | 3.40:1 on `#131E32` (PASS >= 3.0) |
| `--n-ink` | `#E6EDF5` | Ice White primary text | 15.87:1 / 14.13:1 (PASS) |
| `--n-muted` | `#8B9EB7` | Mist Blue muted text | 6.84:1 / 6.09:1 (PASS) |
| `--n-accent` | `#38BDF8` | Glacier Cyan primary accent | 8.74:1 / 7.78:1 (PASS) |
| `--n-tusk` | `#F5C77E` | Ivory Tusk secondary accent | 11.91:1 / 10.60:1 (PASS) |

### 3. Iceberg (Signature Light Preset)
| Token | Hex | Role | Verified Contrast |
|---|---|---|---|
| `--n-bg` | `#F3F6FA` | Frost notebook ground | Base |
| `--n-surface` | `#FFFFFF` | Pure Snow surfaces & dock | Base elevated |
| `--n-divider` | `#DCE4EE` | Pale Ice dividers | Structural |
| `--n-ink` | `#0F1B2D` | Ink Navy primary text | 15.95:1 / 17.28:1 (PASS) |
| `--n-muted` | `#5C6F89` | Cold Slate muted text & control borders | 4.74:1 / 5.13:1 (PASS) |
| `--n-accent` | `#0284C7` (`#0369A1` text) | Fjord Blue accent (borders/icons `#0284C7` 3.78:1+; small text/CTA `#0369A1` 5.47:1) | PASS |
| `--n-tusk` | `#D97706` (`#92400E` text) | Warm Amber secondary (tusk `#D97706` 3.19:1+; small text `#92400E` 6.54:1) | PASS |

## 3. Semantic Tokens (Consistent Across All Themes)
- **Success / Habit Done:** `#34D399` (Mint)
- **Warning / Expiring Soon (`#10 Read-Later`, `#8 Subscriptions`):** `#FBBF24` (Amber)
- **Alert / Overdue or High Spend:** `#F87171` (Soft Coral)
- **Contrast rule:** On dark themes (`Deep Sea`, `Polar Night`), semantic tokens render as text over translucent dark fills (6.03:1 to 11.22:1 PASS). On light `Iceberg`, semantic tokens render as solid tag fills with `#0F1B2D` Ink Navy text (6.25:1 to 10.35:1 PASS).

## 4. Typography, Geometry & Accessibility
- **Typefaces (R-06):** `IBM Plex Mono` leads the terminal and technical register (wordmark, section headers, timestamps, habit chips, badges, bottom tabs, ASCII weather), paired with `IBM Plex Sans` for longer priority and article titles so mobile scanning stays comfortable.
- **No Nested Boxes:** Borderless vertical flow separated by `1px` dividers and dotted section headers; only interactive floor-habit chips and state cards carry a `1px` surface container (`4px` radius).
- **Tap Targets (R-03):** All interactive buttons, checkboxes, and bottom icon tabs meet `>= 44px` minimum touch target height (`54px` bottom tab bar).
- **UI States (R-27):** Every tab supports Populated, Empty, Loading, and Error (with working `Retry sync`) states.
- **Mascot (R-23):** Minimal line-art narwhal mark (body outlined in primary accent, spiral tusk in secondary tusk accent) in the header beside `narwhal`. Draft SVG ready for refinement or custom art swap anytime.
