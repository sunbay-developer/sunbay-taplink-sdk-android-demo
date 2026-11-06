# SAF documentation and Demo follow-up review — 2026-11-05

## Baseline

- Shared SAF contract v1.6; SDK active SAF contract v1.6 and Tapro SCR-SAF-CONTRACT-RESTART-001 v3.3.
- Demo baseline: `a88df60`; SDK: `b97729b` (production `ed88a4a`); Tapro: `7f9eeb966` (production `5f01ec618`).
- Maintainer-provided `lib_taplink_sdk-debug.aar`, SHA-256 `52f8b0ad77cb68eae414ac809dac278bc01390454e5accaebff28cf587e49436`.

## Corrections

- Original query consumes authoritative FAILED even when both SAF provenance and gateway transaction ID are absent. A request error without a transaction state preserves the original record. Result messages use the transaction result code/message when present.
- Open transaction details observe repository updates from final notifications and re-read the record before local SAF upload/void.
- Restaurant history populates both repositories. Original queries retain backend results with no SAF marker. Local VOIDED queries display the confirmed void. Ordinary cancellation statuses remain CANCELLED.
- Stale pending pages and local query snapshots preserve confirmed restaurant outcomes. Details read the merged cache, and cached VOIDED entries resist old pending snapshots.
- Starting or querying a task invalidates old polls. Terminal task results stop polling. Query uses one task identifier; a supplied task ID takes priority over operation ID.
- Upload task polling and 317 recovery keep their captured service. Connection-generation changes stop later sends and clear loading. Disposal invalidates callbacks permanently; completed recovery retries only once with the original batch ID and terminal.

## Verified contract points

- SDK `safStatus` remains APPROVED / VOIDED / absent; transactionStatus comes from the interface. Demo presentation states do not write invented SDK values.
- Final success and decline both count as upload completion. Per-original task errors remain visible.
- Batch close continues through the existing SDK API. Tapro performs voided-record cleanup before eligible gateway settlement; cleanup failure continues settlement. Demo exposes no separate cleanup API.
- Existing readable error message handling remains intact.

## Local verification

```shell
./gradlew --offline :lib_service:testDebugUnitTest :app-compose:testDebugUnitTest :app-saf:testDebugUnitTest :app:assembleDebug :app-compose:assembleDebug :app-saf:assembleDebug
```

72 JVM tests passed (lib_service 32, app-compose 19, app-saf 21), zero failures/errors/skips. All three Debug APKs assembled against the provided AAR. Tests cover state mapping, persistence/action eligibility, confirmed-state merge and callback-generation cancellation. Read-only peer review checked the affected call sites. Logs: `/tmp/saf-doc-demo-review-20261105/`.

Device checks remain: AUTO final notification while details are open; original-ID query after local deletion; local VOID followed by query; mixed upload outcomes; 317 recovery across disconnect/reconnect; real batch cleanup failure. No device transaction, publication or push was performed.

## Follow-up: final notification status display

A reported `SAF_FINAL_RESULT` had already updated the transaction cache to `SUCCESS`,
while the UI still rendered the raw `SAF APPROVED` badge and offline icon. Detail rendering
also preferred an earlier query snapshot, and a delayed pending-list response could write
its unmerged item back into the detail state.

- Recent Checks, SAF transaction rows and details now share one status presentation rule.
  Final `SUCCESS` displays **Approved online**; final `FAILED` displays **Declined**.
  Their active SAF badges/offline icons are hidden. Raw SDK fields remain unchanged.
- Confirmed local acceptance and local VOID retain their respective SAF badges and actions.
  Explicit local acceptance takes priority over an earlier unknown/processing order state.
- Final repository snapshots supply status, amounts and references. Original-query metadata
  such as transaction type, card network and entry mode remains visible; related-operation
  metadata is kept separate from the original transaction display.
- Delayed pending lookups use the merged repository entry, preserving a known final result.
  Upload and refund/void eligibility use the same resolved status as the visible title.
- Coordinator logs explicitly name both `transactionStatus` and `safStatus`.

Validation: `:app-saf:testDebugUnitTest` passed **37 tests**, zero failures/errors/skips;
`:app-saf:assembleDebug` succeeded. Eight new cases cover final success/decline, stale pending
after restart, old query snapshots, local acceptance/void, recovered local acceptance after
an unknown callback, retained original-query metadata, and online void after SAF upload.
Log: `/tmp/saf-final-status-review-20261105.log`. Device UI replay remains pending.

中文说明：收到上传最终成功后，列表和详情显示“Approved online”，隐藏待处理 SAF 标记和离线图标；
最终失败显示“Declined”。原始接口字段保留。旧 Pending/Query 快照保留已确认结果，
本地受理与本地撤销仍使用对应 SAF 展示。37 项 JVM 测试与 Debug APK 构建通过，待真机复测。

## Follow-up: current SDK, query and upload contract — 2026-11-06

Baselines: Demo `b16b3f7`, bilingual integration docs `e8ad8e3`, Tapro `e533cbfd9`,
and SDK reconnect fix `7ec80df`. The maintainer supplied the rebuilt SDK AAR:
SHA-256 `e0c3cc1ae81339240611234b7df53e92837fbaf846c40845860a1bb1ab64eae4`.

- `APPROVED` with `PROCESSING` stays processing and offers no local upload/void action.
  Local acceptance requires a null transaction status; unknown gateway states are not displayed as accepted.
- A query with both IDs sends both IDs to the selected terminal. Request-ID-only and
  transaction-ID-only queries keep their existing paths.
- Direct upload, upload-task items and history results update the original Compose record
  without depending on a separate final notification. Restaurant start-task results also update both caches.
  Late local-acceptance/processing snapshots preserve a confirmed SAF outcome.
- Task items and operation errors remain independently visible, including
  `COMPLETED_WITH_PENDING` with `pendingCount=0`.
- Batch close first reaches Tapro. A `317` response offers upload recovery; only a completed
  task with zero pending items and zero operation errors triggers one retry using the original batch ID.
  Tapro owns voided-record cleanup; cleanup failure continues settlement.

Validation used the maintainer's new AAR: 124 JVM tests passed (43 service, 38 Compose,
43 SAF), with zero failures, errors or skips. The legacy, Compose and SAF Debug APKs built.
Compose and SAF Lint passed with zero errors (48 and 51 existing warnings respectively).
Logs: `/tmp/saf-demo-review-20261106/demo-new-aar-validation.log`.

Device setup now uses UAT on both sides. The initial development/UAT mismatch produced
`C17 Parameter error:appId` during SAF registration. After installing the UAT Tapro build,
the new Compose Demo connects over LAN, reports `CONNECTED / READY / ONLINE`, and registers
the SAF callback successfully. Manual disconnect/reconnect also succeeds. The installed SAF
Demo connects over LAN and registers the callback successfully. The SDK separately fixes synchronous reconnect completion
being overwritten by its previous state; its regression tests passed.

End-to-end payment, upload and settlement scenarios remain for device acceptance;
this review did not create transactions or submit a batch.
