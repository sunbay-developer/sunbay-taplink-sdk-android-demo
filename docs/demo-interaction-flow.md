# Demo interaction flows

Date: 2026-11-06 · Applies to `app-compose` and `app-saf` · Companion to [taplinkdemoui](taplinkdemoui.md).

## Checkout and payment

| App / layout | Operator sequence | Space and focus |
|---|---|---|
| Compose, portrait | Select products → adjust the current order → choose a payment method → Pay → payment status → Done / transaction details | Keep the amount and primary action with the current order. Product browsing and order inspection have separate bounded regions. |
| Compose, landscape | Select products beside the current order → Continue to payment → review the order and payment method / split → Pay or Charge → status → Done | At 720 dp and above (1000 dp with large text), settlement has an order-summary pane and a payment pane. Short, narrower windows retain a full-width payment workspace with Order summary available on demand. |
| SAF, portrait | Select items → open the cart from the bottom bar → review quantities → Review Check → tax / processing route → Pay → existing confirmation → payment status → result | The cart is a sheet. Review has a scrolling body and a persistent payment action. |
| SAF, landscape | Select items beside the cart → Review Check → inspect the order beside tax / processing route → Pay → existing confirmation → status → result | Checkout and review use two panes at 720 dp, or from 600 dp in short landscape windows, with normal font scale. Review reserves the bottom of the payment pane for Pay. Review with large text uses two panes from 1000 dp and a single readable column below it. |

### Payment continuity

- Rotation changes presentation only. A `READY_TO_PAY` draft continues to require an explicit Pay / Charge action in either orientation.
- Switching to portrait preserves split-payment editing and paid-line state. Wide split rows align method, amount and Charge; narrow rows stack the method above amount and Charge.
- The split list scrolls inside a bounded area. Cancel / Pay stays outside it. `End split` is distinct from canceling the order.
- The SAF cart sheet is saved across recreation and appears only in the single-pane layout. Returning to a wide layout shows the inline cart without an additional sheet.
- System back on Compose settlement follows the same `canNavigateBack` rule as the app bar. SAF keeps its existing abort request / confirmation path while paying.
- Existing request IDs, amount calculations, payment service calls, timeouts, unknown-result query guidance, offline acceptance wording and destructive confirmations remain authoritative.

## History and transaction inspection

| Available width | Layout | Forward and back behavior |
|---|---|---|
| Below 840 dp, including 640 × 360 and 800 × 480 landscape | Full-width list, then full-width detail | Tap a transaction to inspect it. Back returns to the list at its retained scroll position. A further Back returns to the previous screen. |
| At least 840 dp; at least 1000 dp when font scale exceeds 1.3 | List and detail side by side | Tap a row to select it. Tapping the selected row keeps it open. Close or Back clears the detail; another Back leaves history. |
| Resized / rotated with a selection | The same transaction, adapted to one or two panes | Selection does not depend on orientation. Clear / filtering away the selected item closes it without automatically selecting another row. |

- The list pane is 38% of the available width, bounded to 340–420 dp (up to 460 dp for large text). Its width stays stable while opening or closing detail.
- Main-demo status filters lead the workspace toolbar; cloud synchronization sits at the trailing edge. Connection mode is a secondary overflow menu, with a removable chip only when an explicit mode filter is active.
- Rows emphasize order identity, amount and status. Connection mode, time and SAF state remain available. SAF omits item previews in the two-pane list because the selected detail provides them.
- Selection has an outline / tint, a check mark and accessibility state. Status includes text and an icon, with semantic colors in both themes.
- Each detail ViewModel is keyed to the transaction ID. A detail pane chooses its own layout from its available width, rather than assuming the entire device width.
- Wide detail headers use compact alignment; narrow detail headers retain readable stacking. Embedded main-demo detail omits the redundant Order Details app bar and places Close in the transaction summary. Standalone detail retains its page title and Back action. Embedded headers consume no additional system-bar inset.

## Navigation and feedback

- Repeated taps on the same destination within 300 ms are suppressed by a shared navigation gate. A different destination or Back is accepted immediately.
- Payment result delivery bypasses tap throttling. Completion replaces the progress/review route according to the existing return path.
- Keep the shared 140–220 ms route transitions, standard ripple and 130 ms press feedback. Reserve loading states for real work and preserve existing duplicate-submit guards.
- Avoid explanatory subtitles for these flows. The pane arrangement, selection, button placement and action labels express the sequence.

## Verification

Regression cases cover rapid return after opening a screen, a different destination during the same interval, duplicate taps, re-opening after Back, explicit detail closure, reordered data, deleted/filtered selections and width/font breakpoints.

Visual evidence and exact build results are in [the interaction review](demo-ui-flow-review-20261106.md). Device rotation, hardware Back, IME behavior, motion timing and connected-terminal payment transitions remain part of the on-device acceptance pass.
