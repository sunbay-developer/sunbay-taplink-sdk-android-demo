# Demo UI flow review — 2026-11-06

Scope: `app-compose` and `app-saf`. Implements the maintainer's request for smooth operation flows, separate portrait / landscape organization and better landscape transaction history. Builds on the [layout simplification review](demo-ui-layout-review-20261106.md) and [taplinkdemoui v1.3](taplinkdemoui.md).

## Result

- Shared history workspace: stable list width, explicit selection, full-width drill-in on compact screens and an adjacent detail pane on wide screens. Closing detail stays closed. Rotation preserves the selected transaction; filtering away a selection returns to the list.
- Main history moves filters above the workspace, consolidates row metadata, adds visible selection checks and uses the actual detail-pane width for layout. Compact landscape detail headers expose more transaction information above the fold.
- Payment drafts remain explicit on rotation. Settlement supports portrait split editing, bounded split scrolling, persistent footer actions and a compact order-summary entry. `End split` identifies the split toggle separately from order cancellation.
- SAF review uses separate order and payment panes on short landscape screens. The payment button remains outside the scroll area. The cart sheet adapts to the active layout and retains its state.
- Both navigation graphs suppress repeat taps by action rather than blocking every navigation for 700 ms. Result delivery follows its existing return path without a tap lock.
- Semantic status colors and SUNMI filter styling now match both themes. All current payment-risk text and confirmations remain present.

The separate operation paths and return rules are documented in [Demo interaction flows](demo-interaction-flow.md).

## Render matrix and method

Paparazzi `2.0.0-alpha02`, Android Layoutlib and the actual Compose components / shared `TaplinkTheme`. Temporary rendering dependencies were restored out of both production Gradle files after rendering.

| Suite | Cases | Coverage |
|---|---:|---|
| Compose flow | 28 | Orders, selected detail, settlement and split payment × seven viewports/themes/font scales |
| Compose checkout | 8 | Existing empty/populated checkout, narrow/portrait/landscape, dark theme and large text |
| SAF flow | 28 | Recent checks, selected result, review and checkout × seven viewports/themes/font scales |
| Total | **64** | Zero render test failures |

Flow viewports: 360 × 800, 640 × 360, 1024 × 720 and 1280 × 800 dp; 320 × 640 at font scale 1.5; 1024 × 720 dark; 1280 × 800 at font scale 1.5. Checkout additionally covers 320 × 640 at normal font scale and 360 × 800 at 1.5.

History selected-state fixtures compose the production `HistoryWorkspace`, transaction cards and stateless detail/result bodies. Their scaffolds supply representative page chrome without initializing payment services or ViewModels. Other fixtures use the real stateless checkout, recent-checks, review and settlement content. These are Compose renders, not interactive NavHost or terminal tests.

The **32 selected PNGs** and image manifests were deleted locally at the maintainer's request on 2026-11-06, together with temporary capture copies and generated Paparazzi reports. Source fixtures, render test summaries and text validation records remain in [the evidence directory](demo-ui-flow-review-20261106/).

## Review and repairs

| Dimension | Observed issue / final treatment |
|---|---|
| Typography | Large-text Cancel wrapped awkwardly. Equal footer widths keep Cancel / Pay readable; amounts and statuses retain hierarchy. Wide split rows align method / amount / Charge. |
| Whitespace | Narrow 40/60 panes and oversized status headers wasted history space. The list now has bounded width; detail headers compact where the pane permits it. |
| Hierarchy | Selection competed with automatic first-row reopening. Selection is explicit; checks, outlines and semantic state identify the active transaction. |
| Color | Legacy filter orange and large saturated detail banners distracted from actions. Filters use `#FF6000`; statuses use semantic tints, and detail surfaces use shared neutral tokens. |
| Motion | Existing 140–220 ms route transitions and press/ripple behavior are retained. Removed the navigation-wide lock that could discard subsequent actions. Runtime timing requires device verification. |
| Micro-interaction | Fixed close / back consistency, retained list scroll state, keyed detail ViewModels, added accessible selection and aligned system Back with the payment screen's navigation guard. |
| Responsive | Initial short-landscape split rows left too little usable editing space. Adaptive single-row fields, bounded scrolling and persistent footers repaired the issue. SAF review also gained a short-landscape two-pane layout and a large-text breakpoint. |
| Originality | Preserves the existing TapLink logo, SUNMI orange and warm POS surfaces. Layout and action placement explain the workflow without adding instructional subtitles. |

## Follow-up: history control hierarchy

The maintainer's device capture showed that connection mode occupied the dominant filter row and that the embedded Order Details bar repeated the page purpose. The mode selector now lives in the trailing overflow menu; an active mode is shown as a removable chip. Status filters and cloud sync share the toolbar on wide screens. Embedded detail starts directly with the transaction summary and its Close button. Standalone detail retains its title and Back action.

Nine additional real Compose cases passed: cloud history at 1280 × 720, 1024 × 720, 640 × 360 and 360 × 800; 320 × 640 and 1280 × 800 at font scale 1.5; dark theme; an active mode with next-page control; standalone detail. The [fixture](demo-ui-flow-review-20261106/fixtures/compose/HistoryControlsVisualTest.kt) and [test result](demo-ui-flow-review-20261106/history-controls-render-tests.json) remain. These temporary captures and generated Paparazzi reports were deleted after inspection, as requested.

## Build and regression evidence

Executed after restoring production Gradle configuration:

```sh
./gradlew :app-compose:assembleDebug :app-compose:testDebugUnitTest :app-compose:lintDebug \
  :app-saf:assembleDebug :app-saf:testDebugUnitTest :app-saf:lintDebug --offline --console=plain
```

`BUILD SUCCESSFUL in 2m 18s` — 151 actionable tasks, 33 executed, 118 up-to-date. This final run includes the history-control follow-up.

| Module | Unit tests | Failures / errors / skipped | Lint errors | Lint warnings |
|---|---:|---:|---:|---:|
| app-compose | 28 | 0 / 0 / 0 | 0 | 41 |
| app-saf | 37 | 0 / 0 / 0 | 0 | 44 |

Nine added shared-UI regression cases cover immediate Back, changing destination, duplicate taps, reopening a page, keeping an explicit closed state, reordered / removed selection and responsive font/width breakpoints. Existing 56 tests also passed. `git diff --check` passed.

Generated APKs:

- `app-compose/build/outputs/apk/debug/TaplinkPOS-debug-1.0.14.apk`
- `app-saf/build/outputs/apk/debug/app-saf-debug.apk`

See [validation.txt](demo-ui-flow-review-20261106/validation.txt) for the command and extracted results.

## On-device acceptance

Complete on the intended terminal: rotate an unsubmitted draft and a selected history detail, test Back / Close and retained list position, open the keyboard while editing split amounts / tax, rapidly open then return from a page, and complete online / offline / unresolved-payment flows against Tapro. Check animation scale, transition timing, system-bar insets and secondary-display member / tip prompts. No terminal payment or device installation was performed during this review.
