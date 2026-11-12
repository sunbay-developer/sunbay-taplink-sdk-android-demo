# Cloud transaction terminal filter — 2026-11-12

## Behavior

The Cloud sync Filters dialog defaults to **All terminals**. Applying this selection omits `terminalSn` from `/v1/transaction/list`, even when the Cloud connection has a configured terminal. Switching All terminals off exposes the Terminal SN field, prefilled from the connection configuration and editable for the query. Applying sends the trimmed SN. Empty or whitespace-only SN disables Apply & sync and is rejected by the request builder when terminal filtering is enabled.

Switching All terminals back on retains the entered SN as a draft value while omitting it from the HTTP query. Cancel discards the dialog draft. The selection applies to date-range queries, batch-number queries, refresh and subsequent pages. Settlement batch endpoints retain their required terminal parameter. Cloud syncing continues to merge fetched records into the local history using the existing behavior.

This follows the maintainer's request to make SN omission selectable in Filters and the existing API schema's optional `terminalSn` filter. No SDK or backend protocol change is introduced.

## Rendering and review

Paparazzi `2.0.0-alpha02` rendered the actual `CloudSyncFiltersDialog`, `HistoryFilters`, shared `PosDialog` and `TaplinkTheme`. The temporary plugin and fixture source-set registration were restored out of `app-compose/build.gradle.kts` after rendering; its original SHA-256 is `731dbfe30602c658cf0c26c981984cf2b85e077923e4fa755c6217dfb0420530`.

The [fixture](demo-ui-cloud-terminal-filter-review-20261112/fixtures/CloudTerminalFilterVisualTest.kt) covers 24 cases: All terminals, a selected terminal with a long SN, an empty selected SN and a batch query, each at 320 × 640, 360 × 800, 640 × 360 and 1024 × 720 dp, plus 360 × 800 dark mode and 320 × 640 at font scale 1.5. Dark mode is supplied to both Android configuration and the Compose theme. [Render results](demo-ui-cloud-terminal-filter-review-20261112/render-tests.json) record all cases with zero failures or errors.

Representative renders: [All terminals](demo-ui-cloud-terminal-filter-review-20261112/screenshots/all-terminals.png), [selected terminal](demo-ui-cloud-terminal-filter-review-20261112/screenshots/selected-terminal.png).

| Dimension | Evidence |
|---|---|
| Typography | Labels remain readable; the dialog title and action text wrap at font scale 1.5. The editable single-line SN uses the text field's horizontal scrolling. |
| Whitespace | The new row uses shared 8/12 dp spacing and existing dialog gutters. |
| Hierarchy | Terminal scope appears first; the SN field appears only when filtering by terminal. Apply & sync remains in the fixed action area. |
| Color | Shared light/dark colors, SUNMI-orange switch and primary action, and semantic error styling are retained. |
| Motion | Standard Material switch/touch feedback is used. No custom animation or idle motion is added. Runtime timing was not measured. |
| Micro-interaction | The full row is toggleable with Switch accessibility semantics and a minimum 48 dp target. Empty SN shows an error and disables Apply. Draft cancellation and request mapping were source-reviewed. |
| Responsive | All 24 rendered states were inspected. Query-mode chips use FlowRow. Short-landscape and large-font content scroll within the shared dialog, with actions outside the scroll area. |
| Originality | The new control follows the existing TapLink POS dialog, type scale and brand styling. |

No unresolved visible defect was found in this render matrix. These are offline Compose renders and local HTTP regression tests; physical-device interaction and backend data checks remain pending.

## Verification

Exact commands and final test/build/lint results are recorded in [validation.txt](demo-ui-cloud-terminal-filter-review-20261112/validation.txt).
