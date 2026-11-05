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

## Error Handling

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
  `getTerminalOnlineStatus`.
- Configuration: `getSafConfig` / `saveSafConfig` (the UI shows USD and converts
  to positive integer smallest currency units on submission).
- Upload policy: `getSafUploadMode` / `setSafUploadMode` (`AUTO` or `MANUAL`).
- Records: paged pending list, status-filtered history, and single-record
  upload. Every row renders the resolved transaction amount from the SDK's
  masked `SafUploadResult` fields and opens the shared Payment Result page.
- Batch compensation: start an upload task with a unique operation ID and query
  it by either upload-task ID or operation ID.
- Push notifications: register/unregister the SAF result listener; uploaded and
  final-result events update the local transaction view.

Restaurant order metadata and request identifiers are stored locally without
cardholder data so an operator can reconcile after an app restart. The terminal
SAF list and transaction query remain authoritative. Local acceptance is shown
as `PROCESSING` with `offlineApproved=true`; only a later `APPROVED` result is
rendered as success. Signed SAF notifications are treated as prompts to refresh,
not as a replacement for query/task reconciliation. Current terminal-local
history may retain only Pending/Processing records, so an empty Approved or
Declined filter is not proof that no final result exists.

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
