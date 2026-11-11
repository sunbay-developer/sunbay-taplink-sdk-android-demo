# Sale surcharge rate mode
Date: 2026-11-11 · Standard: [taplinkdemoui](taplinkdemoui.md) · Spec: XSPEC-SDK-TAPRO-SURCHARGE-RATE-001 v1.1
## Change
- Settings adds a **Surcharge** section: "Send surcharge rate on Sale", "Use terminal surcharge rate" (`useHostConfig`), the rate field (percentage, e.g. 3.5) and, outside Cloud mode, "Confirm Debit surcharge removal on this POS". Settings persist in `LocalSurchargePreferences` (lib_service), shared by every Sale entry point.
- `TaplinkPaymentService` attaches `SurchargeConfig` to both Sale paths (`executeSale`, `executeSaleWithSaf`). An invalid custom rate fails before sending; a manual surcharge amount together with rate mode is rejected by the SDK (`SurchargeConfigConflict`). Cloud Sale writes the same `surchargeConfig` JSON (rate as a decimal string, omitted with `useHostConfig`).
- Additional Amounts disables surcharge entry while rate mode is on, with one helper line.
- Debit prompt: `onSurchargeRemovalRequired` returns true only when POS confirmation is enabled **and** the progress screen is attached (`SurchargeRemovalPrompts`). Otherwise the terminal dialog alone applies, so an unattended prompt cannot time out a sale. The progress screen shows "Remove Debit surcharge?" with surcharge, totals and a countdown; `SurchargeRemovalResolved` or the final result closes it.
- `PosDialog` buttons now use a 48 dp minimum height (can grow) and 12 dp horizontal padding, so labels wrap by word at 320 dp and font scale 1.5 instead of clipping. Applies to every PosDialog; no label or layout change otherwise.
## Eight-dimension review
| Dimension | Result |
|---|---|
| Typography | Section reuses settings label/description styles; dialog amounts right-aligned with the total emphasized. First pass clipped dialog buttons at 320 dp ("Cancel sale" / "Remove surcharge"); shortened to Cancel / Remove and title "Remove Debit surcharge?". Second pass split "Remove" at font scale 1.5; fixed by PosDialog button padding. |
| Whitespace | Existing section rhythm; one divider separates the confirmation option. |
| Visual hierarchy | Rate toggle first, source and rate nested; dialog leads with the decision, then amounts, then the window. |
| Color | SUNMI orange switches/primary button; field error uses `error`. Light/dark settings checked. Dark dialog renders show PosDialog's `isSystemInDarkTheme` surface (system light under Paparazzi) with dark-theme content colors — a render artifact shared by existing PosDialogs, not exercised on device. |
| Motion | Nested options use the section's `AnimatedVisibility` pattern; static renders only. |
| Micro-interaction | `SettingsSwitchRow` (48 dp, toggleable); dialog buttons debounced; outside tap does not dismiss the Debit prompt. |
| Responsive | 42 renders: p320, p360, l640, t1024, p360 dark, t1024 dark, p320 font scale 1.5 × settings off / invalid rate / custom rate + POS confirmation / terminal rate (Cloud) / Debit prompt / Additional Amounts. No clipping after fixes. |
| Originality | Consistent with the TapLink settings and dialog composition. |
## Evidence
The [fixture](demo-ui-surcharge-rate-review-20261111/fixtures/SurchargeRateVisualTest.kt) is retained. Temporary Paparazzi changes were restored; screenshots deleted. Exact checks are in [validation.txt](demo-ui-surcharge-rate-review-20261111/validation.txt).
Device follow-up (not performed): Sale with custom and terminal rate on Tapro (surcharge on terminal, result total); Debit card with POS confirmation on/off — Remove, Cancel, terminal answer first, 60 s timeout; Cloud payload.
