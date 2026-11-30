# 验证记录

## v1.2.3 · 2026-11-30

- 38 项单元测试和 Release Lint 通过（0 项错误）。Android 15 模拟器通过 22 项测试。 [构建与模拟器测试](https://github.com/yitiaosg/ZhangYi/actions/runs/46336052094)
- 新增界面测试覆盖：在完整应用中逐一点击底栏的看板、日历、订阅、设置并检查页面与选中状态；从看板按住拖到订阅后松手完成切换；在月历内左右滑动切换月份；在月历外滑动切换主栏目；点按列表行内的开关只切换一次。
- 模拟器截图已人工检查：按住订阅时玻璃滑块立即移到订阅下方；切换月份和主栏目时页面跟随手指，底栏滑块同步移动；按住开关时滑块变为透明玻璃；底栏选中项、开关和滑块使用系统主题色。
- 签名包包名为 `cn.zhangyi`，版本 1.2.3（versionCode 7），minSdk 26，targetSdk 35。v2、v3 签名通过校验，证书 SHA-256 为 `69f7e77a223ab62d00f4ed53e9fae926c9b1df02b9d3eca78bfd5d88f844b7b7`。未压缩条目 4 字节对齐，原生库 16 KiB 对齐。

## v1.2.2 · 2026-11-30

- 使用 Kotlin 2.3.10、Compose 1.10.3、AGP 8.13.2 与 compileSdk 36 构建。38 项单元测试和 Release Lint 通过（0 项错误）。 [构建与模拟器测试](https://github.com/yitiaosg/ZhangYi/actions/runs/46329413081)
- Android 15 模拟器通过 19 项测试。新增的 4 项界面测试覆盖：AndroidLiquidGlass 底栏点击切换与选中状态、开关单击切换且整行点击只切换一次、按住开关时玻璃滑块透出轨道，以及拖动滑块改变数值。分类菜单改用移植的 prism_ui 弹出菜单后，从日历新增并绑定分类的测试仍然通过。
- 用于签名的未签名 Release 与上述验证来自同一源码，仅更新了随包依赖许可清单。签名包包名为 `cn.zhangyi`，版本 1.2.2（versionCode 6），minSdk 26，targetSdk 35。
- v2、v3 签名通过校验，签名证书 SHA-256 为 `69f7e77a223ab62d00f4ed53e9fae926c9b1df02b9d3eca78bfd5d88f844b7b7`，与 v1.1.0 至 v1.2.1 一致。未压缩条目 4 字节对齐，原生库 16 KiB 对齐。

## v1.2.1 · 2026-11-29

- 38 项单元测试通过。Release Lint 报告 0 项错误和 13 条依赖更新提示。 [构建检查](https://github.com/yitiaosg/ZhangYi/actions/runs/46271909241)
- Android 15 模拟器通过 16 项测试。界面测试对比了底栏与开关在按住前后和松手后的像素，确认页面延伸到悬浮底栏下方，新增按钮位于底栏上方。 [模拟器测试](https://github.com/yitiaosg/ZhangYi/actions/runs/46271875404)
- 正式 APK 包名为 `cn.zhangyi`，版本为 1.2.1（versionCode 5）。v2、v3 签名、16 KiB 对齐与版本信息通过校验，签名证书与 v1.2.0 一致。
- 从公开地址重新下载的 APK 与本地签名包逐字节一致，SHA-256 校验通过。 [发布附件](https://github.com/yitiaosg/ZhangYi/releases/tag/v1.2.1)

## v1.2.0 · 2026-11-29

- 38 项单元测试通过，覆盖以美元为基准的汇率校准、跨币种换算、分类与手动汇率的备份，以及旧版备份兼容。
- Android 11 与 Android 15 模拟器各通过 14 项测试，覆盖月份与主栏目的滑动、从日历新增并绑定分类、手动汇率保存、部分备份恢复，以及旧订单与订阅操作。 [Android 15 测试](https://github.com/yitiaosg/ZhangYi/actions/runs/46269177573)
- Release Lint 报告 0 项错误和 13 条依赖更新提示。GitHub Actions 完成单元测试、Lint 和 APK 构建。 [构建记录](https://github.com/yitiaosg/ZhangYi/actions/runs/46268322866)
- 正式 APK 包名为 `cn.zhangyi`，版本为 1.2.0（versionCode 4）。v2、v3 签名和 16 KiB 对齐已通过校验，证书指纹与 v1.1.1 一致。
- 从公开地址重新下载的 APK 与本地签名包逐字节一致，SHA-256 校验通过。 [发布附件](https://github.com/yitiaosg/ZhangYi/releases/tag/v1.2.0)

## v1.1.1 · 2026-11-28

- 36 项单元测试和 5 项 Android 11 模拟器界面测试通过，覆盖日历跨月新增、看板订单筛选和订阅范围弹窗。
- Release Lint 报告 0 项错误和 13 条依赖更新提示。GitHub Actions 完成单元测试、Lint 和 APK 构建。 [构建记录](https://github.com/yitiaosg/ZhangYi/actions/runs/46138661440)
- 正式 APK 的包名为 `cn.zhangyi`，版本为 1.1.1（versionCode 3）。v2、v3 签名和 16 KiB 对齐已通过校验，签名证书与 v1.1.0 一致。

## v1.1.0 · 2026-11-28

- 36 项单元测试通过，涵盖周期与日期、金额为空、批量操作、备份兼容、跨币种汇总和币种选择记录。
- 使用 JDK 17、Gradle 8.11.1、Android SDK 35 和 Build Tools 35.0.0 构建 Debug、未签名 Release 和 Android 测试 APK。Release Lint 通过。
- Android 11 模拟器通过 10 项仪器测试，覆盖看板、日历、单次提醒、逐笔编辑、结束订阅、Room 事务和 v1 数据迁移。安装在系统服务恢复后重试成功，单次提醒的测试在修正按钮定位后单独复跑通过。
- 在 v1.1.0 标签的源码上使用新发布密钥重新构建。36 项单元测试通过，Release Lint 报告 0 项错误和 13 条依赖更新提示。
- 正式 APK 的 v2 和 v3 签名、证书指纹、16 KiB 对齐及包名 `cn.zhangyi`、版本 1.1.0（versionCode 2）均已校验。v1.0.0 与 v1.1.0 的签名证书不同，迁移步骤见 [发布说明](https://github.com/yitiaosg/ZhangYi/releases/tag/v1.1.0)。
- 从 GitHub Release 重新下载的 APK 通过校验值和签名复核，并在 Android 11 模拟器上成功全新安装和冷启动。

## v1.0.0 · 2026-10-17

日期：2026-10-17。原生项目和 debug APK 已实际构建，非静态界面或网页封装。

## 构建与静态检查

下文 `verification/` 路径指原始本地交付留档，不随开源源码提交。此次开源整理与未签名 Release 构建结果见 [开源发布检查](docs/OPEN_SOURCE_CHECKS.md)。

完整执行 `clean assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest`，84 个任务成功，构建日志见 `verification/build.log`。

- JDK 17 / Gradle 8.11.1 / Android SDK 35 / Build Tools 35.0.0。
- debug APK 已通过 `apksigner verify`（v2 签名，适用于 minSdk 26）；详见 `verification/apk-signature.txt`。
- Lint：0 错误，13 条 `GradleDependency` 新版本提示。项目有意固定兼容的稳定版本，不在交付时自动浮动更新。无其他 Lint 警告。
- APK 清单未申请 INTERNET、银行卡/支付、存储或通知权限，仅有 AndroidX 的内部 signature 权限；详见 `verification/apk-permissions.txt`。
- 自适应图标包含账单、日历装订和勾选元素；提供 monochrome 图层。
- 已关闭系统自动云备份和设备迁移；数据迁移由用户主动导出/导入 JSON 完成。

## 已运行的业务测试

**39 项 JUnit 测试全部通过，0 失败、0 错误。** 详细 XML 结果见 `verification/TEST-*.xml`。

| 范围 | 已验证内容 |
|---|---|
| 日期 | 31 日短月与恢复、2 月 29 日平年/闰年、季度、半年、跨年周账单、自定义日/周/月/年 |
| 性质测试 | 多个锚点跨 20 年的月末不漂移；范围生成结果与完整序列切片一致 |
| 时区与历史 | 改变默认时区不改变账期；过去首次日期的两种记录方式；今天待付、次日逾期 |
| 单期覆盖 | 首期30→10、仅改标题/颜色/备注、明确清空备注、恢复默认值 |
| 向后应用 | 按所选未来到期日生效；不复制未改动字段；保留或明确覆盖后续优惠；实际影响数量 |
| 历史保护 | 修改默认规则保留已付快照和过去待付；改已付应付金额不改实付；付款编辑与撤销 |
| 周期与停用 | 新周期保留历史/预付账单；同一预付日期不重复生成；未来订阅可提前改锚点；停用当天保留、之后停止 |
| 金额 | 最小货币单位精确解析、多币种独立汇总、年费按实际扣款月份统计 |
| 备份 | 规则/覆盖/快照/付款/设置往返一致，恢复后未来生成一致；损坏 JSON、缺字段、不兼容版本、重复 ID、无效关联/金额/快照拒绝 |
| 去重与删除 | 反复生成不重复，同日不同订阅均保留，删除只级联所属订阅 |

## 设备验证

**设备安装和仪器测试未通过验证，不能视为已完成。** 本云环境无 KVM（`emulator -accel-check` 显示 CPU 不支持 vmx/svm），Android 15 模拟器以软件模式启动，但系统服务未完整就绪。APK 已成功推送；PackageInstaller 安装时在系统 `StorageManagerService.allocateBytes` 内抛出 `PackageManagerInternal.freeStorage` 空对象异常，发生于应用启动之前。安装日志见 `verification/device-install.log`。这次未取得可用的应用截图，也不声称已完成真机安装或端到端界面验证。

项目已编译 6 项 Android 仪器测试：`AppSmokeTest`（新增、付款、撤销、底部导航）、`CalendarUiTest`（深色、大字体、同日5笔标记与完整列表）和 `RepositoryTest` 的4项测试（Room 持久化/重复恢复、损坏恢复保护、SQL事务回滚、设置日志重放）。可连接设备后执行 `./gradlew connectedDebugAndroidTest`。

## 已知限制

- 第一版只支持离线本地账本和完整替换恢复；没有合并导入、加密备份、汇率、云同步和系统提醒。
- 备份上限32 MiB；过大的账本会拒绝导出，避免生成无法恢复的文件。其他数据数量、日期范围和长周期预览上限见 README。
- 归档不等于停用；停用和周期重排会移除或替代相应未来未付账单，界面保存前有说明。重新启用会补回停用间隔内的周期账单，不假定已付。
- 尚未在多品牌真机、所有 Android 8–16 系统版本以及所有文件提供器上逐一回归。正式发布前应进行真机体验与升级迁移测试。
