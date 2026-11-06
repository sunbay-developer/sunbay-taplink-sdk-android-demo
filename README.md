# Taplink SDK Android Demo

Android demo project for integrating SUNBAY Taplink payment capabilities in POS apps.  
This repository includes both a modern Jetpack Compose demo app and a legacy XML/Activity demo app, sharing one payment service module.

[![Platform](https://img.shields.io/badge/Platform-Android-green.svg)](https://developer.android.com)
[![Language](https://img.shields.io/badge/Language-Kotlin-blue.svg)](https://kotlinlang.org)
[![MinSDK](https://img.shields.io/badge/minSdk-25-brightgreen.svg)](https://developer.android.com/about/versions/android-7.1)

## Overview

This project demonstrates how to:

- Initialize Taplink SDK with merchant credentials
- Connect to Tapro through multiple connection modes
- Execute common payment transactions end-to-end
- Query and manage transaction lifecycle states
- Build a POS-style UI with reusable payment logic

## Modules

- `app-compose`: Main demo app (Jetpack Compose + Material 3)
- `app`: Legacy demo app (XML layouts + Activity-based UI)
- `lib_service`: Shared payment abstraction and Taplink SDK integration

The root `settings.gradle.kts` includes all three modules.

## Key Features

- Connection modes:
  - `APP_TO_APP`
  - `CABLE` (AUTO / USB_AOA / USB_VSP / RS232 via SDK path)
  - `LAN`
  - `CLOUD` ([Compose Cloud API examples and merchant terminals v2](docs/cloud-api.md))
- Transaction APIs:
  - SALE
  - AUTH
  - FORCED_AUTH
  - REFUND
  - VOID
  - POST_AUTH
  - INCREMENTAL_AUTH
  - TIP_ADJUST
  - QUERY (by request ID and by transaction ID)
  - BATCH_CLOSE
  - ABORT
- Order and transaction management:
  - Transaction history and detail pages
  - Progress callbacks and status handling
  - Retry/error handling helpers
- UI capabilities (Compose app):
  - Product grid + order summary flow
  - Additional amounts support (tip/tax/cashback/service fee)
  - Settings and connection configuration screens

## Tech Stack

- Kotlin `2.2.21`
- Android Gradle Plugin `8.13.1`
- Compile SDK `35`
- Min SDK `25`
- Java / JVM target `11`
- Jetpack Compose (in `app-compose`)
- Material Components / AndroidX

## Prerequisites

- Android Studio (recent version with AGP 8.x support)
- JDK 11+
- Android SDK 35
- A compatible SUNBAY Taplink environment (Tapro app / terminal, merchant credentials)

## Quick Start

### 1) Clone and open

```bash
git clone https://github.com/sunbay-developer/sunbay-taplink-sdk-android-demo.git
cd taplink-sdk-android-demo
```

Open the project in Android Studio and wait for Gradle sync.

### 2) Configure local SDK path

Ensure `local.properties` contains:

```properties
sdk.dir=/path/to/Android/sdk
```

### 3) Configure Taplink credentials

Use a single local secrets file for all sensitive parameters:

1. Copy template:

```properties
copy local.secrets.properties.example local.secrets.properties
```

2. Fill values in `local.secrets.properties`.
3. Do not commit this file (already ignored by `.gitignore`).

For external users, treat credentials as one unified parameter set:

- `TAPLINK_APP_ID`
- `TAPLINK_MERCHANT_ID`
- `TAPLINK_SECRET_KEY`
- `TAPLINK_CLOUD_BASE_URL`
- `TAPLINK_CLOUD_API_KEY`
- `TAPLINK_CLOUD_APP_ID`
- `TAPLINK_WEBHOOK_KEY` (if enabled in your integration)

Template file:

- `local.secrets.properties.example`

For real parameters, contact SUNBAY/Taplink support and request credential issuance for your merchant account.

> Note: the current demo implementation keeps internal UAT/PROD key groups to support our testing workflow.  
> You do not need to manage environment splitting manually; just fill the template values as instructed.

Non-sensitive static config is still kept in:

- `app-compose/src/main/res/values/config.xml` (Compose app)
- `app/src/main/res/values/config.xml` (legacy app)

At minimum, verify:

- `taplink_app_id`
- `taplink_merchant_id`
- `taplink_secret_key`
- default connection mode and network/cloud settings as needed

> Security note: Do not commit production secrets to source control.

### 4) Build and install

Build all modules:

```bash
./gradlew build
```

Install Compose debug app:

```bash
./gradlew :app-compose:installDebug
```

Install legacy debug app:

```bash
./gradlew :app:installDebug
```

## Running the Demo

1. Install and prepare Tapro / payment terminal environment.
2. Launch either app:
   - Compose: package `com.sunmi.taplink.demo`
   - Legacy: package `com.sunmi.tapro.taplink.demo`
3. Configure connection mode in app settings.
4. Create an order and start a transaction.
5. Check progress and final transaction records.

## Project Structure

```text
taplink-sdk-android-demo/
├── app/                  # Legacy XML + Activity demo app
├── app-compose/          # Main Compose demo app
├── lib_service/          # Shared payment/service integration module
├── doc/                  # Test knowledge base and templates
├── sunbay-taplink-sdk-android-1.0.3-release.aar
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

## Orders controls

The Orders list keeps connection mode, cloud sync and quick filters in one list-pane
toolbar. In landscape master-detail mode, the toolbar stays above the left list;
the detail pane uses the full available height. Narrow panes use labelled tooltips
on sync/filter/next-page icons, while wider panes show the Sync Cloud button text.
The mode menu marks its selected option, and a selected batch has a separate removable chip.

Cloud sync filters open in a scrollable dialog. Cancel keeps the existing query;
Apply & sync applies the edited filters and refreshes cloud orders. Applying an
unchanged request keeps the default rolling recent-time window.

## Architecture Diagram

```mermaid
flowchart TB
    subgraph UI["UI Layer"]
        APP_COMPOSE["app-compose<br/>Jetpack Compose app"]
        APP_LEGACY["app<br/>Legacy XML/Activity app"]
    end

    subgraph SERVICE["Shared Service Layer"]
        LIB_SERVICE["lib_service<br/>PaymentService / TaplinkPaymentService<br/>CloudPaymentService"]
    end

    subgraph INTEGRATION["Integration Layer"]
        TAPLINK_SDK["Taplink SDK AAR"]
    end

    subgraph RUNTIME["Runtime Targets"]
        TAPRO["Tapro App / Terminal"]
        CLOUD["Taplink Cloud API"]
    end

    APP_COMPOSE --> LIB_SERVICE
    APP_LEGACY --> LIB_SERVICE
    LIB_SERVICE --> TAPLINK_SDK
    TAPLINK_SDK --> TAPRO
    LIB_SERVICE --> CLOUD
```

## Unified Connection Sequence

```mermaid
sequenceDiagram
    autonumber
    participant UI as Demo App UI
    participant SVC as lib_service
    participant SDK as Taplink SDK
    participant TAPRO as Tapro App/Terminal

    UI->>SVC: Select mode + submit connect config
    SVC->>SDK: connect(connectionConfig)

    alt APP_TO_APP mode
        SDK->>TAPRO: Android Intent / IPC handshake
        TAPRO-->>SDK: Device info + ready state
    else LAN mode
        SDK->>TAPRO: Open TCP/TLS channel (IP:Port)
        TAPRO-->>SDK: Session established
    else CABLE mode
        SDK->>TAPRO: Probe cable protocol (AUTO/USB_AOA/USB_VSP/RS232)
        TAPRO-->>SDK: USB/Serial link ready
    end

    SDK-->>SVC: onConnected(deviceId, version)
    SVC-->>UI: Update connection status = Connected

    UI->>SVC: Execute transaction (SALE/AUTH/...)
    SVC->>SDK: Submit payment request
    SDK->>TAPRO: Process payment
    TAPRO-->>SDK: Progress events + final result
    SDK-->>SVC: onProgress / onSuccess / onFailure
    Note right of SDK: onSuccess = terminal processed result (check isSuccess/isFailed)
    Note right of SDK: onFailure = communication error only
    SVC-->>UI: Render progress and final outcome
```

## Service Layer Notes

`lib_service` provides:

- `PaymentService` interface for app-level decoupling
- `TaplinkPaymentService` for SDK-backed local mode operations
- Cloud-related classes:
  - `CloudHttpClient`
  - `CloudPaymentService`
  - `CloudResponseMapper`
- Shared models and status helpers (`PaymentResult`, amount/card/batch metadata)

This design allows both UI apps to reuse the same payment workflow logic.

## Secondary Display

`app-compose` renders an advertisement carousel, the live order list and a
customer-facing tip selection on a USB secondary display using Android
`Presentation`. Secondary-display rendering is owned entirely by the integrator
app, not by the TapLink protocol — see
[docs/secondary-display.md](docs/secondary-display.md) for the required
`DisplayManager` wait sequence, Compose-inside-`Presentation` setup and
lifecycle rules.

For local connections, open **Settings → Tip → Allow tip adjustment on Sale** in
`app-compose` or `app-saf`. In the legacy `app`, use **Connection → Tip → Allow tip adjustment on Sale**.
It defaults to off and is saved immediately for the next Sale. Both ordinary and SAF
Sale requests send the saved boolean in `tipConfig.allowTipAdjustment`. The switch
works independently of tip collection, including when `amount.tipAmount` is already
set. Collection options continue to require an absent `tipAmount`.

## Error Handling

## UI design standard

Both Compose apps follow [taplinkdemoui](docs/taplinkdemoui.md): SUNMI orange, the original TapLink logo, shared theme tokens, accessible actions and eight-dimension visual review. See the [layout simplification review](docs/demo-ui-layout-review-20261106.md) for the latest render coverage and verification, and the [SAF UI review](docs/app-saf-ui-review-20261106.md) for the earlier visual baseline.
- [Portrait / landscape interaction flows](docs/demo-interaction-flow.md) · [UI flow review](docs/demo-ui-flow-review-20261106.md)

## Restaurant SAF demo

The standalone `app-saf` application demonstrates a US restaurant check from
order entry through Store-and-Forward reconciliation. Build it with:

```bash
./gradlew :app-saf:assembleDebug
```

The restaurant flow is split into focused screens instead of exposing every
operation at once:

1. **Order entry**: menu search and categories, visual product cards,
   quantities, and a current cart with explicit item removal. The home page
   intentionally omits table and dining-mode inputs.
2. **Review and pay**: itemized check, manually entered sales-tax amount,
   terminal status, terminal-side tip selection, and SALE routing.
3. **Recent checks**: persisted non-sensitive payment references and their
   latest reconciled status.

Order entry follows the main Compose demo's menu-and-cart model. It uses a
menu/cart split layout on landscape tablets. Portrait
devices use a menu grid with a fixed cart bar that opens a dedicated cart
bottom sheet. Both carts support increment, decrement, and direct deletion.
The review page also switches between side-by-side and stacked layouts.
Connection and selected SAF routing are compact icon states in the top app bar
rather than separate diagnostic cards.

While payment is active, a dedicated progress screen shows the amount, order
reference, and the current terminal instruction (card, PIN, processing,
signature, card removal, or printing). It uses an indeterminate indicator;
only the original payment result completes the screen. Cancel requires
confirmation and follows the terminal's `cancelable` flag when supplied.
Abort acknowledgement keeps the original payment active until its result
arrives; the operator can query that same request on its original terminal.
The terminal reference is retained with the order across app restarts.

The payment review screen provides three SALE routing options:

- **Auto** (default): does not set `safMode`. The target Tapro deployment is
  expected to try online processing first and use SAF when online processing is
  unavailable. The demo does not detect a network failure and resubmit the
  transaction.
- **Online only**: sends `ONLINE_ONLY`.
- **Offline only**: sends `OFFLINE_ONLY` and requires terminal offline mode to
  be enabled.

If Tapro invokes `onOfflineAcceptanceRequired`, the demo shows the amount,
remaining decision window, and the merchant risk statement. It calls
`accept()` or `reject()` only after the operator chooses; expiration rejects
the request. The tip is collected by Tapro through `tipConfig`, so the demo
does not send `tipAmount` at the same time.

The **SAF Queue** screen is a thin wrapper around the public `TaplinkClient`
SAF API and is intended for manual verification against a connected Tapro
terminal:

- Terminal state: `getOfflineMode`, `setOfflineMode`, and
  `getConnectedTerminals` with `networkStatus` (`ONLINE`, `OFFLINE`, `UNKNOWN`).
- Configuration: `getSafConfig` / `saveSafConfig` (the UI shows USD and converts
  to positive integer smallest currency units on submission).
- Upload policy: `getSafUploadMode` / `setSafUploadMode` (`AUTO` or `MANUAL`).
- Records: paged `SafPendingItem` summaries, backend `PaymentResult` history,
  and single-record upload. History accepts one optional `transactionStatus`
  filter (`SUCCESS`, `FAILED`, or `PROCESSING`). Every row shows the actual
  transaction status, SAF marker, result code, and masked details.
- Local void: only a returned `safStatus=VOIDED` confirms a local void.
  Query the original request ID to read the retained record before cleanup.
- Batch compensation: start an upload task with a unique operation ID and query
  it by either upload-task ID or operation ID. `finalCount` includes successful
  and declined results; `errors` identifies upload operation failures by original
  request ID. The task view displays both collections separately.
- Push notifications: register/unregister `onFinalResult(PaymentResult)` for the
  application lifecycle. A single upload also receives its own result callback.
  Both paths use the same status and minor-unit conversion rules.
- Batch close: use the existing SDK operation. Tapro clears voided records before
  eligible settlement; cleanup failure does not block settlement. The SDK exposes
  no separate cleanup call. A 317 recovery keeps the original batch ID and terminal.
  Recent Checks submits directly to Tapro, without a Demo SAF-count precheck.
  The response dialog shows the request ID, terminal, returned codes/message/status
  and any 317 pending summary. Upload is optional after 317. A completed upload
  with zero pending records and zero operation errors permits one retry using the
  same batch ID and terminal; connection changes stop that automatic recovery.

The Restaurant Demo currently requires an active connection before enabling Pay
and Batch Close. At SDK level, a new unsent request may first connect using its
saved route/configuration; a verified route also checks the original terminal SN.
An established recovery in progress rejects new transactions, and a payment that
was already sent is not replayed. See the [local verification record](docs/saf-pos-progress-batch-review-20261105.md)
for the tested scenarios and device acceptance checklist.

Restaurant order metadata and request identifiers are stored locally without
cardholder data so an operator can reconcile after an app restart. The terminal
SAF list and transaction query remain authoritative. Local acceptance is shown
as **Accepted offline** (`LOCALLY_ACCEPTED`, a Demo display state). The SDK's
`transactionStatus` stays null when the interface supplies no value. `safStatus`
is `APPROVED` for local acceptance or `VOIDED` for confirmed local void; a later
`SUCCESS` or `FAILED` transaction status determines the final outcome. Backend
results may omit the SAF marker. The Demo preserves those returned fields and
updates the locally known transaction by its original ID.

After a final notification, Recent Checks, transaction rows and details show
**Approved online** for `SUCCESS` or **Declined** for `FAILED`. The active SAF
badge and offline icon are hidden for those final outcomes, while the raw SDK
fields remain available in the cached response/notification diagnostics.
Late pending snapshots keep the confirmed outcome. Final amounts and references
take priority over an earlier query snapshot; original-query card metadata is retained.

Turning Offline mode off stops new offline acceptance. Existing records can still
be queried, uploaded, and voided, and the final-result listener remains active.
Tapro removes the local transaction after a definitive upload success or failure;
unknown outcomes stay pending for query. The Demo retains its own order history.
History comes from the backend, while the pending list comes from the terminal.

The app never displays PAN, ARQC, or encrypted card data. A communication
failure leaves the check in **Status unknown — query required**. In particular,
query a timed-out transaction before deciding whether to create another payment
attempt; never automatically resubmit the original SALE.

Raw SDK logs use smallest-currency units, but `PaymentService` normalizes
`PaymentResult` and Query amounts to USD before returning them to the app. The
SAF list API continues to return smallest-currency units. The app converts at
these boundaries so raw SDK values `orderAmount=2190` and `tipAmount=548`
render as **Order $21.90** and **Tip $5.48**. If a locally accepted result
temporarily reports `transAmount=0`, the UI derives **Transaction total
$27.38** from the available amount components instead of displaying `$0.00`.
Positive transaction totals returned by Query remain authoritative.

Payment Result is also the single transaction-detail destination for Recent
Checks and SAF pending/history lists. It uses a receipt-style hierarchy with
status and total first, followed by amount breakdown, order data, payment
method, transaction references, and the applicable query, upload, void, or
refund actions. Batch close is a list-level end-of-day action and appears only
in the SAF Transaction History section, never on an individual transaction.

Manual terminal verification should cover:

1. Auto mode online approval and Auto mode offline fallback on the target Tapro
   version.
2. `ONLINE_ONLY` failure when online processing is unavailable.
3. `OFFLINE_ONLY` local acceptance, upload, and final approval or decline.
4. App restart followed by query/queue reconciliation.
5. Single upload, upload-all task progress, receive-unknown handling, pending
   void, approved void/refund, and error `317` blocking batch close.

When `result.isFailed()`, inspect `result.code` and `result.message` for detailed error analysis:

```kotlin
override fun onSuccess(result: PaymentResult) {
    when {
        result.isSuccess() -> handleSuccess(result)
        result.isFailed() -> {
            // result.code    → SDK standard error code (e.g. "307", "310")
            // result.message → Detailed error from Tapro (e.g. "K004: Insufficient funds (051)")
            Log.e(TAG, "Failed: code=${result.code}, message=${result.message}")
        }
    }
}
```

> `onFailure` is only called for communication/technical errors (connection lost, send failed, etc.), not for transaction declines.

## Troubleshooting

- Gradle sync fails:
  - Check JDK is 11+
  - Confirm Android SDK path in `local.properties`
- Connection errors:
  - Verify selected mode and corresponding environment (same device / cable / LAN / cloud endpoint)
  - Confirm Tapro availability and credential correctness
- Transaction remains processing:
  - Use query APIs to poll status before retrying
  - Avoid duplicate request IDs unless retry rules allow it

## License

Commercial software.  
Copyright © SUNMI / SUNBAY.

## SAF integration build (2026-11-05)

This checkout uses the maintainer-supplied local SDK AAR at
`lib_taplink_sdk/lib_taplink_sdk-debug.aar`, exported by the `:lib_taplink_sdk`
wrapper through `:lib_service`. The version catalog's `1.1.1-SNAPSHOT` entry is
not the dependency selected by this wrapper. Replace the AAR only with the
maintainer's matching build. SAF requires Tapro v1.0.6 or later on the payment terminal.

The integration reference is the paired [English SAF guide](../sunbay-open-docs/src/content/en/sdk/client-side/android/android-saf.mdx)
and [Chinese SAF guide](../sunbay-open-docs/src/content/zh/sdk/client-side/android/android-saf.mdx).
Errors keep a readable `message`; use structured request/terminal/task identifiers
for recovery, and `safPendingSummary` for batch-close error 317. Query an unknown
original transaction on the same terminal before deciding whether to retry.

Local verification commands:

```bash
./gradlew --offline :lib_service:testDebugUnitTest :app-compose:testDebugUnitTest :app-saf:testDebugUnitTest
./gradlew --offline :app:assembleDebug :app-compose:assembleDebug :app-saf:assembleDebug
```

These commands validate local model/consumer behavior and Android builds. Run the
manual terminal scenarios above with the matching Tapro build before release.
