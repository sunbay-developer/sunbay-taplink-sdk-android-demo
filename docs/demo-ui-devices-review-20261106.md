# Connected devices UI review

Date: 2026-11-06 · Standard: [taplinkdemoui v1.7](taplinkdemoui.md)

The maintainer requested a cleaner Connected devices section in Settings. Both demos compile the shared `ConnectedDevicesSection` implementation.

## Presentation

- Replace the raw enum paragraphs and repeated text-button rows with one outlined device list, a warm SUNMI header and fine row dividers.
- Prioritize the full terminal serial in 16 sp semibold type. Put readable transport and connection-state text beneath it.
- Separate availability badges from terminal Internet status. Keep connected, ready, busy, recovering, not ready, offline and unknown meanings distinct.
- Keep Refresh in the header, per-device Disconnect at the row edge, and Disconnect all in the header overflow. The bulk action remains available for legacy connections without registered snapshots.
- Use horizontal rows in sufficiently wide panes; stack and wrap content in narrow panes or at larger font scales. Keep the existing outer Settings scroll container.

The wrapper retains the same lifecycle polling, manual-refresh flag, disconnect callbacks and directory error data. This change adds a pure presentation composable for rendering; it does not modify SDK calls or terminal selection.

## Render and repair loop

Paparazzi `2.0.0-alpha02` rendered the real shared Compose component offline. The tablet fixture uses the real `SettingsTableScreen` container with a minimal sidebar fixture; the portrait fixture provides the same outer scrolling and gutter arrangement used by Settings. Other connection configuration controls are outside this focused fixture.

Seven configurations cover 320 × 640, 360 × 800, 640 × 360 and 1024 × 720 dp, dark phone/tablet themes, and 320 dp width at font scale 1.5. Each renders empty, single-device, mixed-state and long-serial/error content: 28 configurations. Two additional bottom-of-scroll renders cover the mixed list in short landscape and large-font portrait.

The first review found insufficient emphasis on terminal identity. Serial text was increased from 14 to 16 sp, followed by another 28-render pass. The final 30 configurations were inspected, including the bottom of long content. Long serials, unknown/future strings, multiple transports and error messages wrap without truncation; shorter viewports expose the remaining content through the parent scroll.

| Dimension | Inspection |
|---|---|
| Typography | Serial, connection metadata and status have distinct emphasis; long values remain complete. |
| Whitespace | Consistent 16 dp row padding, 12 dp compact-row gaps and quiet separators replace stacked text actions. |
| Hierarchy | Identity leads; availability and Internet connectivity remain separate; maintenance actions stay at the section/row edges. |
| Color | Shared brand surface/emphasis, semantic readiness/warning colors and light/dark tokens; neutral unknown state. |
| Motion | Source review confirms standard Material feedback, stable terminal keys and no new idle/polling animation. |
| Micro-interaction | Refresh, overflow and disconnect controls have explicit accessibility descriptions and 48 dp targets. Existing callbacks and action availability are retained. |
| Responsive | Reviewed all 30 renders, with width/font-aware stacking, full wrapping and bottom-of-scroll coverage. |
| Originality | Shared TapLink/SUNMI composition: warm header, restrained status color and direct device hierarchy. |

Calculated text contrast is at least 5.15:1 for availability badges and 5.46:1 for the section header. The [contrast record](demo-ui-devices-review-20261106/contrast.txt) includes light and dark results against the actual composited surfaces.

The rendering-only Gradle plugin/source-set additions were restored before normal verification. Generated screenshots, contact sheets and Paparazzi reports are removed after inspection per the maintainer's preference. Only the [render fixture](demo-ui-devices-review-20261106/fixtures/ConnectedDevicesVisualTest.kt) and textual evidence are retained.

Exact build, regression and lint results are recorded in [validation.txt](demo-ui-devices-review-20261106/validation.txt). Device taps, TalkBack traversal and live terminal connect/disconnect operations remain for device QA.
