# 账易（ZhangYi）

简单、清爽的原生 Android 记账工具。记录单次订单和周期订阅，在看板查看本月支出，在日历按日期查看订单。

应用离线运行，数据保存在设备本地；无账号、广告、付费订阅、服务器、银行卡或支付平台接入。默认中文，首次启动为空账本。

## 主要功能

- **看板**：汇总本月支出，显示本月和历史订单，可搜索、筛选和排序。日期已到的订单默认以浅色置底，仍可打开编辑。
- **日历**：切换月份、回到今天、查看同日订单和标签颜色。选定日期后可通过右下角 `+` 添加订单或订阅。
- **订阅**：支持周、月、季度、半年、年和自定义周期。列表可搜索、筛选金额和排序，已结束的订阅置底显示。
- **订单**：支持单次订单和无金额记录，标签可自定义颜色。日期、金额、备注和删除操作可应用于本期、从本期开始的后续订单、整个订阅或手动勾选的订单。
- **设置与备份**：可按币种分别查看月度支出，也可用内置静态汇率折算为指定币种。选币种时优先显示最近使用项。支持主题、动态配色及完整 JSON 备份恢复。
- **可靠账期**：始终从原始日期锚点计算，正确处理31日、月末、闰年与跨年；不用30天或365天代替月份、年份。

## 安装与使用

支持 **Android 8.0 及以上**（minSdk 26）。

- **最新版 v1.1.1**（versionCode 3）沿用 v1.1.0 的发布签名，可从 v1.1.0 直接覆盖安装并保留账本。 [下载 APK](https://github.com/yitiaosg/ZhangYi/releases/download/v1.1.1/zhangyi-v1.1.1.apk) · [发布说明与校验文件](https://github.com/yitiaosg/ZhangYi/releases/tag/v1.1.1)
- **v1.1.0** 提供上一版的签名 APK。 [v1.1.0 发布页](https://github.com/yitiaosg/ZhangYi/releases/tag/v1.1.0)
- **v1.0.0** 是使用旧签名的历史版本。 [v1.0.0 发布页](https://github.com/yitiaosg/ZhangYi/releases/tag/v1.0.0)

### 从 v1.0.0 迁移

原发布密钥已丢失，v1.1.0 起使用新签名。Android 覆盖安装要求签名一致，已有 v1.0.0 的用户请在旧版设置导出完整 JSON 备份，保存到应用外并确认可访问后再卸载旧版。安装 v1.1.1 后，在设置中导入备份并完整恢复。旧付款的实际金额会迁移为订单金额，沿用原订单日期。首次安装可直接使用 v1.1.1 APK。

### 体验开发版本

可以在测试设备上构建和安装 Debug APK。

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Debug APK 使用调试签名，覆盖安装要求设备上已有安装包使用相同签名。

### 使用方法

1. 从看板新增订单，或在日历选择日期后点击右下角 `+`。金额可以留空，选择“周期”后可设置重复规则。
2. 从看板、日历或订阅详情打开订单并编辑。周期订单编辑时可以选择修改范围。
3. 在订阅详情统一修改名称、标签颜色及后续周期。金额、备注、日期和删除默认作用于今天之后的订单，可在操作时调整范围。
4. 在设置选择月度支出的折算币种，并通过 ⓘ 查看汇率和统计口径。
5. 在设置导出备份。JSON **未加密**，完整恢复会替换现有数据，卸载应用会移除本地数据。

## 从源码编译

技术栈：Kotlin、Jetpack Compose、Material 3、Navigation Compose、ViewModel、StateFlow、Coroutines、Room 与 DataStore，单 Activity。

- JDK **17**；Android Studio Meerkat（2024.3.2）或兼容的新稳定版本。
- Android SDK Platform **35**、Build Tools **35.0.0**。
- 固定 Gradle Wrapper **8.11.1**、AGP **8.9.2**、Kotlin **2.1.20**、Compose BOM **2025.04.01**、Room **2.7.1**。
- 配置 `ANDROID_HOME`，或在本地 `local.properties` 指定 `sdk.dir`。该文件不提交到 Git。

```sh
./gradlew testDebugUnitTest lintRelease assembleDebug assembleRelease
# 连接可用设备/模拟器后运行端到端与数据库仪器测试
./gradlew connectedDebugAndroidTest
```

无签名配置时，Release 输出为 `app/build/outputs/apk/release/app-release-unsigned.apk`。正式签名从仓库外的配置文件或环境变量读取，开启签名后的构建中间文件也放在仓库外；不会自动创建或替换密钥。配置与后续发布步骤见 [RELEASING.md](RELEASING.md)。

`minSdk 26` 直接支持 `java.time.LocalDate`；`compileSdk/targetSdk 35` 使用固定稳定工具链并适配边到边显示。后续商店发布需按届时政策升级 targetSdk 并回归。

## 自动化与验证

GitHub Actions 在推送 `main`、提交 PR 或手动触发时运行单元测试、Release Lint、Debug/未签名 Release 构建，并保存短期构建产物。工作流只读仓库，不接触发布密钥，不自动发布 APK。

v1.1.1 通过了 36 项单元测试和 5 项 Android 11 模拟器界面测试，覆盖日历跨月新增、看板订单筛选和范围弹窗。 [验证记录](VERIFICATION.md) · [GitHub Actions](https://github.com/yitiaosg/ZhangYi/actions/runs/46138661440)

无金额订单可作为看板和日历上的提醒条目。当前版本无系统通知、云同步、合并导入或加密备份。 [架构说明](docs/ARCHITECTURE.md) · [更新日志](CHANGELOG.md)

## 开源许可、开发者与 AI 辅助开发

开发者与版权持有人为本仓库所有者 [yitiaosg](https://github.com/yitiaosg)，负责维护与发布。原创项目代码和文档按 [MIT License](LICENSE) 开源，版权归项目所有者所有。

**本项目由 OpenAI Codex 辅助开发。** 第三方依赖仍保留各自许可，不因本项目采用 MIT 而重新许可；完整清单、兼容性说明及版权声明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
