# app-saf UI review — 2026-11-06

Standard: [taplinkdemoui](taplinkdemoui.md). Shared Compose baseline: `9784937`.

## Delivered changes

- Reuse `TaplinkTheme` for SAF previews as well as the application; remove the stale duplicate color, shape and typography definitions.
- Keep official SUNMI orange `#FF6000` and the original TapLink POS logo. The drawable and existing Play Store icon are byte-identical.
- Separate checkout identity and utility controls on phones; use an adaptive menu grid, readable quantities and 48 dp cart controls. Keep the cart total/review action visible. Short landscape uses compact product cards with prices visible immediately.
- Use quiet outlined panels, consistent spacing, stronger totals and a fixed phone payment action. Wide review panels size to their content. Preserve the existing payment confirmation and availability conditions.
- Harmonize SAF configuration, recent checks, results and USB diagnostics. Green identifies approval/readiness; amber identifies pending/offline/unknown outcomes; the original status and risk wording remain intact.
- Add 140–220 ms navigation transitions and shared 130 ms product press feedback. Keep the existing navigation debounce, loading guards, payment actions and SDK state management.
- Use actual window dimensions for split layouts and narrow titles. Large-text risk dialogs keep their text scrollable and actions visible.

## Render method and matrix

Real Android Compose rendering with Paparazzi `2.0.0-alpha02` (local JVM/layoutlib, mdpi). The fixtures call the same state-driven composables used by each runtime screen. All terminal IDs, amounts and orders in evidence are synthetic fixtures. No terminal or SDK operation was invoked.

The [render fixture](app-saf-ui-review-20261106/SafVisualTest.kt) and [SHA-256 manifest](app-saf-ui-review-20261106/manifest.json) accompany **43 final screenshots**. The Paparazzi plugin/source directory was attached temporarily, then the original `app-saf/build.gradle.kts` was restored byte-for-byte. Rendering dependencies are absent from production configuration.

| Coverage | Dimensions / states |
|---|---|
| Checkout | 360×800, 320×640, 1024×720, 640×360 dp; light/dark; populated, empty, search with no results; font scale 1.5 at 360 and 320 dp |
| Review, SAF management, recent checks, pending result | 360×800, 320×640, 1024×720 dp; light/dark; font scale 1.5 at 360 and 320 dp |
| Cart content | 360×800 and 320×640 dp at font scale 1.5; exact component used by the sheet and side pane |
| Offline acceptance / SAF authorization | 360×800 and 320×640 dp at font scale 1.5 |
| Additional states | Approved result, payment progress, USB empty state and USB device details |

Screenshots represent initial scroll positions. Lower content and long risk notices remain in scrolling containers. Cart content is rendered independently; bottom-sheet opening/drag gestures require runtime verification.

## Review loop

1. Initial 27 renders exposed the short-landscape price position and phone payment action below the fold. Compact cards and a fixed payment footer resolved both.
2. Expanded coverage to 38 renders exposed large-text authorization actions exceeding available height. Growing buttons, wrapping labels and a bounded scrolling text area resolved the clipping while preserving the full risk wording.
3. Added the narrow 1.5× font configuration, for 43 renders. Long page titles and the checkout status/actions needed dedicated narrow layouts; the updated renders show complete titles and controls.
4. Lint identified three new uses of configuration screen dimensions. Replaced them with `LocalWindowInfo.containerSize` and density-aware values. All 43 images remained byte-identical after that change.

| Dimension | Final review |
|---|---|
| Typography | Shared hierarchy, readable body copy, prominent amounts; long status/risk text wraps. Narrow large-text titles fit. |
| Whitespace | 16–20 dp card/page gutters, regular gaps and quiet outlines. Review cards avoid excessive empty height. |
| Hierarchy | Logo/state identify checkout; products precede check/review. Phone totals/actions remain visible. Results distinguish state, amount, details and operations. |
| Color | Official orange and source logo verified; primary text contrast is 5.38:1. Light/dark renders preserve readable hierarchy; semantic statuses include text and icons. |
| Motion | Source review confirms short Compose transitions, shared press feedback and loading animation. System animation scaling is inherited. Device smoothness is pending. |
| Micro-interaction | Quantity/delete targets use standard 48 dp IconButtons; primary actions use a 56 dp minimum. Selection has a check/count, operation loading remains disabled, existing confirmation callbacks are retained. Touch/TalkBack execution is pending. |
| Responsive | Declared viewport/font/theme matrix reviewed; identified clipping repaired. Scrollable lower content remains accessible through existing containers. |
| Originality | SUNMI identity, original TapLink POS mark, warm surfaces and restrained type remain consistent with the main app. Benchmark comparison follows the references in the standard. |

No unresolved clipping or overlapping controls were observed in the declared static matrix. Award references provide an aesthetic benchmark, without implying an external award or independent certification.

## Validation

Production configuration restored; final validation completed successfully ([build output](app-saf-ui-review-20261106/validation.txt)):

```bash
./gradlew :app-saf:compileDebugKotlin :app-saf:testDebugUnitTest :app-saf:lintDebug --offline --console=plain
./gradlew :app-compose:compileDebugKotlin :app-compose:testDebugUnitTest --offline --console=plain
```

- `app-saf`: compilation passed; **37 tests / 12 suites**, zero failures/errors/skips.
- `app-compose`: compilation passed; **19 tests / 5 suites**, zero failures/errors/skips (unchanged main app).
- SAF lint: **0 errors, 44 warnings, 1 hint**. Remaining categories include dependency suggestions, existing screen-size helpers, modifier ordering, certificate-manager checks and resource recommendations; full details remain in `app-saf/build/reports/lint-results-debug.html`.
- Rendering: **43 fixtures passed** after the final window-size change; final PNG hashes match the stored manifest.
- `git diff --check`: passed. Production Gradle file restored byte-for-byte; the original logo match was verified.
- No ViewModel, state, intent, repository, service or SDK contract changes. No new production dependency.

Device gesture behavior, TalkBack traversal, keyboard interactions, animation smoothness and terminal/payment flows await device validation. The local renders and unit tests cover the evidence described above.

To reproduce the visual matrix, temporarily apply `id("app.cash.paparazzi") version "2.0.0-alpha02"` to `app-saf`, add this directory's `SafVisualTest.kt` as a temporary test source, and run `:app-saf:testDebugUnitTest --tests '*SafVisualTest*'`. Restore the module build file before the normal test/lint run. The fixture specifies every viewport, theme, font scale and synthetic state.

## Selected evidence

### Checkout — tablet

![Checkout tablet](app-saf-ui-review-20261106/checkout-tablet.png)

### Checkout — phone and short landscape

![Checkout phone](app-saf-ui-review-20261106/checkout-phone.png)

![Checkout short landscape](app-saf-ui-review-20261106/checkout-landscape.png)

### SAF management — tablet

![SAF management tablet](app-saf-ui-review-20261106/saf-tablet.png)

### Review and pending outcome

![Review phone](app-saf-ui-review-20261106/review-phone.png)

![Pending outcome](app-saf-ui-review-20261106/result-phone.png)

### Large-text authorization

![SAF authorization, 320 dp, font scale 1.5](app-saf-ui-review-20261106/saf-prompt-large-type.png)
