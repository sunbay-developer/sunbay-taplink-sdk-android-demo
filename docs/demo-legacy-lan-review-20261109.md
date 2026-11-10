# Legacy LAN connection status correction

Date: 2026-11-09 · Standard: [taplinkdemoui v1.8](taplinkdemoui.md)

## Evidence and root cause

On PP26D64L10001, the installed Demo is 1.0.14 and its APK contains SDK 1.1.1 (code 19, debug). The maintainer confirmed peer Tapro 1.0.5. Device logs show successful LAN callbacks with `deviceId=unknown`, followed by global `CONNECTED`; the Settings UI tree simultaneously showed `Disconnected` for the connected address.

The settings row relied exclusively on `TerminalDirectory.terminalAt()`. Unknown identity is deliberately excluded from the verified-SN mapping, so a functioning legacy link had no matching entry. The SDK's approved connected-terminal source explicitly retains legacy connections while omitting peers that do not return supported device information.

## Change

- Capture the actual LAN endpoint from the successful connection configuration in `ConnectionState.Connected`.
- Resolve settings status from the verified snapshot first, then the currently connected matching endpoint. Preserve newer terminal recovery/availability states; compare both address and port; do not derive a connection from edited fields, other transports or disconnected/error states.
- Show an unlisted active LAN endpoint in Connected devices, without fabricating a terminal SN, readiness or Internet state. Keep SDK transaction routing and registry contents unchanged.
- Skip an already-connected legacy endpoint during Connect all. Use the public disconnect-all operation for unidentified peers, with the explicit UI label `Disconnect all`. Verified peers keep terminal-specific disconnect. Advance the connection generation before manual disconnect so late callbacks cannot restore the closed connection; refresh the directory afterward.
- Retain readable, read-only connected address fields. Stack IP and port below 400 dp adjusted for font scale; keep the port intact when the device address wraps.

The shared implementation is compiled by both app-compose and app-saf. The separately observed SAF subscription retry/302 issue remains in the SDK compatibility follow-up; subscription timing and SAF result handling are unchanged by this fix.

## Regression and rendering

Six local regressions cover empty snapshots with unknown identity, exact IP/port matching, edited or superseded addresses, disconnected/error/connecting states, other transports, authoritative modern recovery states and mixed legacy/registered devices. Against the previous snapshot-only resolver, five tests failed with assertion errors and the existing verified-terminal case passed. The fixed resolver passed the new suite together with the existing directory regressions.

Paparazzi 2.0.0-alpha02 rendered the real `LanAddressListContent` and `ConnectedDevicesContent` in 16 configurations: legacy-only and mixed devices at 320 × 640, 360 × 800, 640 × 360 and 1024 × 720 dp; dark theme and font scale 1.5; plus bottom-of-scroll coverage for short landscape and large-font portrait.

The first render pass exposed crowded address inputs and a port split between lines at font scale 1.5. The final pass verified stacked readable fields, intact port wrapping, connected labels, explicit disconnect scope and access to the lower device card. Typography, whitespace, hierarchy, shared SUNMI colors and responsive layout were reviewed in the renders. Source review confirmed standard Material feedback, existing outer scrolling, unchanged SDK snapshot semantics and descriptive accessibility labels on icon actions. The device row continues the shared TapLink visual composition.

The [fixture](demo-legacy-lan-review-20261109/fixtures/LegacyLanVisualTest.kt) is retained as rendering evidence. Temporary Gradle changes were restored before normal build checks; generated screenshots/contact sheets and Paparazzi reports were deleted after inspection. Exact checks are in [validation.txt](demo-legacy-lan-review-20261109/validation.txt).

Device follow-up: install the rebuilt APK and verify connect/disconnect/reconnect against the original Tapro 1.0.5 endpoint and a modern terminal. No APK was installed and no terminal operation or payment was triggered during this code fix.
