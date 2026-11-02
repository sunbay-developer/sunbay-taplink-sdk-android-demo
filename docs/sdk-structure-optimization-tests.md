# Verify the Compose Demo with the multi-terminal SDK

Use the ordinary Connection, checkout and transaction-history screens on `feature/sdk-multi-terminal`. `legacy/sdk-1.1.0` retains the old Demo for compatibility checks.

| Flow | Device acceptance |
|---|---|
| Connect | In Settings → Connection, enter A in the first IP/port row and tap **Add terminal** to enter B below it. Each row starts with editable port 8443. Use Connect or Disconnect on a row, or use Connect all to attempt the configured endpoints in order. Each row binds the successful LAN endpoint to its terminal SN and displays its current state, availability and modes from getConnectedTerminals. Debug Logcat tag TaplinkConnection pairs connection requests and manual list refreshes with their responses. Automatic refresh logs only per-terminal changes and new errors. Only the foreground Connection screen polls availability. Checkout and detail selectors refresh on entry, menu open and SDK connection events. Directed disconnect logs the local SDK return; refresh the list to check the resulting state. Include an unreachable address between two valid addresses to exercise partial failure. With only the first row, Connect follows the existing single-address flow. Both should appear in **Connected devices**, in SDK list order, with their SN, state, availability and transport. Connecting or changing the connection mode should not disconnect A. Applying new SDK credentials explicitly reinitializes the SDK. |
| Checkout | With A first and B second, start a new checkout. A is the default. Choose B and pay; verify only B receives the request and the normal history entry contains B's SN. Repeat in portrait and landscape; include split payments. |
| Original transaction | After paying on B, choose A for the next order. Query, abort an in-flight payment, or refund the original order through its normal screen. Verify each goes to B with the original reference. After a 306, query the original transaction before deciding whether to retry. |
| Disconnect | Disconnect A from its device row. B stays usable. **Disconnect all** releases all local SDK connections. No test payment is required to inspect or manage connections. |
| Legacy and Cloud | With an empty SDK terminal registry, run a single-terminal App-to-App/Cable/legacy LAN checkout without an explicit SN. Cloud uses its existing HTTP flow. Separately test the SDK 1.1.0 Demo against the new Tapro. |

Local tests exercise public SDK request construction and capture SDK calls with test doubles: overlapping connection callbacks, two connections without a disconnect, checkout routing and cents, original query/abort, AUTH, forced AUTH, referenced and standalone refund, void, post-auth, incremental auth, tip adjustment, batch close and per-device/global disconnect. A directory test covers default selection, explicit choice, a new checkout and a late list response after disconnect.

Build with an SDK artifact containing the multi-terminal APIs. Run `:app-compose:compileDebugKotlin :app:compileDebugKotlin :lib_service:testDebugUnitTest :app-compose:testDebugUnitTest`. Validation against SDK source class JARs covers compilation and local tests. Installing the APK, exercising two physical terminals, confirming payment results and receipt printing require the matching AAR and devices.

## Validation record, 2026-11-02

- Baseline before validation: Demo `c4b852a`, SDK source `832ecca`, Tapro source `6591df317`.
- SDK artifact: Gradle resolved `:app-compose` debugRuntimeClasspath through `:lib_service` to the local `:lib_taplink_sdk` project. Its debug AAR SHA-256 was `dade9ad7ad77d39cd6db02a5c78cd53862fc8ec18b9c075fbc6379c0735a5b98`. The packaged TaplinkSDK class exposed both getConnectedTerminals(ConnectedTerminalsListener) and disconnect(String).
- APK build: `:app-compose:assembleDebug` succeeded with the local AAR. The Compose debug APK (1.0.14) SHA-256 was `906d06a2a38b9515f93be4a906b18684dcd0acb4f7658cf37ac30319a8e57076`. The traditional Demo also passed `:app:compileDebugKotlin`.
- Local regression using the AAR: 5 lib_service tests and 3 app-compose tests passed, with zero failures, errors or skips.
- Device preflight: ADB detected a P3H and a P3 AIR. Both installed Demo APKs differed from this build. Both installed Tapro APKs reported 0.0.9.0 and differed from the local certificationDev and standaloneDev debug APKs. Device acceptance is pending POS and terminal assignment, Host build identification and payment test setup.

### Connection-only device run

P3 AIR ran the Compose Demo. P3H ran the new standaloneProdDebug Tapro. With Host baseline 6591df317 the Host accepted CONNECT but sent the JSON response as a binary WebSocket frame. The SDK rejected it with PROTOCOL_ERROR. With Host fix 4f2516a4f the callback returned the P3H serial number before any transaction, matching the device serial. Refresh showed CONNECTED / READY / LAN. Disconnecting the device removed its row. Restarting the Demo connected to the same terminal again. The Host codec suite passed all seven tests.

The maintainer requires the new SDK and new Tapro to confirm the real terminalSn before reporting success and expose the connected device through the list API in every connection mode. Only LAN has device evidence here. The current SDK registry is populated by verified LAN control grants. On-device, Cable and Sub-Screen require separate coverage, including callback-to-list consistency. The Demo Cloud service also inherits the unsupported list implementation. Payment tests are outside this device run.

Profile device query: select a terminal in Settings → Profile, then tap Refresh Profile. A P3 AIR querying the connected P3H by its verified serial returned merchant and device information with the matching serial. Selecting B, selecting A and using the legacy overload are covered in NormalSdkFlowTest. Two-terminal device switching is pending.

From Transaction History, open an order on terminal A. The follow-up terminal defaults to the original order. Select B (or enter an unregistered test SN), then query the order. Check the actual response and confirm A's history remains intact. Select Original to query A again. Apply the same selection to referenced refunds, voids, tip adjustments, post-authorizations and incremental authorizations. Each new follow-up record stores its actual target and retains its original order references.

Device verification: on P3 AIR, an existing P3H order initially showed its original SN. Query with TEST-UNKNOWN-SN displayed “Terminal is not registered (Code: 212)”. Selecting Original restored the P3H SN.

### Non-LAN connection audit, 2026-11-02

SDK ea86734, Tapro ca142365f (includes the LAN frame fix), Demo db7f6ac. Local verification only. The Demo AAR SHA-256 was 5eaa0472f96a07a97a7f5a88b442567eee6c915eb0040f292f920dc59c9d5032. Its public API exposes getConnectedTerminals; its ConnectionConfig lacks the N04 session-control switch.

| Mode | Current production path | Local acceptance |
|---|---|---|
| On-Device | Tapro LocalTransactionImpl.getExtraInfos returns DeviceProxy.device.getSN() under deviceId. LocalServiceKernel also reports success with an empty map when the Binder metadata call throws. The SDK can deliver unknown and skips verified registration for this transport. | Real SN possible on success; mandatory identity and list/state missing. |
| Cable | Transport handshakes establish AOA, VSP or RS232 connectivity. No non-LAN signed CONNECT_RESULT from the Host carrying terminalSn and canAcceptTransaction was found. | Identity, list and availability missing. |
| Sub-Screen | The SDK opens the remote player after the VSP connection. Player success forwards the earlier deviceId. | Player readiness alone does not verify the terminal identity or register its state. |

TaplinkApiImpl registers only a verified LanClientKernel grant. List availability also reads LAN control state. Demo projects the SDK response. The approved Host and SDK N04-AC1 and SDK R7 still need a dual-end implementation and local integration cases covering callback SN, list SN, mode, availability and rejection when identity is missing.

Selected JVM suites passed: SDK 22 tests (mode configuration, protocol selection and LAN control), Host 37 (AOA probe, VSP activation, sub-screen prewarm and terminal info), Demo 9 (directory and SDK request routing). No suite exercised a real non-LAN Host identity grant flowing through the SDK callback and into the Demo list. All three acceptance rows remain open.
