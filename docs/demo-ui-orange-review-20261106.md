# Selective SUNMI-orange UI review

Date: 2026-11-06 · Standard: [taplinkdemoui v1.5](taplinkdemoui.md)

The maintainer requested slightly more SUNMI orange across both demos, with selective emphasis. This pass changes presentation colors and shared color tokens.

## Applied emphasis

- Warm, lightly tinted checkout/history/payment headers and current-order regions establish a consistent visual structure.
- Selected products use opaque orange containers and SUNMI-orange quantity markers. Main-demo history now gives its selected order the same clear fill as SAF; selected amounts use readable orange emphasis.
- SAF's active category uses SUNMI orange. Ordinary products, detail cards and most utility controls retain neutral surfaces.
- Key titles, checkout totals and payment amounts use a readable orange text tone. Remaining settlement amounts use brand emphasis rather than error styling.
- The shared progress symbol uses exact SUNMI orange with charcoal artwork. Payment outcomes, connection status and SAF risk indicators retain their semantic palettes.

## Verification and review

Paparazzi `2.0.0-alpha02` rendered actual Compose components offline: 24 Compose configurations (checkout, progress and history) and 28 SAF configurations (checkout, review, progress and history). The matrix covers 320 × 640, 360 × 800, 640 × 360, 1024 × 720 and 1280 × 800/720 dp, dark theme and font scale 1.5. Fixtures are retained under [the review directory](demo-ui-orange-review-20261106/fixtures).

The review checked hierarchy, text wrapping, spacing, color, selection feedback, responsive panes and the shared brand treatment. Saturated color is concentrated in active controls, quantities and the progress symbol; broad context surfaces use an 8% tint. The inspected states keep totals, status messages and primary actions readable. Layout dimensions, labels, motion and payment handlers were not changed by this pass.

Contrast calculations use WCAG relative luminance and the actual composited colors:

| Pair | Contrast |
|---|---:|
| Light orange emphasis / surface | 5.97:1 |
| Light orange emphasis / brand surface | 5.46:1 |
| Light orange emphasis / selected container | 5.17:1 |
| Dark orange emphasis / surface | 9.34:1 |
| Dark orange emphasis / brand surface | 8.50:1 |
| Dark orange emphasis / selected container | 5.85:1 |
| Charcoal / SUNMI orange | 5.38:1 |

Exact calculation output: [contrast.txt](demo-ui-orange-review-20261106/contrast.txt). Build, unit-test and lint results: [validation.txt](demo-ui-orange-review-20261106/validation.txt).

The rendering-only Gradle configuration was restored. Generated screenshots, contact sheets and Paparazzi reports were deleted after inspection, following the maintainer's preference. This review used local Compose rendering and build checks; device interaction timing was not exercised.
