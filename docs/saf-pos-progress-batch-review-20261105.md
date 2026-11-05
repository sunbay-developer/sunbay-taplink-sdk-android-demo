# SAF Demo 支付进度、Abort 与批结复核 — 2026-11-05

## 基线与范围

- Demo：`38b1c05` 起；支付进度与 Abort 阶段提交 `0001e13`。
- SDK：`00943f5`，本次 `no_change`；读取既有重连路径并运行针对性回归。
- Tapro：`94dbba6c6`，本次 `no_change`；读取 SAF 批结准入、清理及网关提交路径并运行回归。
- 契约：共享 SAF v1.6、SDK SAF v1.6、Tapro SAF SCR v3.3。保持已签核的状态、Query、上传和清理规则。
- Demo 继续使用维护者提供的 `lib_taplink_sdk-debug.aar`，SHA-256：
  `52f8b0ad77cb68eae414ac809dac278bc01390454e5accaebff28cf587e49436`。

## 支付交互

支付发起后展示独立进度页：大号金额、订单号、阶段图标、明确操作提示和取消入口。
阶段来自真实终端事件，覆盖读卡、PIN、签名、处理中、移卡、打印及等待最终结果。
进度使用不定长加载指示；进度事件 `COMPLETED` 仍等待原 SALE 结果回调。
未取得终端最终金额前标注 Total before tip；离线受理确认提供金额后展示 Payment amount。

终端提供 `cancelable` 时以该标志决定取消入口；旧事件按允许取消的交互阶段展示。
取消需确认，通过公开 Abort API 携带原交易请求 ID 和原终端发送。
Abort 确认只更新取消请求的受理状态；SALE 原结果确定最终交易结果。
取消失败或等待原结果时可查询原单，查询同样保持原终端和原请求 ID。
原终端随订单持久化，通信异常进入订单详情、切换默认终端或重启后仍可定位原单。

## 批结交互及恢复

Recent Checks 中的 Batch close 直接调用既有 SDK 批结接口，不在 Demo 按 SAF 数量预拦截。
Tapro 返回 317 后显示原始响应码、消息、Pending 笔数/金额、接收未知笔数、原请求 ID 和终端。
选择 Keep pending 后保留 317 证据；选择 Upload & Continue 后才启动上传任务。
上传错误显示在恢复提示中，保留此前批结响应，便于区分两次操作的结果。

上传、任务查询与批结重试使用发起时绑定的终端服务。任务结束且 Pending 和操作错误均为零时，
仅重试一次原批结请求 ID。批结成功/失败/处理中按接口实际字段显示，分别保留
`code/message` 与 `transactionStatus/transactionResultCode/transactionResultMsg`。

恢复上下文同时核对操作代次、连接代次、连接状态和原终端 SN。
原终端断开、切换到另一个在线终端或 ViewModel 清理后，旧恢复失效，迟到结果不会再发起批结。
已经发出的批结请求继续接受其原回调。新操作或原结果完成后旧回调失效。

## Tapro 的实际批结规则

| 本地 SAF 场景 | 预期行为 | 本地验证 |
| --- | --- | --- |
| 等待 EMV 收尾、已保存、上传中、接收未知或上传失败 | 阻断批结，返回 317 与真实汇总；不调用网关批结 | 状态集合、准入策略、Repository 和半集成响应测试通过 |
| 无待处理 SAF，包括已上传取得最终结果后 | 允许批结；先调用撤销记录清理，再调用网关 | 准入策略、Repository 与入口测试通过 |
| 仅有带撤销原因的 ABANDONED/对外 VOIDED 记录 | 不计入 Pending；批结前清理这些记录 | 状态集合及清理路径测试通过 |
| 清理成功、零条或存储失败 | 均继续一次网关批结请求 | Repository 测试通过 |
| 清理失败且网关返回 B12 | 保留网关错误 B12 与原消息 | Repository 测试通过 |
| SAF 状态查询失败 | 返回状态不可用错误，停止网关提交 | Component/策略/Repository 测试通过 |

涉及实现：Tapro 的 `SafBatchSettlementStatusPolicy`、`SafTransactionDao.getBatchSettlementSummary`、
`SafComponentServiceImpl.getBatchSettlementDecision`、`BatchRepositoryImpl.batchClose`。
SDK 不新增撤销记录清理 API。

## SDK 断线后发送新请求

`PaymentManager.executeAdmittedRequest` 在空闲且未连接时进入 `autoConnectAndExecute`。
存在已验证路由时，先尝试该路由并核对终端 SN；旧连接路径使用已保存/默认连接配置。
连接成功后才发送尚未发送的新交易；连接失败返回错误。
连接进行中仅保留一笔待发送请求；已有请求恢复进行中会拒绝新交易，避免插入另一笔支付。
已发送支付保留原回调及原交易身份，不自动重放。

Restaurant Demo 当前在 Pay 按钮和 ViewModel 中要求已连接，Batch close 也要求已连接。
因此在 Demo 显示断开时会先被界面/业务入口拦截，SDK 的新交易预连接路径尚未被调用。
本次保持该入口策略，未修改 SDK 重连语义。

## 验证记录

Demo：81 项 JVM 测试通过（`lib_service` 33、`app-compose` 19、`app-saf` 29），
失败/错误/跳过均为零；Compose 与 SAF 两个 Debug APK 构建通过。
覆盖阶段提示、取消标志与过期事件、Abort 后等待原结果、原终端持久化、
317 原始响应保留、请求受理但交易失败的显示，以及断线/切换终端后恢复失效。

```shell
./gradlew --offline :lib_service:testDebugUnitTest :app-compose:testDebugUnitTest :app-saf:testDebugUnitTest :app-compose:assembleDebug :app-saf:assembleDebug
```

Tapro：35 项相关测试通过（`comm` 5、`biz_batch` 14、`biz_taplink` 1、`biz_saf` 15），
失败/错误/跳过均为零。

```shell
./gradlew --offline :comm:testStandaloneUatDebugUnitTest --tests '*SafBatchSettlementPolicyTest' :biz_batch:testStandaloneUatDebugUnitTest --tests '*Batch*Saf*Test' :biz_taplink:testStandaloneUatDebugUnitTest --tests '*SafBatchBlockResponseTest'
./gradlew --offline :biz_saf:testStandaloneUatDebugUnitTest --tests '*SafBatchSettlementStatusPolicyTest' --tests '*SafComponentServiceImplTest'
```

SDK：4 项 `PublicCrossModeIntegrationTest` 回归通过：

- `offlineKnownTerminalMakesOneQuickAttemptWithoutSendingPayment`
- `alreadyCompletedRecoveryLeavesTerminalOfflineAndAllowsExplicitOriginalQuery`
- `originalAppResultSurvivesRecoveryAndDuplicateDoesNotCompleteNextPayment`
- `subScreenRequiresPlayerBeforeQuickPaymentAndResumedResult`

只读复核发现的普通断开和 A 断开但 B 在线两条恢复隔离问题均已修复；最终复核无剩余阻断项。
`git diff --check` 通过。日志位于 `/tmp/saf-demo-pos-ui-20261105/`。

## 待真机验收

本次未执行真机支付、真实网关批结或 UI 截图验收。进度页包含 360×640 与 800×480 Preview，
已参与编译，视觉结果仍需设备核对。

1. 竖屏/横屏完成读卡→PIN→处理→移卡→结果；金额与提示清晰，Cancel 状态与终端同步。
2. 可取消时确认 Abort；原 SALE 返回取消前持续等待；终端拒绝取消时保留原交易并可 Query。
3. Abort 回调与 SALE 最终结果交错到达；迟到回调不覆盖最终结果。
4. SAF Pending 存在时从 Demo 直接 Batch close，核对 Tapro 317 和汇总；Keep pending 保留结果证据。
5. 317 后完成上传，再用同一批结请求 ID 批结一次；核对实际批次汇总与打印选择。
6. 本地仅 VOIDED 记录时批结；核对 Tapro 清理后发起批结。注入清理失败时仍发起批结。
7. 上传中断开 A、A 断开但 B 在线、切换连接或关闭页面持有的 ViewModel；旧回调不自动重试批结。
8. 原单未知后切换默认终端/重启 Demo，在详情 Query；核对使用原终端与原请求 ID。

## English summary

The SAF Restaurant Demo now has a focused payment progress screen and confirmed abort handling.
Abort acknowledgement waits for the original SALE result; queries retain the original terminal and request ID.
Batch close is sent directly to Tapro, with raw response fields and the 317 pending summary displayed.
Optional upload recovery uses the original terminal and retries the same batch ID once, stopping on disconnection,
terminal changes or disposal. Local tests passed: Demo 81, Tapro 35, SDK 4; both affected Demo APKs assembled.
Device UI, payment and real settlement acceptance remain pending.
