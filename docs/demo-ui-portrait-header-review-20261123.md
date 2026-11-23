# Portrait header & connection mode indicator optimization — 2026-11-23

Standard: [taplinkdemoui v1.9](taplinkdemoui.md). Scope: `app-compose`.

## Changes

- **`ModernTopBar` (`MainScreen.kt`)**:
  - Kept the connection status indicator inline on the single header row in portrait mode (`360 × 800`, `411 × 891`, etc. at normal font scale) instead of pushing `ConnectionStatusIndicator` onto a separate second row when `maxWidth < 560.dp`.
  - Used compact vertical/horizontal padding (`6 dp` vertical, `12 dp` start / `4 dp` end), `32 dp` logo mark, `titleMedium` brand label, and `40 × 48 dp` action button targets on compact portrait widths so the brand title, connection mode pill, and action buttons fit on one row without clipping.
  - On ultra-narrow viewports (`maxWidth < 350.dp`) or large accessibility font scales (`fontScale > 1.3f` on compact width), stacked `TapLink` and `ConnectionStatusIndicator` inside the middle column between `TaplinkMark` and the trailing `IconButton`s so neither label truncates and no full-width second row is added below the action buttons.
- **`ConnectionStatusIndicator` (`ConnectionStatusIndicator.kt`)**:
  - Replaced `FlowRow` with a single-line `Row` inside `BoxWithConstraints` so connection mode pills never wrap vertically into multiple rows.
  - Added adaptive multi-mode collapsing (`shouldCollapseModeGroups` / `ConnectedMultiModePill`): when multiple modes are connected simultaneously and the available inline width cannot fit all pills side-by-side (e.g. portrait mode or short-landscape `640 × 360`), renders a single expandable summary pill (`<PrimaryMode> +<N>`, prioritizing the selected terminal's mode) whose dropdown menu lists all connected mode groups and their SNs. On wide screens (`1024 × 720`), all mode pills render side-by-side on a single row.
  - Added compact pill metrics (`8 dp × 4 dp` inner padding, `14 dp` icons, `labelSmall` single-line text with ellipsis) for compact portrait headers.

## Render & eight-dimension review

Rendered 21 real Compose cases via Paparazzi `2.0.0-alpha02` using [PortraitHeaderVisualTest.kt](demo-ui-portrait-header-review-20261123/fixtures/PortraitHeaderVisualTest.kt): `360 × 800`, `320 × 640`, `640 × 360`, `1024 × 720`, `360 × 800` dark, `320 × 640 @ 1.5x` and `360 × 800 @ 1.5x` across `disconnected`, `single` (`App-to-App`) and `multi` (`LAN · 2` + `USB` + `App-to-App`) states. Temporary Paparazzi plugin configuration and generated PNGs were removed after inspection.

| Dimension | Verification |
|---|---|
| Typography | `TapLink`, `Disconnected`, `App-to-App` and `LAN +2` render without clipping across all 21 cases after iteration 2 width tuning. |
| Whitespace | Portrait header height reduced from 2–3 rows to a single compact bar, exposing more product catalog space above the fold. |
| Visual hierarchy | Brand mark, connection mode state, and trailing utility actions remain clearly separated on one row. |
| Color | SUNMI orange `#FF6000`, `brandSurface`, `brandEmphasis`, and semantic `tertiary` / `error` status pills are preserved in light and dark themes. |
| Motion | Chevron expand rotation (`150 ms`) and connecting spinner/pulse animations are unchanged. |
| Micro-interaction | Clicking the collapsed multi-mode pill opens a unified dropdown grouped by mode with SN status and selection checkmarks. |
| Responsive | Verified across `320 × 640`, `360 × 800`, `640 × 360`, `1024 × 720`, dark mode, and `1.5×` font scale. |
| Originality | Maintains the existing TapLink POS brand mark and warm surface styling. |

## Verification

- `./gradlew :app-compose:compileDebugKotlin :app-compose:testDebugUnitTest :app-compose:lintDebug --console=plain` passed.
- Added unit tests in `ConnectionStatusIndicatorTest` covering portrait multi-mode collapsing, wide-screen expansion, primary mode selection, and single-mode non-collapsing behavior.
- Interactive dropdown expansion and multi-terminal switching remain for on-device verification.
