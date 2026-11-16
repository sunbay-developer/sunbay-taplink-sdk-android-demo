# taplinkdemoui — TapLink Demo UI Standard

Version: 1.9 · 2026-11-16 · Scope: `app-compose` and `app-saf`

## Intent and authority

Deliver a distinctive, polished POS interface across typography, whitespace, hierarchy, color, motion, micro-interactions, responsiveness and originality. The maintainer requested an Awwwards / Webby / FWA quality benchmark, SUNMI orange, and the existing project logo. This standard governs presentation; payment rules, risk notices, confirmations and action availability continue to follow their existing contracts.

The implementation baseline is `app-compose` commit `9784937`. Both apps compile the same Compose source and resources. Use `TaplinkTheme`; `SafDemoTheme` delegates to it. Keep reusable design tokens in `app-compose/ui/theme`, rather than introducing a second palette.

## Brand and foundations

- **SUNMI orange: `#FF6000`**, from the official [SUNMI VI, page 20](https://cdn.sunmi.com/public/generalfile/mgt_import/4ba3f991557e4910941504c50ebcbee6.pdf). Keep this value in both light and dark themes. Use it for primary actions and deliberate accents.
- **Logo:** `app-compose/src/main/res/drawable-nodpi/taplink_logo.png`, identical to the project's `ic_launcher-playstore.png`. Render through `TaplinkMark`, with its original proportions and colors. Do not redraw, substitute or tint it.
- Orange buttons use `onPrimary` charcoal (`#231F20`, contrast 5.38:1). Body copy uses `onSurface`; supporting copy uses `onSurfaceVariant`. Avoid small orange text on cream or white.
- Light foundation: warm background `#FAF8F4`, surface `#FFFEFB`, ink `#232720`. Dark foundation: background `#171B17`, surface `#1F241F`, ink `#E9E8E0`. Read values from Material tokens.
- Success and connection readiness use semantic green (`tertiary`). Pending, offline acceptance and unresolved processing use an amber warning tone (`#805008` light / `#EFC078` dark, provided by SAF semantic helpers); errors use `error`. Every status also has a text label or icon. Local acceptance retains its existing pending/risk wording.
- Use the shared sans-serif type scale: 24–32 sp page/amount emphasis, 16–22 sp section titles, 14–16 sp body, 12–14 sp secondary labels. Use tabular figures for amounts. Support system font scaling; never ellipsize monetary totals or risk text.
- Base spacing: 4 / 8 / 12 / 16 / 24 / 32 dp. Page gutters 16–24 dp; card padding 16–24 dp; card gaps 12–16 dp. Prefer quiet one-pixel outlines to stacked shadows. Shared corner radii: 8 / 12 / 18 / 24 / 28 dp.

## Selective orange emphasis

Maintainer direction (2026-11-06): add a little more SUNMI orange to reduce the neutral appearance, while keeping most content quiet.

- Use `brandSurface` (8% primary composited over surface) for main checkout/history/payment headers and the current-order context. Keep product browsing and ordinary detail cards on neutral surfaces.
- Use opaque `primaryContainer` for selected product/order cards, with SUNMI-orange quantity markers and selected category chips. Preserve selection marks, quantities and accessibility state.
- Use `brandEmphasis` for key titles and monetary totals: `#AC4000` in light theme and `#FFB78F` in dark theme. On the supported surfaces these text colors meet 4.5:1 contrast. Keep ordinary item text and secondary values neutral.
- Use exact `#FF6000` for the shared in-flight payment symbol, with charcoal `onPrimary` artwork. Keep success, failure, connectivity and SAF risk states on their semantic palettes.
- Concentrate saturation around the current task and selected content. Avoid filling every card, utility control or description with orange.

## Composition and interaction

1. Give each screen one clear purpose and one dominant next action. Organize checkout as menu → current check → review/payment. Show connection state near the page identity and keep amounts close to the action they describe.
2. On narrow screens, separate the brand row from utility actions. Show the current order inline, with the cart total/action visible outside the scrolling menu. Both demos provide an Add product tile and retain custom products locally. On wide screens, use a readable cart pane and an adaptive product grid. Layout depends on available width and font scale, including multi-window use.
3. All controls have at least 48 × 48 dp touch targets. Primary actions have a 56 dp minimum height and can grow with text. Quantity, delete, back and status controls need meaningful accessibility labels. Selected state must be visible through more than color.
4. Use restrained press feedback (130 ms, scale 0.975), existing ripple, and short route transitions (140–220 ms). Loading state shows the current operation and disables duplicate submission. Honor the system animator duration scale; keep idle surfaces still.
5. Preserve dark-theme parity, readable disabled states, keyboard/scroll access, empty states, loading states and errors. Keep payment abort, offline acceptance, refund/void and configuration authorization confirmations intact.
6. Distinctiveness comes from SUNMI orange, the real TapLink mark, warm surfaces, disciplined type and clear POS workflows. Avoid decorative dashboards, fabricated operational metrics or generic gradients that compete with the task.

## Content economy and layout clarity

Maintainer direction (2026-11-06): **“Avoid unnecessary secondary labels and descriptions. Let the layout do the explaining.”**

- Show each page/section purpose once. Remove introductory slogans, repeated subtitles, generic product initials/icons and decorative descriptions that add no decision value.
- Product tiles prioritize name, price and quantity feedback. The SAF catalog uses category filters without a search field. Preserve accessibility labels even when visible explanatory copy is removed.
- Keep actual connection mode, transaction status, amounts/units, field labels, timeout guidance and risk/authorization notices. They support decisions and are not decorative descriptions.
- Use alignment, spacing and grouped controls to express relationships. Present mutually exclusive payment routes as one radio group. Avoid a card or badge around every label.
- Give each pane one scrolling container. Avoid an independently scrolling item list inside an already scrolling order summary. Keep primary payment actions outside the scrolling area.
- Review empty and populated states at narrow, wide and large-font sizes; reducing copy should reduce wasted height rather than leave empty placeholders.

## Orientation and task continuity

Follow [Demo interaction flows](demo-interaction-flow.md) for the separate Compose / SAF portrait and landscape paths, settlement, history, Back and rotation behavior.

- Keep connection-mode filtering in a secondary menu. Show the active mode only when it filters the list. Embedded master/detail content starts with transaction information; omit repeated page titles. Compose places Close in its transaction summary; SAF has no embedded Close action.
- Choose list/detail panes from available width and font scale. Short landscape screens use a single history pane; a landscape flag alone is insufficient.
- On first entry into a two-pane history, select the first visible order once data arrives. Keep the selected ID and list scroll position through layout changes; refresh must not steal a manual selection. Explicitly closing a detail remains closed until another selection. The history page Back button and system Back return directly home in both demos when the list is visible, even with a selected detail. Compose Close clears only the embedded detail. Compact full-screen detail Back returns to the list. SAF embedded detail shows content directly, without a Payment Result heading or Close button.
- Rotate / resize without triggering payment. Preserve the current draft and split state, with a visible explicit next action.
- Keep settlement and review primary actions outside scrolling content. Constrain split rows and detail content to their actual pane. SAF wide payment retains its order-summary pane while progress replaces the options pane. Both demos reuse the same amount, stage symbol, terminal instruction and loading presentation; short landscape uses a compact progress body. Each app retains its existing cancellation and result-query rules.
- Repeated-tap protection must not discard a different action, Back, or a payment-result transition.

## Connected devices in settings

- Share the same device section across both demos. Use a quiet outlined list with a warm header; put the serial number first, with transport and connection state beneath it.
- Show availability as a compact semantic badge and terminal Internet status as a separate text/icon pair. Preserve `Unknown`, `Not ready` and `Recovering`; a connected transport does not establish readiness or Internet access. Humanize SDK enum labels without changing their meaning.
- Keep Refresh in the header, Disconnect beside its device, and Disconnect all in the header overflow. Preserve the bulk action for legacy connections even when the registered-device list is empty. Icon controls require descriptive accessibility labels and 48 dp targets.
- Wide rows align identity, status and actions. Narrow panes and large fonts stack status below identity and wrap long serials. Use the settings page's existing scroll container; avoid nested scrolling and fixed row heights.
- Keep lifecycle polling, snapshot errors and connection operations in the existing directory and connection manager. Status refreshes should not animate or reorder the interface gratuitously.
- Legacy LAN peers may connect without a verified-terminal snapshot. Match the active connection callback's actual IP and port to the settings row, and show the address under Connected devices with connection state only. Keep serial, readiness and Internet status unknown until supplied by the SDK. Clearly label legacy release as Disconnect all; verified terminals retain their individual disconnect action. Keep connected address fields read-only and readable, stacking IP and port at narrow widths or large font scales.

## Tapro UI alignment (v1.3.8)

Synced from `tapro/docs/knowledge-base/Tapro UI 设计规范方案.md` (v1.3.8), adapted for `taplinkdemo`'s light/dark theme parity and SUNMI orange `#FF6000` palette:

- **4 dp grid & containment hierarchy**: All spacing and component sizes follow the 4 dp grid (`4 / 8 / 12 / 16 / 24 dp`), with outer page gutters ≥ card padding ≥ inner item gaps.
- **Single-emphasis & anti-slop discipline**: Each element uses at most one visual emphasis mechanism (no stacked shadow + border + gradient). Cards use flat `E0` surfaces with quiet 1 px `outlineVariant` borders rather than drop shadows. Keep at most two bold weight tiers per screen (title and primary amount). Never place emoji in UI copy.
- **Tabular figures (`tnum`) & negative amounts**: Monetary amounts, timestamps, counts, card tails (`****1234`), and numeric identifiers (SN, MID, TID, batch/order IDs) use `fontFeatureSettings = "tnum"`. Refunds, voids, and negative amounts use `error` with a minus sign; never use green for ordinary positive amounts.
- **Outlined semantic status badges**: Status pills use `CircleShape` with a 1 px semantic border (`tertiary` / `error` / warning / `outlineVariant`), a subtle tinted container, ≥ 4.5:1 readable text, and an accompanying icon or text label.
- **Buttons, disabled state & loading state**: Action buttons default to `56 dp` height (`48 dp` for compact utility controls); filter chips use `40 dp` visual height with a `48 dp` touch target. Disabled buttons use neutral gray (`outlineVariant` container + muted `onSurfaceVariant` content) rather than tinted orange so interactivity is unmistakable. Loading buttons preserve their active container color and width while replacing the label with a `20 dp` progress indicator.
- **Dividers & missing values**: Use `0.5–1 dp` `outlineVariant` dividers aligned with text and omit the divider after the final row. Display missing values as `--` or `Not available`, never `null`.
- **Motion tiers**: Quick `120 ms` (press/toggle), Standard `200 ms` (expand/crossfade), Emphasized `300 ms` (route/sheet transitions). Limit concurrent animations to ≤ 2 and avoid `infiniteRepeatable` or `animateContentSize` inside scrolling list items.

## Eight-dimension acceptance checklist

| Dimension | Required evidence / repair trigger |
|---|---|
| Typography | Inspect hierarchy, line wrapping, labels and amount alignment. Repair clipped copy, ambiguous numbers or competing emphasis. |
| Whitespace | Inspect outer gutters, repeated card gaps and content density. Repair accidental gaps, crowding or excess empty framing. |
| Visual hierarchy | Page purpose, state, amount and next action are identifiable at a glance. Repair equal-weight competing actions or buried totals. |
| Color | Verify official orange, original logo, light/dark tokens and semantic state distinctions. Normal text target ≥4.5:1; large text and meaningful UI boundaries ≥3:1 where applicable. |
| Motion | Inspect transition/press/loading code and animation-scale support; exercise transitions when an interactive runtime is available. Record runtime coverage honestly. |
| Micro-interaction | Review target size, press/ripple, selection, loading/disabled states, accessibility labels and confirmation paths. |
| Responsive | Render 320 × 640, 360 × 800, 640 × 360 and 1024 × 720 dp, plus dark mode and font scale 1.5. Inspect long names, empty/populated content and scroll/footer relationships. |
| Originality | Compare brand composition and craftsmanship to the benchmark references. Keep a coherent TapLink POS identity across both apps. |

Visual benchmarks: [Monopo London — Awwwards SOTD](https://www.awwwards.com/sites/monopo-london), [Stripe Sessions 2024 — Honorable Mention](https://www.awwwards.com/sites/stripe-sessions-2024), [Koto — Honorable Mention](https://www.awwwards.com/sites/koto). Borrow discipline in type, spacing, limited palette and feedback; adapt it to a transactional Android interface. These are visual references, not a claim of award certification.

## Review loop and delivery

`READ actual rendered UI → COMPARE all eight dimensions → PATCH observed gaps → REBUILD / RENDER → repeat`.

Use real Compose renders, not HTML approximations. Cover each changed page and meaningful state, including checkout, review, recent checks, transaction result, SAF management and diagnostics. Save source fixtures, verification results and a short review under `docs/`. Rendered screenshots may be removed at the maintainer's request; retain the text review and remove stale image links. Record the viewport, theme, font scale, render method, defects found and subsequent repairs. Completion means no unresolved visible defects in the declared matrix; distinguish static evidence from device interaction and payment validation.

Before delivery run affected-module Kotlin compilation, applicable unit tests and Android lint. Record exact results, warnings and pending device checks. Keep temporary rendering dependencies and test fixtures out of production build configuration. Future visual changes must reference this standard and repeat the affected checks.
