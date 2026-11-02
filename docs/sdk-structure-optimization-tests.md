# Verify the Compose Demo with the multi-terminal SDK

Use the ordinary Connection, checkout and transaction-history screens on `feature/sdk-multi-terminal`. `legacy/sdk-1.1.0` retains the old Demo for compatibility checks.

| Flow | Device acceptance |
|---|---|
| Connect | In Settings → Connection, connect to LAN terminal A, then B using the normal address/port fields. Both should appear in **Connected devices**, in SDK list order, with their SN, state, availability and transport. Connecting or changing the connection mode should not disconnect A. Applying new SDK credentials explicitly reinitializes the SDK. |
| Checkout | With A first and B second, start a new checkout. A is the default. Choose B and pay; verify only B receives the request and the normal history entry contains B's SN. Repeat in portrait and landscape; include split payments. |
| Original transaction | After paying on B, choose A for the next order. Query, abort an in-flight payment, or refund the original order through its normal screen. Verify each goes to B with the original reference. After a 306, query the original transaction before deciding whether to retry. |
| Disconnect | Disconnect A from its device row. B stays usable. **Disconnect all** releases all local SDK connections. No test payment is required to inspect or manage connections. |
| Legacy and Cloud | With an empty SDK terminal registry, run a single-terminal App-to-App/Cable/legacy LAN checkout without an explicit SN. Cloud uses its existing HTTP flow. Separately test the SDK 1.1.0 Demo against the new Tapro. |

Local tests exercise public SDK request construction and capture SDK calls with test doubles: overlapping connection callbacks, two connections without a disconnect, checkout routing and cents, original query/abort, AUTH, forced AUTH, referenced and standalone refund, void, post-auth, incremental auth, tip adjustment, batch close and per-device/global disconnect. A directory test covers default selection, explicit choice, a new checkout and a late list response after disconnect.

Build with an SDK artifact containing the multi-terminal APIs. Run `:app-compose:compileDebugKotlin :app:compileDebugKotlin :lib_service:testDebugUnitTest :app-compose:testDebugUnitTest`. Validation against SDK source class JARs covers compilation and local tests. Installing the APK, exercising two physical terminals, confirming payment results and receipt printing require the matching AAR and devices.
