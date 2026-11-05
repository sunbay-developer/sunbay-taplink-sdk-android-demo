# Orders 工具区布局调整 — 2026-11-05

范围：`app-compose` 的交易列表、Mode 筛选及 Sync Cloud 操作区。

- Mode、云同步和快捷筛选统一放在列表栏顶部。横屏右侧详情不再被整页筛选条压缩。
- 按列表栏的实际宽度选择云端按钮形态；窄栏使用 48dp 图标点击区与提示文字，宽栏显示 Sync Cloud。
- Mode 下拉展示选中标记，长名称单行省略；批次筛选独立换行并保留清除入口。
- 去除工具区与快捷筛选的重复横向内边距，与订单卡片左边缘对齐。
- 云端查询条件放入既有 PosDialog 的滚动内容区；Cancel 不写入草稿，Apply & sync 应用并同步。
  未编辑条件时直接同步，保留默认滚动时间窗口。
- 保留维护者删除 “Cloud sync complete” 提示的修改。分页 nextToken、Mode/状态筛选意图及后台参数不变。

验证：

```shell
./gradlew --offline :app-compose:testDebugUnitTest :app-compose:assembleDebug :app-saf:assembleDebug
```

19 项现有 JVM 回归通过，零失败/错误/跳过；Compose 与 SAF 两个 Debug APK 构建通过。
`git diff --check` 通过，只读复核未发现阻断问题。
日志：`/tmp/orders-cloud-layout-20261105.log`。

已加入 240dp/320dp 横屏窄栏、512dp 横屏列表栏、360dp 竖屏 Preview，并完成编译。
尚未执行截图验收；待设备检查长 Mode 名称、长批次号、分页按钮出现、筛选弹窗及键盘遮挡。
