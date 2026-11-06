# SAF and Compose UI alignment review

Date: 2026-11-06 · Standard: [taplinkdemoui v1.4](taplinkdemoui.md)

## Maintainer requirements and resulting behavior

- Align SAF checkout with Compose. SAF now shows products, the current order, and Continue to payment together. Portrait uses bounded menu/order regions and a fixed continuation footer; landscape uses adjacent panes.
- Add products in SAF. The shared Add product tile/dialog validates name and price, converts prices exactly to cents, and persists custom items in a separate local catalog. Saving reveals the product's category. The dialog draft survives rotation. Default menu items are retained.
- Preserve the SAF progress presentation and reuse it in Compose. Both use the same amount, stage symbol, terminal instruction, spinner and notice body. Each demo retains its own cancel/query handlers, event guards, confirmations and payment-result ownership.
- Preserve master/detail during SAF landscape payment. The left order remains visible while the right payment-options pane becomes progress. Short landscape compresses the amount row and preserves the footer. Cancellation acknowledgement exposes the existing result query without a duplicate disabled cancellation action.
- Select the first visible order on initial entry into wide history in both apps, including delayed data arrival. Subsequent refreshes retain the user's selection. Compact entry opens the list; an explicit closed selection stays closed across rotation and refresh.
- In SAF embedded detail, remove Payment Result and Close entirely. The right pane begins with transaction status/details. Wide-history Back leaves history; standalone detail retains Back. Compose keeps its compact Close action in the transaction summary.

## Regression evidence

The additional regression cases cover initial/delayed history selection, compact-to-wide transition, manual closure, refresh/rotation/deletion, exact product pricing, category visibility, persistence serialization, malformed stored data, and shared terminal-stage mapping. Existing SAF progress tests still cover terminal cancelability, duplicate/stale/wrong-transaction events and cancellation acknowledgement waiting for the original result.

Production validation command:

```sh
./gradlew :app-compose:assembleDebug :app-compose:testDebugUnitTest :app-compose:lintDebug \
  :app-saf:assembleDebug :app-saf:testDebugUnitTest :app-saf:lintDebug --offline --console=plain
```

Final results are recorded in [validation.txt](demo-ui-alignment-review-20261106/validation.txt).

## Compose rendering evidence

Paparazzi `2.0.0-alpha02`, actual Compose components, offline Layoutlib rendering. Temporary plugin/test-source configuration was restored after rendering. Screenshots and contact sheets were deleted after inspection, as requested; only fixtures and this text review remain.

- Compose: 21 final renders, covering present card, PIN and finishing payment at seven viewport/theme/font configurations. Portrait renders use `PortraitProgressLayout`; landscape renders use `TransactionProgressTableScreen`. Both render the production `SettleRightPanel` and shared progress body.
- SAF: 41 final renders. Checkout, review, progress and recent checks use seven configurations each; empty checkout, add-product dialog, PIN, reconnection, cancellation and finishing each add phone/short-landscape coverage; the add-product dialog also covers narrow large text.
- Common matrix: 360 × 800, 640 × 360, 1024 × 720 and 1280 × 800 dp at font scale 1.0; 320 × 640 and 1280 × 800 at 1.5; 1024 × 720 in dark theme.
- SAF history renders use the actual `RecentChecksContent` initial selection and production detail content through its detail slot, with local fixture records in place of the live repository.
- Reproduction source: [Compose fixture](demo-ui-alignment-review-20261106/fixtures/compose/ProgressAlignmentVisualTest.kt), [SAF fixture](demo-ui-alignment-review-20261106/fixtures/saf/SafAlignmentVisualTest.kt). Temporarily add the Paparazzi plugin and the appropriate fixture directory as a test source set; run `testDebugUnitTest --tests '*AlignmentVisualTest*'`; restore build files afterward.

## Review and repair loop

The first renders exposed short-landscape progress crowding: a stacked amount/reference block and repeated footer guidance pushed cancellation/reconnection instructions below the visible area. The repair uses one amount row, a side-by-side symbol/instruction group and fixed actions. Acknowledged cancellation keeps the available query action. Re-rendered card, PIN, reconnection, finishing and cancellation states show the current instruction and appropriate action clearly.

| Dimension | Final inspection |
|---|---|
| Typography | Amounts use tabular figures; stage titles remain distinct from terminal instructions. Narrow large-font text wraps inside the available pane. |
| Whitespace | Portrait checkout has bounded menu/order regions; wide checkout and payment use stable gutters. Short progress removes duplicated vertical framing. |
| Visual hierarchy | Product selection leads to an inline order and continuation action. Payment preserves order context. Wide history immediately shows the first order's content. |
| Color | Shared SUNMI-orange theme, original TapLink mark and light/dark semantic states retained. |
| Motion | Existing route transitions, press feedback and indeterminate loading remain in use. Progress follows actual terminal events; completion events continue waiting for the payment result. Runtime timing was not measured. |
| Micro-interaction | Add-product validation, saved dialog draft, explicit selection, retained refresh state and fixed cancel/query actions checked in source and applicable regression cases. |
| Responsive | Common matrix plus short-landscape cancellation/reconnection and narrow large-text dialog reviewed. Scrollable order/details retain their footer actions. |
| Originality | Both demos use the same TapLink POS composition and progress language, with SAF's route/risk information preserved. |

No unresolved visual issue was found in the inspected matrix. Device keyboard behavior, real rotation/Back, restart persistence and connected-terminal payment transitions remain on-device acceptance items; this pass used local builds, unit tests and Compose rendering.
