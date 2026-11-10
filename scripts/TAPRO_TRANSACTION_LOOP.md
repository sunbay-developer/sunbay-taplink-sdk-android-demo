# Tapro 单机交易循环

通过 adb 操作 Tapro 自身的 Sale 金额页，自动输入金额、点击 Credit、选择 20% 小费并确认 Charge。测试人员负责刷测试卡；脚本核对结果、跳过明确的收据打印询问、点击 Done 并继续下一笔。当前已验证的测试卡路径无需输入 PIN 或电子签名；遇到其他页面时保存现场供代理继续定位。

脚本与 `a2a_transaction_loop.py` 放在同一目录，复用 adb、日志进程清理和系统资源采样。无需启动 Demo，也不调用 TapLink SDK。

## 准备

- 设备：默认 `PF0425CL20104`，已打开 Tapro 主页面或 Sale 金额页。
- 使用问题版本及网络监听诊断日志构建，保持当前 Tapro 进程。
- 默认金额 **350 cents / $3.50**，当前 UI 适配美元、横屏数字键盘。
- 默认选择 **20% 小费 / 70 cents**，按维护者要求始终选择一个正小费，脚本不点 No Tip。
- 当前 PF0425CL20104 单机 Credit 交易实际收取 10 cents 附加费，运行时显式传 `--expected-surcharge-cents 10`。预计实收 **430 cents / $4.30**；其他设备按实际配置设置该参数，默认值为 0。
- 本轮按维护者要求不选择 Staff。若 Tapro 当前配置仍强制员工选择，脚本提示入口校验阻塞并停止；不自动指定员工或修改商户配置。
- 使用测试卡完成实际交易；脚本保留现场，不重启应用、不模拟卡片、不自动点击 Retry。

## 本地验证与运行

从 `taplinkdemo` 仓库根目录执行：

```bash
python3 -m unittest discover -s scripts/tests

# 仅采集当前基线，不点击页面。
python3 scripts/tapro_transaction_loop.py --inspect

# 默认模式：进入金额页并准备 $3.50，在 Credit 前停止。
python3 scripts/tapro_transaction_loop.py --dry-run

# 实际跑 3 笔，测试人员刷卡。
python3 -u scripts/tapro_transaction_loop.py --execute --count 3 --tip-percent 20 --expected-surcharge-cents 10

# 完成联调后再按需要运行较长轮次。
python3 -u scripts/tapro_transaction_loop.py --execute --count 100 --tip-percent 20 --expected-surcharge-cents 10
```

输出默认保存在 `~/Desktop/tapro-direct-loop/<时间>/`。`--output` 可指定新的目录。Ctrl+C 停止发起新交易；已经开始的交易保留在设备上，需要核对其最终结果。

## 推进条件

1. 每轮明确选择 Sale，清除旧金额，输入指定 cents。
2. 同时核对金额显示区和 Credit 支付按钮上的金额。
3. 点击 Credit 后，从 `TransactionHandler.createTransactionData` 日志捕获新 `txnReqId`。同轮出现多个请求时停止。
4. 在小费页选指定百分比，逐项核对 Subtotal、Tip 和页面总金额后才点击 Charge。
5. 从 Tapro 的分段交易日志读取该请求的状态、结果码、金额、交易类型和来源；要求 `SALE`、`dataSource=null`。订单金额、小费、预期附加费及其他金额组成逐项校验，总额必须相符。
6. `txnStatus=S / txnResultCode=000`，并观察到对应成功结果页和 Done 后，才计为成功并推进。若结果页自动关闭，则要求同一请求的最终收据记录与返回金额页/主页同时成立。明确失败记录与失败结果页匹配后可进入下一轮；处理中或未知状态继续等待，超时停止确认原交易。
7. 网络监听注册失败保留原始日志；`FATAL EXCEPTION`、native crash、PID 变化立即停止。只读 ADB 查询发生暂时断连时，在 45 秒范围内有限重试。日志流中断时核对原 PID，从最后日志时间前 2 秒补读并保留原请求 ID；最终收据证据不会被重放的处理中记录覆盖。支付点击不会自动重试，原交易截止时间保持不变。

当前设备的 Credit 文案在截图中可见，但部分 UI dump 缺失该文字。脚本在这种情况下要求金额相符、唯一的金额按钮位于 EBT 与 Debit 同一行左侧，所有坐标均从当前 UI 树计算；布局不匹配时停止。

## 证据

- `events.jsonl`：轮次、新请求 ID、确认结果、采样和停止原因。
- `metrics.csv`：网络请求数、线程数、进程 PID、PSS；权限不允许获取的指标留空。
- `logcat-tapro.txt`：Tapro 原始日志，包含网络监听注册/注销/调用栈。
- `sample-*.json`、`sample-*-connectivity.txt`、`sample-*-meminfo.txt`：每轮资源证据。
- `round-*-before-payment.xml`：支付前的金额及按钮定位依据。
- `summary.json`、`crash-buffer.txt`、`last-ui.xml`：结束结果与现场。

线程数会随并发任务和线程池调整而波动。网络监听泄漏主要看同一 PID 下回调数与注册/注销是否持续失衡，两项指标分别记录。

原始支付日志可能包含测试交易数据，仅用于内部排查，外发前脱敏。
