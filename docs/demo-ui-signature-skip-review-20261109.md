# Signature Skip button option
Date: 2026-11-09 · Standard: [taplinkdemoui](taplinkdemoui.md) · Spec: XSPEC-SDK-TAPRO-SIGNATURE-ALLOW-SKIP-001 v1.1
## Change
- Settings → Signature adds a three-option group, "Skip button on signature screen": Terminal default, Show Skip, Hide Skip. It follows the override section and is independent of it, matching the SDK contract that `allowSkip` only controls the button.
- Hide Skip shows one helper line: "The cardholder must sign to continue. Requires Tapro 1.0.6 or later."
- The choice is persisted in `ConnectionPreferences` (`signature_skip_option`); unknown or missing values fall back to Terminal default (source review).
- `SignatureConfigBuilder` applies `setAllowSkip()` to every configuration source (host config, override). Terminal default sends `null`, so older behavior is unchanged.
- Cloud requests write `allowSkip` into the signature JSON only when it is set, as an explicit JSON boolean.
## Eight-dimension review
| Dimension | Result |
|---|---|
| Typography | Group title reuses the Tip Mode label style; option labels and helper line wrap cleanly at 320 dp and font scale 1.5. |
| Whitespace | Uses the section's existing vertical rhythm; no extra card or divider introduced. |
| Visual hierarchy | Group sits inside the signature block after override; helper text appears only for the restrictive choice. |
| Color | Shared SUNMI orange selection tokens; light/dark parity confirmed in p360 and t1024 dark renders. |
| Motion | Helper line uses the section's existing `AnimatedVisibility` expand/fade pattern; radio uses standard Material feedback. Static renders only; runtime transitions not exercised. |
| Micro-interaction | Reuses shared `SettingsRadioRow`: whole row `selectable` with `Role.RadioButton`, min 48 dp height, debounced click, one intent per tap. |
| Responsive | 28 renders across 320 × 640, 360 × 800, 640 × 360, 1024 × 720, dark and font scale 1.5; top and bottom scroll reachable, no clipping. |
| Originality | Consistent with the existing TapLink settings composition in both apps. |
## Findings
No visible defects in the declared matrix. Nit, not changed: the group remains visible when override is on with mode NONE; the spec defines it as having no effect there.
## Evidence
The [fixture](demo-ui-signature-skip-review-20261109/fixtures/SignatureSkipVisualTest.kt) is retained. Temporary Paparazzi changes were restored; generated screenshots and reports were deleted. Exact checks are in [validation.txt](demo-ui-signature-skip-review-20261109/validation.txt).
Device follow-up: verify the three options against Tapro 1.0.6+ (POS portrait, POS rotated, tablet), back key blocked when Skip is hidden, and the Cloud payload. No APK was installed and no payment was triggered.
