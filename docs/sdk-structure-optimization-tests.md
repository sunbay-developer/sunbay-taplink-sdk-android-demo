# Android SDK structure optimization: Demo validation

Updated on 2026-11-02 for SDK multi-terminal production wiring. The current consumer is the maintainer-selected local AAR (`lib_taplink_sdk/lib_taplink_sdk-debug.aar`); its public `QueryRequest.setTerminalSn` API was checked before implementation. No AAR or SDK dependency configuration was replaced by this change.

## Entry point

Open **app-compose → Settings → Diagnostics → SDK request routing test**. The same section is available in portrait and landscape. Connect using the existing connection settings before running a query. Cloud mode disables the Android SDK test controls.

This section queries an existing transaction. It does not create payments, reconnect, initialize the SDK, or modify the order record. The original transaction request ID and optional SN are captured when Query is pressed. Changing the input fields later does not reroute that query.

- **Specify terminal SN off:** pass null, retaining the SDK's default-terminal behavior.
- **Specify terminal SN on:** pass the exact input, including an empty string or whitespace, so SDK validation can be tested.
- **Result/error callbacks:** count actual onSuccess/onFailure callbacks for the current run. A result with PROCESSING status remains processing; it is displayed without marking an order paid.
- **Clear view:** clears this diagnostic view and ignores callbacks from the cleared run. It does not cancel the original SDK query or payment.
- At most 12 events are displayed; full payment payloads and card details are not rendered.

## Approved Spec mapping

Behavior is derived from SDK `docs/spec/TAPLINK_CORE_CONTRACT_SPEC.md`, approved `CORE-N01-N06-20261102`, plus the maintainer's instruction to adapt app-compose to test the new SDK. This Demo adds a consumer for existing approved rules; it does not define a new SDK protocol.

| Case | Source AC | Steps / expectation |
|---|---|---|
| DEMO-QUERY-01 | N01-AC1 / N01-AC2 | Leave SN unspecified, query the original ID; preserve the existing default routing and result handling. |
| DEMO-QUERY-02 | N02-AC1 | Explicit empty/whitespace SN with a valid original ID; observe SDK 302. Do not trim it or fall back to the default terminal. |
| DEMO-QUERY-03 | N02-AC1 | Explicit unregistered SN; observe SDK 212 and no query at a different terminal. |
| DEMO-QUERY-04 | N01-AC1 | With two registered terminals, explicitly query A while B is default; only A receives it. Covered by the public SDK local two-terminal socket regression; real terminals pending. |
| DEMO-QUERY-05 | N01-AC1 | Submit A/original-ID, then edit fields; submitted target stays A/original-ID. |
| DEMO-CALLBACK-01 | Existing Demo generation rule | Clear the view/start another run; late callbacks from the old run leave the new view unchanged. |


## Existing transaction regression paths

Use the normal checkout and transaction-history screens for SALE/AUTH/REFUND/VOID/QUERY, two-copy receipts, original-result callbacks after a disconnection, and 306 original-transaction queries. These flows retain their current interfaces. The new diagnostic section does not replace transaction-history reconciliation or automatically repeat a financial request.

Tapro's two-copy receipt fix is `e89eaab40`; Tapro's SDK dependency remains unchanged. The proposed setting to skip Tapro's result page is still planned and is not exposed as an available Demo feature.

## Multi-terminal flow

Open **Settings → Diagnostics → Connected terminals** after initializing the Android SDK through the existing app settings.

1. Enter Tapro A's IP/port and press **Add terminal**; repeat for B. Each successful new-capability LAN handshake registers an independent terminal session.
2. The list comes from SDK `getConnectedTerminals`, refreshed once per second while this ViewModel is active. It shows SN, connection state, availability and mode. Refresh only reads SDK state; it sends no payment or discovery request.
3. Choose a terminal or SDK default. **Sale** sends the entered integer cents and a fresh 32-character request ID. The default SN is captured before submission so original-transaction queries retain the same terminal.
4. **Query original transaction** uses the retained SN/request ID, even after changing the selected terminal. An unresolved/processing result keeps Sale disabled until reconciliation. There is no automatic retry.
5. **Disconnect this terminal** affects only that SN. Existing application shutdown continues to disconnect all terminals.

Cloud disables this Android SDK test surface. Normal checkout interfaces remain unchanged. The test payment is a diagnostic transaction, shown in this panel; it is not added to the normal checkout order history. Keep its original request ID for reconciliation.

## Compatibility and delivery

Tapro keeps its existing SDK dependency. Legacy LAN clients negotiate no new subprotocol and retain their existing business payload/response route. Protected sessions use `taplink.lan.session.v1`; readiness, admission and original-response binding are separate from legacy handling. Existing App-to-App/Cable requests keep their current paths.

The new Demo source requires an SDK AAR containing `getConnectedTerminals`, directed disconnect and multi-terminal connection wiring. The maintainer-selected local AAR has not been replaced. Source integration validation uses the freshly compiled SDK/communication class JARs through an external Gradle init script; this proves compilation and local tests, while packaged AAR/device acceptance remains pending. Rebuild the SDK AAR and replace the Demo local AAR before a normal APK build or device run.

Pending device checks: two physical LAN terminals; payment/result/print/abort; one terminal disconnected while the other stays usable; original transaction recovery; old SDK 1.1.0 with new Tapro; App-to-App/Cable regression. No real payments or devices were operated by this change.

## Local verification

```sh
./gradlew :lib_service:testDebugUnitTest :app-compose:testDebugUnitTest :app-compose:compileDebugKotlin --no-configuration-cache
./gradlew :app-compose:assembleDebug :app:compileDebugKotlin --no-configuration-cache
```

Local unit tests cover SDK query construction, null/blank distinction, request snapshots, stale callback isolation, callback counting, and bounded history. No device/payment/backend test is run automatically. The legacy app compile checks the shared service change against its existing callers.

The 2026-11-02 source-validation command uses `-I /tmp/demo-sdk-source-validation.gradle` with the commands above, and also compiles `:app:compileDebugKotlin`. This temporary script points only to compiler class JARs; it does not package or replace an AAR. Tests additionally cover independent connection endpoints, cents/SN/request construction, original target retention and bounded history.
