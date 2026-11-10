# Demo A2A 连续交易复现脚本

`a2a_transaction_loop.py` 通过 Python 3 标准库和 ADB 操作现有 Compose Demo。每轮重新建立订单，通过 Demo 的 A2A CUSTOM 模式拉起 Tapro，等待操作员使用测试卡完成交易，然后返回 Demo 开始下一笔。

适配目标：`10.23.76.197:5555` 上的横屏 Compose Demo，包名 `com.sunmi.taplink.demo`。现场页面对应 Demo `1.0.14`，同时支持新版横屏的 `Continue to payment` / `Pay` 按钮文案。脚本通过 UI hierarchy 定位可点击节点，使用实际节点坐标。竖屏和传统 XML Demo 需要另行适配。

## 使用准备

1. 电脑提供 Python 3.10+ 和 Android platform-tools（`adb`）。
2. 在目标设备上打开 Tapro，然后将 Demo 连接方式设为 **On-Device / App-to-App + CUSTOM**，完成连接，停留在商品首页。
3. 使用已配置测试商户和测试卡的环境。刷卡、移卡、PIN、签名和打印确认由操作员完成。
4. 当前脚本默认选 `Espresso`，期望总金额 **350 cents / $3.50**。可通过 `--product` 与 `--amount-cents` 修改。金额会在点击最终支付按钮前核对；税费、小费或商品价格造成金额差异时停止。
5. Demo 需要允许 `adb shell run-as com.sunmi.taplink.demo`。脚本仅从交易存储读取订单标识、金额和状态，不改数据库。设备上已确认该权限可用。

2026-11-09 设备检查：Demo `1.0.14`，Tapro `0.0.9.0 / versionCode 888`。复现现场崩溃时，需要使用未包含网络监听修复的 Tapro 构建；仅凭此版本名无法确定修复是否已合入。脚本会记录每次运行的实际版本。

## 命令

在 taplinkdemo 仓库目录运行：

```bash
# 仅连接、读取版本/UI/资源计数；不点击页面。
python3 scripts/a2a_transaction_loop.py --serial 10.23.76.197:5555 --inspect

# 检查模式并创建一份待支付草稿，在最终 Payment / Pay 前停止。
python3 scripts/a2a_transaction_loop.py --serial 10.23.76.197:5555 --dry-run

# 正式循环 150 笔，每笔完成后间隔 0.5 秒。每轮请刷测试卡。
# 先从草稿页返回商品首页，再运行。
python3 scripts/a2a_transaction_loop.py \
  --serial 10.23.76.197:5555 \
  --count 150 --product Espresso --amount-cents 350 \
  --transaction-timeout 180 --interval 0.5
```

如有 PIN、签名、纸票确认等步骤，正常人工完成。脚本每笔等待最多 180 秒，等待页面收尾最多 60 秒，可用 `--transaction-timeout` / `--ui-timeout` 调整。Ctrl+C 停止脚本；正在处理的交易继续保留在设备上，请人工确认结果。

## 循环与停止条件

- 每轮从商品页建立新订单，由 Demo 生成新的 `transactionRequestId`。脚本核对新 ID、SALE 类型、待支付状态与金额，再点击支付。
- Demo 日志中**对应本轮 ID** 的 SDK 回调 `status=SUCCESS, code=100` 记为成功；明确的 `status=FAILED` 记为失败，均可在返回首页后继续下一轮。SDK 超时代码 `306` 仍按未知结果停止核查。普通 `onSuccess`、`PROCESSING`、页面文本均不足以推进循环。
- 本笔取得明确结果后，如果操作员已经点 Done 回到商品首页，直接继续；仍在结果页时，脚本自动点 Done。成功、失败分别按回调计数，页面收尾超时仍保留已取得的结果。`--count` 是轮数，包含明确失败的轮次。
- 默认轮间等待为 0.5 秒。每个页面内复用刚读取的节点完成定位与校验，减少重复 UI dump；下一页重新读取节点，不跨页面复用坐标。
- 通信错误、未知状态、超时、ADB 断开、日志流中断、Demo/Tapro 退出或 PID 改变时停止，记录最后的请求 ID。未知结果按原请求查询确认后再决定后续操作。以明确 `FAILED` 终态返回的读卡失败、拒绝或取消可继续；以通信错误返回时停止。
- `TooManyRequestsException` 单独出现时保留日志并等待对应交易终态；Coil 会捕获网络监听注册异常，交易仍可成功。`FATAL EXCEPTION`、`Fatal signal`、进程退出或 PID 改变仍立即停止。
- 全程保持 Tapro 进程，不执行 `force-stop`、清数据、重装、自动重启、重发原请求、自动刷卡或模拟批准。明确失败后创建新订单和新请求 ID。
- `--dry-run` 会留下一个待支付草稿，且不会点击最终支付。后续正式运行从商品首页创建新的草稿。

## 证据输出

默认保存到 `~/Desktop/tapro-a2a-loop/<时间>/`，也可用 `--output /absolute/new/directory` 指定新目录。

| 文件 | 内容 |
|---|---|
| `device.json` | 设备型号、Demo/Tapro 版本、UID |
| `events.jsonl` | 轮次、请求 ID、支付发起、回调和停止原因 |
| `metrics.csv` | Tapro PID、UID 当前网络请求数、线程数、文件句柄数、PSS |
| `sample-*-connectivity.txt` | 各采样点原始 `dumpsys connectivity` |
| `sample-*-meminfo.txt` | 各采样点原始 `dumpsys meminfo` |
| `logcat-demo.txt` / `logcat-tapro.txt` | 两个进程的持续日志 |
| `crash-buffer.txt` / `exit-info.txt` / `last-ui.xml` | 停止时崩溃缓冲、进程退出记录、页面结构（输入框和密码节点已脱敏） |
| `summary.json` | 成功笔数 `completed_sales`、失败笔数 `failed_sales`、已取得终态的总笔数 `finished_sales`、最后请求 ID、退出码和停止原因 |

资源统计每笔结束采样一次，等待交易时默认每 30 秒采样一次。`network_requests` 按 UID 去重统计当前 `Network Requests` 区域的 `callbackRequest`，覆盖同 UID 的所有进程。OEM 格式不匹配或权限不足时记录 `null`，保留原始证据；不会将采样失败写成零。

观察网络请求数是否随轮次增长，并关联崩溃点。采样的线程/句柄权限由设备系统决定。日志和 UI 文件保留测试证据，可能包含测试交易信息，应按内部日志方式保管。

## 本地检查

```bash
python3 -m unittest discover -s scripts/tests -p 'test_a2a_transaction_loop.py' -v
python3 scripts/a2a_transaction_loop.py --help
```

本地检查覆盖请求 ID、金额、结果三态、通信超时、UI 节点选择及网络请求计数。真实测试卡连续交易和崩溃复现另行记录实际运行结果。

2026-11-09 验证记录：22 项 Python 检查通过；目标设备 `--inspect` 与 `--dry-run` 均退出 0，成功创建并核对 350 cents 的 SALE 草稿，停在最终 Payment 前。Tapro PID 在验证期间保持 `8565`，网络请求数为 `3`，线程数为 `71`，FD 读取权限受限，记录为 `null`。已将 Demo 返回空购物车首页；真实测试卡交易尚待运行。

同日实际循环记录：首轮运行收到 9 笔 `SUCCESS / 100`，Tapro PID `19159` 保持不变，网络请求数持续为 `3`。第 9 笔成功后，旧脚本等待 Done 按钮超时退出。随后修正已回首页的识别、成功笔数统计，并减少每笔准备和发起过程中的 3 次重复 UI dump；25 项检查通过。

优化后真机 `--dry-run` 退出 0：基线采样完成到草稿校验完成约 9 秒，之前同阶段约 14 秒；该比较为各一次运行，实际耗时随设备状态变化。验证期间 Tapro PID 保持 `19159`，网络请求数仍为 `3`。已使用 `--count 141 --interval 0.5` 接续原循环，接续运行目录通过 `continuation.json` 记录前一轮。

后续接续运行：16 笔成功后，第 17 笔 `REQ_1794211826616` 返回 `FAILED / code=307`，Demo 保存的具体原因为 `R12: Card read timeout, Please try again.`，旧策略因此退出。该两段脚本合计 25 笔成功、1 笔失败；Tapro PID `19159`、网络请求数 `3`。现已改为明确失败继续、未知结果停止，新增回归覆盖本次日志形态、失败后下一轮、分别计数及 306/通信错误停止；30 项检查通过。

失败继续策略已在同一设备验证：`20261109-161859` 运行的第 1 轮收到 `FAILED / 307` 后，完成资源采样并自动发起第 2 轮，新请求 ID 从 `REQ_1794212357615` 改为 `REQ_1794212380873`。Tapro PID 仍为 `19159`，网络请求数仍为 `3`。
