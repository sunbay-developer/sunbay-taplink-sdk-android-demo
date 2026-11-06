# Demo layout simplification — 2026-11-06

Standard: [taplinkdemoui v1.1](taplinkdemoui.md). Baseline: `653076a`.

Maintainer direction: “Avoid unnecessary secondary labels and descriptions. Let the layout do the explaining.”

## Changes

- Both catalogs now share `PosProductTile`: product name, amount and quantity/add feedback. Removed decorative initials, repeated food icons and menu descriptions. Tiles grow with font scale; large-text grids use wider columns. Existing click/debounce policies remain at the callers.
- Main Demo: removed the redundant POS caption and order heading/empty-state instructions. The order pane owns scrolling; its nested item scroller is removed. Order item names wrap, and the primary total uses the foreground text color.
- Shared settings: removed the introductory headline/subtitle and icon frames. Compact rows keep their section names and actual connection mode. The SAF section label uses spaces to wrap naturally.
- SAF: removed oversized section-icon frames; grouped payment routes into a single accessible radio group. Selection still dispatches the same intent with the same enabled condition. The payment footer remains fixed.
- SAF result: removed the repeated pending-approval sentence and visual amount caption. The full pending-status title remains, the amount retains its accessibility description, and unknown outcomes retain “Query this request before attempting another payment.” Authorization/risk notices remain intact.
- The previously removed SAF search field remains absent. No state, ViewModel, service, repository or SDK contract changes.

## Render review

**57 real Compose render cases**: 11 main Demo and 46 SAF. Paparazzi `2.0.0-alpha02` was applied temporarily; both module build files were restored byte-for-byte afterward. [Fixtures](demo-ui-layout-review-20261106/fixtures) specify the complete synthetic state/device matrix. The 25 selected screenshots and their image manifest were deleted locally at the maintainer's request on 2026-11-06; fixtures and text validation records are retained.

Coverage includes 320×640, 360×800, 640×360 and 1024×720 dp; light/dark; font scale 1.5; populated/empty catalogs, order/cart content, settings, review, route selection, SAF management, pending/approved/unknown outcomes and existing risk dialogs.

Review iterations resolved the remaining single-line order-name truncation and the large-font SAF settings label splitting its final letter onto a separate line. The final renders show readable names/amounts, consistent gutters and complete primary actions in the reviewed states. Lower content is intentionally scrollable. With the default menu, all six SAF products now fit the 360×800 initial viewport.

Typography, whitespace, hierarchy, color and responsive layout were checked through renders. The original SUNMI mark and orange are unchanged. Existing press/navigation motion is retained. Selection/disabled conditions and accessibility roles were checked in source; gesture, TalkBack and device animation execution remain device-validation items.

## Verification

```bash
./gradlew :app-compose:compileDebugKotlin :app-compose:testDebugUnitTest :app-compose:lintDebug \
  :app-saf:compileDebugKotlin :app-saf:testDebugUnitTest :app-saf:lintDebug --offline --console=plain
```

- Both modules compile successfully.
- Main Demo: 19 unit tests; SAF: 37 unit tests. Zero failures/errors/skips.
- Lint: main Demo 0 errors / 41 warnings / 1 hint; SAF 0 errors / 44 warnings / 1 hint.
- `git diff --check` passes. No production rendering dependency was added.
- [Build output](demo-ui-layout-review-20261106/validation.txt). No device/payment validation was performed.

To reproduce renders, temporarily attach the Paparazzi plugin and the matching `fixtures/compose` or `fixtures/saf` test source directory to each module, run `testDebugUnitTest --tests '*VisualTest*'`, then restore build configuration before normal verification.
