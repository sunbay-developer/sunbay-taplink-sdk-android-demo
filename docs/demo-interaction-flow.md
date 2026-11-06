# Demo interaction flows

Date: 2026-11-06 · Applies to `app-compose` and `app-saf` · Companion to [taplinkdemoui](taplinkdemoui.md).

## Checkout and payment

| App / layout | Operator sequence | Space and focus |
|---|---|---|
| Compose, portrait | Select products → adjust the current order → choose a payment method → Pay → payment status → Done / transaction details | Keep the amount and primary action with the current order. Product browsing and order inspection have separate bounded regions. |
| Compose, landscape | Select products beside the current order → Continue to payment → review the order and payment method / split → Pay or Charge → status → Done | At 720 dp and above (1000 dp with large text), settlement has an order-summary pane and a payment pane. Short, narrower windows retain a full-width payment workspace with Order summary available on demand. |
| SAF, portrait | Select products → adjust the inline current order → Continue to payment → tax / processing route → Pay → existing confirmation → payment status → result | Product browsing and order inspection have separate bounded regions. The total and continuation action stay visible. Review has a scrolling body and a persistent payment action. |
| SAF, landscape | Select products beside the current order → Continue to payment → inspect the order beside tax / processing route → Pay → existing confirmation → progress beside the order → result | Checkout and review use two panes at 720 dp, or from 600 dp in short landscape windows, with normal font scale. Payment replaces the right options pane with progress while the left order remains visible. Large text uses two panes from 1000 dp. |

### Payment continuity

- Rotation changes presentation only. A `READY_TO_PAY` draft continues to require an explicit Pay / Charge action in either orientation.
- Switching to portrait preserves split-payment editing and paid-line state. Wide split rows align method, amount and Charge; narrow rows stack the method above amount and Charge.
- The split list scrolls inside a bounded area. Cancel / Pay stays outside it. `End split` is distinct from canceling the order.
- SAF shows the current order directly in both layouts. Add product opens the shared name/price dialog; its draft survives rotation. Saving stores the product locally and shows its category without adding a payment or quantity automatically. Prices are converted exactly to cents; the catalog accepts positive prices with at most two decimal places, up to $999,999,999.99.
- Both progress screens use the shared SAF-style amount, stage symbol, instruction and spinner. Short landscape compresses the amount row and keeps payment actions fixed. Cancellation acknowledgement continues waiting for the original transaction result; an available result query stays accessible.
- System back on Compose settlement follows the same `canNavigateBack` rule as the app bar. SAF keeps its existing abort request / confirmation path while paying.
- Existing request IDs, amount calculations, payment service calls, timeouts, unknown-result query guidance, offline acceptance wording and destructive confirmations remain authoritative.

## History and transaction inspection

| Available width | Layout | Forward and back behavior |
|---|---|---|
| Below 840 dp, including 640 × 360 and 800 × 480 landscape | Full-width list, then full-width detail | Tap a transaction to inspect it. Back returns to the list at its retained scroll position. A further Back returns to the previous screen. |
| At least 840 dp; at least 1000 dp when font scale exceeds 1.3 | List and detail side by side | First entry selects the first visible order after data arrives. Tapping another row changes detail. The history page Back button and system Back return directly home in both demos, including when an order is selected. Compose Close clears only the detail. SAF displays detail without a heading or Close button. |
| Resized / rotated with a selection | The same transaction, adapted to one or two panes | Selection does not depend on orientation. Clear / filtering away the selected item closes it without automatically selecting another row. |

- History page navigation and detail closure are separate actions. Selecting a row or automatically selecting the first order must not consume the history page Back action. Compact full-screen detail Back continues returning to the list; the cloud Batches subpage continues returning to transactions.
- The list pane is 38% of the available width, bounded to 340–420 dp (up to 460 dp for large text). Its width stays stable while opening or closing detail.
- Main-demo status filters lead the workspace toolbar; cloud synchronization sits at the trailing edge. Connection mode is a secondary overflow menu, with a removable chip only when an explicit mode filter is active.
- Rows emphasize order identity, amount and status. Connection mode, time and SAF state remain available. SAF omits item previews in the two-pane list because the selected detail provides them.
- Selection has an outline / tint, a check mark and accessibility state. Status includes text and an icon, with semantic colors in both themes.
- Each detail ViewModel is keyed to the transaction ID. A detail pane chooses its own layout from its available width, rather than assuming the entire device width.
- Wide detail headers use compact alignment; narrow detail headers retain readable stacking. Embedded main-demo detail omits the redundant Order Details app bar and places Close in the transaction summary. Embedded SAF detail omits both Payment Result and Close. Standalone detail retains its page title and Back action. Embedded headers consume no additional system-bar inset.

## Navigation and feedback

- Repeated taps on the same destination within 300 ms are suppressed by a shared navigation gate. A different destination or Back is accepted immediately.
- Payment result delivery bypasses tap throttling. Completion replaces the progress/review route according to the existing return path.
- Keep the shared 140–220 ms route transitions, standard ripple and 130 ms press feedback. Reserve loading states for real work and preserve existing duplicate-submit guards.
- Avoid explanatory subtitles for these flows. The pane arrangement, selection, button placement and action labels express the sequence.

## Verification

Regression cases cover initial history selection after delayed loading, selection retained across refresh/rotation, product cents validation and persistence serialization, shared terminal-stage mapping, rapid return after opening a screen, a different destination during the same interval, duplicate taps, re-opening after Back, explicit detail closure, reordered data, deleted/filtered selections and width/font breakpoints.

Visual evidence and exact build results are in [the interaction review](demo-ui-flow-review-20261106.md) and [the SAF/Compose alignment review](demo-ui-alignment-review-20261106.md). Device rotation, hardware Back, IME behavior, motion timing and connected-terminal payment transitions remain part of the on-device acceptance pass.


### History Back correction — 2026-11-06

The Compose list previously consumed Back whenever a transaction was selected, including the automatically selected first order in a two-pane layout. Detail closure now applies only when the detail occupies the single pane. A two-pane history Back reaches the existing `ToMain` navigation event; the app bar and system Back share that handler. SAF already uses the same width-sensitive rule.

Source-traced acceptance cases: selected or unselected wide history returns home; compact full-screen detail returns to its list; explicit Compose Close clears the detail; the cloud Batches subpage returns to transactions. This callback-only correction changes no rendered layout or colors, so no new screenshots were generated.

Validation: `:app-compose:assembleDebug :app-compose:testDebugUnitTest :app-saf:assembleDebug :app-saf:testDebugUnitTest --offline --console=plain` passed in 8 s (38 Compose + 43 SAF tests, zero failures/errors/skips). `:app-compose:lintDebug :app-saf:lintDebug --offline --console=plain` passed in 44 s (zero errors; 48 Compose / 51 SAF warnings). `git diff --check` passed. Device Back-button interaction was not exercised in this pass.
