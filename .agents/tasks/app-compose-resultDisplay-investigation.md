# app-compose resultDisplay 联调只读调查报告

> 调查范围：`/Users/sm4306/StudioProjects/taplinkdemo` 的 `app-compose` 模块（含共享 `lib_service`、本地 AAR 模块 `lib_taplink_sdk`）。
> 性质：严格只读（未修改任何源码、未构建、未打包）。本报告文件本身是任务指定交付物。
> 调查时间点：demo 当前分支 `main`，HEAD `51c0b53`（`feat: update jdk version`）。

---

## 一、摘要（先给结论）

1. **SDK 引入方式 = 本地 AAR 模块，不是 Maven 坐标。** `lib_service` 通过 `api(project(":lib_taplink_sdk"))` 依赖本地 AAR 模块；Maven 坐标 `api(libs.sunbay.taplink.sdk.android)` 已被注释。本地 AAR 文件是 `lib_taplink_sdk/lib_taplink_sdk-debug.aar`，`lib_taplink_sdk/build.gradle` 把它作为 artifact 发布给 `:lib_taplink_sdk` 模块。要换新 SDK 只需**替换这一个 .aar 文件**。

2. **当前这份 AAR 已经包含 resultDisplay（即 c96f160 之后的产物）。** AAR 文件时间戳为 **2026-11-04 09:42**（维护者今天刚打包替换），其 `classes.jar` 内已含 `com/sunmi/tapro/taplink/sdk/enums/ResultDisplay.class`（枚举 `AUTO`/`SKIP`）与 `TaplinkConfig` 的 `resultDisplay` 字段 + `getResultDisplay()`/`setResultDisplay()`。**demo 已具备消费 resultDisplay 的 SDK 能力，无需再换 AAR。**

3. **但 demo 源码当前尚未使用 resultDisplay。** `TaplinkConfig` 唯一构造点在 `app-compose/.../util/TaplinkSdkInitializer.kt`，目前只设置了 `appId/merchantId/secretKey/timeout` + `setLogEnabled(true)` + `setLogLevel(DEBUG)`，**没有调用 `setResultDisplay(...)`**，所以当前 resultDisplay 取 SDK 默认值 `AUTO`。

4. **要加 SKIP/AUTO 验证开关，有现成的端到端范式可完全照搬：** 现有的 `sdkConfigTimeoutSeconds`（TaplinkConfig Timeout 输入框）就是一个完整贯穿 State → Intent → ViewModel → Preferences → Initializer 的 TaplinkConfig 级配置项范例，落点在设置页的「SDK Initialization Parameters」区块。resultDisplay 是枚举两态，用一个开关/下拉即可，比 timeout 更简单。

5. **观测「SDK 是否发送 resultDisplay」靠 logcat。** resultDisplay 是 `TaplinkConfig` 级配置，随 `TaplinkSDK.init()` 生效，SDK 内部在交易请求 bizData 写入该字段。demo 侧 SDK 日志已通过 `setLogEnabled(true)` + `setLogLevel(DEBUG)` 打开，用 `adb logcat` 看 SDK 打印的请求帧 / bizData 即可确认是否带 `resultDisplay`。demo 自身日志走 `TLog`（`lib_service/.../service/util/TLog.kt`）。

---

## 二、证据与引用

### 2.1 模块结构与 build 配置

**仓库模块组成**（`settings.gradle.kts`）：`:app`、`:app-compose`、`:lib_service`、`:lib_taplink_sdk`。

**app-compose 关键配置**（`app-compose/build.gradle.kts`）：
- `applicationId = "com.sunmi.taplink.demo"`，`namespace = "com.sunmi.tapro.taplink.demo"`
- `compileSdk`/`minSdk`/`targetSdk` 取自 `libs.versions.toml`（README 记录：compileSdk 35 / minSdk 25 / JVM 11）
- `versionName` 默认 `1.0.${versionCode}`（当前 release APK 为 `TaplinkPOS-release-1.0.14.apk`）
- **依赖 SDK 的路径是间接的**：`app-compose` 只 `implementation(project(":lib_service"))`，并不直接依赖 SDK；SDK 由 `lib_service` 再暴露（`api`）。

**SDK 引入写法**（`lib_service/build.gradle.kts`，dependencies 段）：
```kotlin
// Taplink SDK - use the published Maven build that includes top-level tipConfig support.
//    api(libs.sunbay.taplink.sdk.android)      // ← Maven 坐标，已注释
    api(project(":lib_taplink_sdk"))            // ← 实际生效：本地 AAR 模块
```

**本地 AAR 模块定义**（`lib_taplink_sdk/build.gradle`，仅两行）：
```groovy
configurations.maybeCreate("default")
artifacts.add("default",file('lib_taplink_sdk-debug.aar'))
```
即 `:lib_taplink_sdk` 模块把同目录下的 `lib_taplink_sdk-debug.aar` 作为其 default 配置的 artifact 输出。**替换 SDK = 替换 `lib_taplink_sdk/lib_taplink_sdk-debug.aar` 这一个文件**（文件名必须保持 `lib_taplink_sdk-debug.aar`，否则要同步改 `build.gradle` 的 `file('...')`）。

> 注：根 `build.gradle.kts` 有一段针对 `-SNAPSHOT` changing module 关闭缓存的 `resolutionStrategy`，是为 Maven snapshot 场景准备的；当前走本地 AAR 模块，不受该缓存影响，替换 .aar 后重新构建即可生效。

### 2.2 AAR 已含 resultDisplay 的证据（反编译验证）

对 `lib_taplink_sdk/lib_taplink_sdk-debug.aar` 解包 `classes.jar` 后 `javap`：

- 文件时间戳：`lib_taplink_sdk-debug.aar` → `Nov 4 2026 09:42`（jar 内 class 同为 `11-04-2026 09:42`）。
- 存在类：`com/sunmi/tapro/taplink/sdk/config/TaplinkConfig.class`、`.../config/TaplinkConfig$Companion.class`、`com/sunmi/tapro/taplink/sdk/enums/ResultDisplay.class`。
- `ResultDisplay` 枚举：`public static final ... AUTO;` 与 `public static final ... SKIP;`（与 taplinksdk c96f160 规格一致）。
- `TaplinkConfig` 含：
  - 私有字段 `private com.sunmi.tapro.taplink.sdk.enums.ResultDisplay resultDisplay;`
  - `public final ResultDisplay getResultDisplay();`
  - `public final TaplinkConfig setResultDisplay(ResultDisplay);`（返回自身，可链式调用）
  - 主构造器最后一个参数是 `ResultDisplay`（第 12 个参数，`component12()`）。
  - 合成默认构造器字节码中 `getstatic ResultDisplay.AUTO` → **resultDisplay 默认值为 `AUTO`**（不传即 AUTO）。

`TaplinkConfig` 完整字段顺序（供构造/命名参数参考）：
`appId, merchantId, secretKey, logEnabled, logLevel, defaultStaffInfo, defaultDeviceInfo, version(只读), timeout, taproAppWidthRatio, autoOpenUsbScreenPlayer, resultDisplay`。

**结论**：demo 当前这份 AAR 已是「c96f160 之后」的产物，**无需再替换 AAR**即可消费 resultDisplay。若后续维护者要再更新 SDK，仍是替换 `lib_taplink_sdk/lib_taplink_sdk-debug.aar`。

### 2.3 TaplinkConfig 构造 / SDK 初始化位置

**唯一构造点**：`app-compose/src/main/java/com/sunmi/tapro/taplink/demo/util/TaplinkSdkInitializer.kt`
- `object TaplinkSdkInitializer`，核心函数 `init(context, config: TaplinkSdkPreferences.SdkConfig): Boolean`。
- 构造逻辑（约 78–94 行）：
  ```kotlin
  val taplinkConfig = (config.configTimeoutSeconds?.let { timeoutSeconds ->
      TaplinkConfig(appId = ..., merchantId = ..., secretKey = ..., timeout = timeoutSeconds)
  } ?: TaplinkConfig(appId = ..., merchantId = ..., secretKey = ...))
      .setLogEnabled(true)
      .setLogLevel(LogLevel.DEBUG)
  // 当前未调用 .setResultDisplay(...)
  TaplinkSDK.init(context, taplinkConfig)
  ```
- 入口触发：`ensureInitialized()` / `initFromPreferences()`（Application 启动）与设置页「Apply」动作都会走到 `init()`。
- 导入的均为公开 API 包：`com.sunmi.tapro.taplink.sdk.config.TaplinkConfig`、`...sdk.enums.LogLevel`、`com.sunmi.tapro.taplink.sdk.TaplinkSDK`（符合「只用公开 API」铁律；新增时用 `com.sunmi.tapro.taplink.sdk.enums.ResultDisplay`）。

**当前已设置的配置项**：appId、merchantId、secretKey、timeout（可选）、logEnabled=true、logLevel=DEBUG、per-request timeout（通过 `TaplinkPaymentService.setRequestTimeoutMillis`）。`setAutoOpenUsbScreenPlayer(...)` 已写但被注释。

### 2.4 配置持久化模型

`app-compose/src/main/java/com/sunmi/tapro/taplink/demo/util/TaplinkSdkPreferences.kt`
- `data class SdkConfig(appId, merchantId, secretKey, requestTimeoutMillis: Int? = null, configTimeoutSeconds: Int? = null)`
- `getConfig()` / `saveConfig()` 用 SharedPreferences（prefs name `taplink_sdk`）读写，每个字段一个 KEY 常量，支持 legacy key 迁移。
- 这是增加 resultDisplay 持久化字段应改的文件（新增一个 `resultDisplaySkip: Boolean = false` 或存枚举名的字符串 + KEY 常量）。

### 2.5 设置页 MVI 现有范式（resultDisplay 开关的理想落点）

设置页目录：`app-compose/src/main/java/com/sunmi/tapro/taplink/demo/ui/screens/settings/`

现成的「SDK 级配置项」端到端样板 = `sdkConfigTimeoutSeconds`（UI 标签「TaplinkConfig Timeout」），贯穿五处：

| 层 | 文件 | 位置 / 符号 |
|---|---|---|
| State | `SettingsState.kt` | `val sdkConfigTimeoutSeconds: String = ""`（约 130 行） |
| Intent | `SettingsIntent.kt` | `data class UpdateSdkConfigTimeoutSeconds(...)`（「SDK Initialization Parameters」分组内，约 45 行）；应用动作 `object ApplySdkConfig` |
| ViewModel（分发） | `SettingsViewModel.kt` | `is SettingsIntent.UpdateSdkConfigTimeoutSeconds -> updateSdkConfigTimeoutSeconds(...)`（约 121 行） |
| ViewModel（reducer） | `SettingsViewModel.kt` | `updateSdkConfigTimeoutSeconds(...)`（约 517 行，`_state.update { it.copy(...) }`）；加载态 `sdkConfigTimeoutSeconds = sdkConfig.configTimeoutSeconds?.toString()`（约 305 行） |
| ViewModel（应用） | `SettingsViewModel.kt` | `applySdkConfig()`（约 910–1030 行）：组装 `TaplinkSdkPreferences.SdkConfig(...)` → `saveConfig()` → `TaplinkSdkInitializer.init()` → `connectionManager.reconnect()` |
| UI | `SettingsConnectionSection.kt` | 「TaplinkConfig Timeout」`OutlinedTextField`（约 1132 行），`onValueChange = { onIntent(SettingsIntent.UpdateSdkConfigTimeoutSeconds(it)) }`；下方「Apply」`Button → onIntent(SettingsIntent.ApplySdkConfig)` |

MVI 约定（AGENT.md §4.1 + DO/DON'T）：不可变 `data class` + `_state.update { copy(...) }`，Compose 用 `collectAsStateWithLifecycle()`，`viewModelScope` 管协程。resultDisplay 开关完全可套用此模式（Switch/SegmentedButton 对应 SKIP/AUTO 两态即可）。

> 备注：设置页还有 `UpdateSignatureEnabled`、`UpdateTipConfigEnabled`、`UpdateSecondaryDisplayAdEnabled` 等布尔开关 Intent，是「布尔开关 + 持久化」的现成样板；resultDisplay 作为「SKIP 开 / 关=AUTO」的布尔开关实现时可参照它们的 UI 写法（Switch 组件），同时参照 `sdkConfigTimeoutSeconds` 的「进 TaplinkSdkPreferences.SdkConfig 并在 init 时作用于 TaplinkConfig」接线方式。

### 2.6 lib_service 发送链路与日志

- `lib_service/src/main/java/.../service/PaymentService.kt`（接口）、`TaplinkPaymentService.kt`（SDK 封装，`getInstance()` 单例，`setRequestTimeoutMillis(...)`）。
- resultDisplay **不是**每笔交易参数，而是 `TaplinkConfig` 级（init 时设定），因此发送侧写 bizData 的动作发生在 **SDK 内部**（`ProtocolRequestBuilder`，demo 不可见、也不应引用内部包）。demo 层无需改 `TaplinkPaymentService` 的交易方法签名即可让 SKIP 生效——只要 init 时 `setResultDisplay(SKIP)` 即可。
- demo 日志工具：`lib_service/.../service/util/TLog.kt`（`object TLog`，`Log/LogW/LogE`，自动带文件:行号#方法前缀）。
- SDK 日志开关：`TaplinkSdkInitializer` 已 `setLogEnabled(true)` + `setLogLevel(LogLevel.DEBUG)`，`TaplinkSdkInit` TAG 处会打印「App ID / Merchant ID / timeout」等 init 参数行。

---

## 三、结论与建议（仅建议，未实现）

### 3.1 直接结论对应调查 5 问

1. **目录结构 / build / SDK 引入**：见 §2.1。SDK 走**本地 AAR 模块** `:lib_taplink_sdk`（文件 `lib_taplink_sdk/lib_taplink_sdk-debug.aar`），非 Maven；`app-compose → lib_service →(api) lib_taplink_sdk`。`applicationId = com.sunmi.taplink.demo`。
2. **TaplinkConfig 构造 / 初始化**：`app-compose/.../util/TaplinkSdkInitializer.kt` 的 `init()`。当前设 appId/merchantId/secretKey/timeout + logEnabled/logLevel，UI 入口在设置页「SDK Initialization Parameters」区块（App ID / Merchant ID / Secret Key / TaplinkConfig Timeout / Per-request Timeout + Apply 按钮）。**已有配置开关界面**，可直接扩展。
3. **SDK 版本 / 是否含 resultDisplay**：**当前 AAR 已含 resultDisplay（AUTO/SKIP），时间戳 2026-11-04 09:42，是 c96f160 之后产物**。因此**无需再放新 AAR**。若将来仍要更新，放置路径为 `lib_taplink_sdk/lib_taplink_sdk-debug.aar`（覆盖同名文件），依赖声明无需改动（已是 `api(project(":lib_taplink_sdk"))`）。
4. **验证开关落点**：在设置页「SDK Initialization Parameters」区块新增一个 resultDisplay 开关（SKIP/AUTO），**完全照搬 `sdkConfigTimeoutSeconds` 的五处接线**（§2.5）：
   - `SettingsState.kt`：加字段（如 `val sdkResultDisplaySkip: Boolean = false`）。
   - `SettingsIntent.kt`：加 `data class UpdateSdkResultDisplaySkip(val enabled: Boolean)`。
   - `SettingsViewModel.kt`：`when` 分发 + reducer（`_state.update { copy(...) }`）+ 加载态回填 + 在 `applySdkConfig()` 写入 `SdkConfig`。
   - `TaplinkSdkPreferences.kt`：`SdkConfig` 加字段 + KEY 常量 + `getConfig/saveConfig` 读写。
   - `TaplinkSdkInitializer.kt`：`init()` 里 `.setResultDisplay(if (config.resultDisplaySkip) ResultDisplay.SKIP else ResultDisplay.AUTO)`（import `com.sunmi.tapro.taplink.sdk.enums.ResultDisplay`）。
   - `SettingsConnectionSection.kt`：加一个 `Switch`（参照 signature/tip/secondaryDisplay 开关写法），`onCheckedChange → onIntent(UpdateSdkResultDisplaySkip(it))`。
   - MVI / PaymentService 抽象**有现成模式可沿用**（§2.5），且 resultDisplay 不触及 PaymentService 交易方法签名（init 级配置）。
5. **观测 SDK 是否发送 resultDisplay**：resultDisplay 已随 init 生效且 SDK 日志已开（`logEnabled=true`,`LogLevel.DEBUG`）。用 `adb logcat` 过滤 SDK 的请求帧/bizData 打印来确认 SKIP 时 bizData 含 `resultDisplay` 字段。demo 侧还可在 `TaplinkSdkInitializer.init()` 的现有 `Log.d(TAG, ...)` 行附近加一行打印当前 resultDisplay 值（便于确认「开关 → TaplinkConfig」这一段），TAG 为 `TaplinkSdkInit`；交易级日志走 `TLog`。

### 3.2 联调链路可行性判断

目标链路 **demo(app-compose) 设 resultDisplay=SKIP → SDK 写 bizData → Tapro 接收跳过结果页** 在 demo 侧**完全可行且改动很小**：AAR 能力已就位，只缺「init 时 setResultDisplay + 一个 UI 开关」这段接线。建议把开关做成**布尔开关（SKIP 开/关）** 最直观，默认关（= AUTO，保持现状）。

### 3.3 风险 / 注意事项

- **铁律合规**：新增代码只 import `com.sunmi.tapro.taplink.sdk.enums.ResultDisplay` 与 `...sdk.config.TaplinkConfig`（公开 API），禁止引用任何 `*.sdk.impl/manager/protocol` 或 `lib_taplink_communication.*`。bizData 的写入由 SDK 内部完成，demo 不应也无需自己拼 bizData。
- **生效时机**：resultDisplay 是 init 级配置，改开关后需走 `applySdkConfig()`（已含 `TaplinkSDK.init()` + `connectionManager.reconnect()`）才会生效；验证时先 Apply 再发起交易。
- **生产日志**：AGENT.md 铁律要求生产构建关 SDK 日志（`logEnabled=false`）。当前 demo 硬编码 `setLogEnabled(true)` 仅适合联调；这是 demo 现状，不在本次改动范围，提示维护者知悉即可。
- **commit 规范**（背景，无需本次执行）：demo 为英文 commit、Conventional Commits、本地不 push。
- 本次为只读调查，未执行任何构建/打包，`setResultDisplay` 的实际运行时行为（SDK 是否真把字段写进 bizData、Tapro 是否跳过结果页）需在接线完成后由真机联调确认。

---

## 四、附：本次读过并作为证据的文件

- `settings.gradle.kts`、`build.gradle.kts`（根）、`README.md`
- `lib_service/build.gradle.kts`、`lib_taplink_sdk/build.gradle`、`app-compose/build.gradle.kts`
- `lib_taplink_sdk/lib_taplink_sdk-debug.aar`（反编译 `classes.jar` 中 `TaplinkConfig` / `ResultDisplay`）
- `app-compose/.../util/TaplinkSdkInitializer.kt`、`app-compose/.../util/TaplinkSdkPreferences.kt`
- `app-compose/.../ui/screens/settings/SettingsIntent.kt`、`SettingsConnectionSection.kt`、`SettingsViewModel.kt`（applySdkConfig + configTimeout 接线）
- `lib_service/.../service/util/TLog.kt`、`lib_service/src/main` 源文件清单
