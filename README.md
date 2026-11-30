# 账易（ZhangYi）

简单、清爽的原生 Android 记账工具。记录单次订单和周期订阅，在看板查看本月支出，在日历按日期查看订单。

应用离线运行，数据保存在设备本地；无账号、广告、付费订阅、服务器、银行卡或支付平台接入。默认中文，首次启动为空账本。

## 主要功能

- **看板**：汇总本月支出，显示本月和历史订单，可搜索、筛选和排序。日期已到的订单默认以浅色置底，仍可打开编辑。
- **日历**：在月历网格内左右滑动切换月份，在网格外左右滑动切换主栏目，页面跟随手指过渡。选定日期后可通过右下角 `+` 添加订单或订阅。
- **订阅**：支持周、月、季度、半年、年和自定义周期。列表可搜索、筛选金额和排序，已结束的订阅置底显示。
- **订单**：支持单次订单和无金额记录，标签可自定义颜色。日期、金额、备注和删除操作可应用于本期、从本期开始的后续订单、整个订阅或手动勾选的订单。
- **分类**：新增或编辑订单、订阅时可绑定分类。开启分类分组后，看板、当日订单列表和订阅按分类重排，原标签颜色照常保存。
- **汇率与备份**：支持以 `1 USD` 为基准，通过滑块或直接输入校准各币种汇率。账本和设置可分别或一起导出及恢复，设置备份包含手动汇率。
- **可靠账期**：始终从原始日期锚点计算，正确处理31日、月末、闰年与跨年；不用30天或365天代替月份、年份。

## 安装与使用

支持 **Android 8.0 及以上**（minSdk 26）。

- **最新版 v1.2.3**（versionCode 7）沿用 v1.1.x 的发布签名，可从 v1.1.0 及之后的版本直接覆盖安装。 [下载 APK](https://github.com/yitiaosg/ZhangYi/releases/download/v1.2.3/zhangyi-v1.2.3.apk) · [发布说明与校验文件](https://github.com/yitiaosg/ZhangYi/releases/tag/v1.2.3)
- **v1.2.2** 首次使用 AndroidLiquidGlass 与 prism_ui 的组件。 [v1.2.2 发布页](https://github.com/yitiaosg/ZhangYi/releases/tag/v1.2.2)
- **v1.2.1** 是上一版的签名 APK。 [v1.2.1 发布页](https://github.com/yitiaosg/ZhangYi/releases/tag/v1.2.1)
- **v1.2.0** 提供初版玻璃组件与汇率校准。 [v1.2.0 发布页](https://github.com/yitiaosg/ZhangYi/releases/tag/v1.2.0)
- **v1.1.1** 提供上一版的签名 APK。 [v1.1.1 发布页](https://github.com/yitiaosg/ZhangYi/releases/tag/v1.1.1)
- **v1.1.0** 提供上一版的签名 APK。 [v1.1.0 发布页](https://github.com/yitiaosg/ZhangYi/releases/tag/v1.1.0)
- **v1.0.0** 是使用旧签名的历史版本。 [v1.0.0 发布页](https://github.com/yitiaosg/ZhangYi/releases/tag/v1.0.0)

### 从 v1.0.0 迁移

原发布密钥已丢失，v1.1.0 起使用新签名。Android 覆盖安装要求签名一致，已有 v1.0.0 的用户请在旧版设置导出完整 JSON 备份，保存到应用外并确认可访问后再卸载旧版。安装 v1.2.3 后，在设置中导入备份并恢复所选内容。旧付款的实际金额会迁移为订单金额，沿用原订单日期。首次安装可直接使用 v1.2.3 APK。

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
4. 在设置选择月度汇总币种。如需覆盖内置汇率，进入「手动校准汇率」选择币种并保存每美元对应的金额。
5. 导出或恢复时勾选账本、设置之一或两项。恢复会替换所选内容，导出的 JSON **未加密**。

## 从源码编译

技术栈：Kotlin、Jetpack Compose、Material 3、Navigation Compose、ViewModel、StateFlow、Coroutines、Room 与 DataStore，单 Activity。

- JDK **17**；Android Studio Meerkat（2024.3.2）或兼容的新稳定版本。
- Android SDK Platform **36**、Build Tools **35.0.0**。
- 固定 Gradle Wrapper **8.14.3**、AGP **8.13.2**、Kotlin **2.3.10**、KSP **2.3.6**、Compose **1.10.3**、Material 3 **1.4.0**、Room **2.7.1**。
- 配置 `ANDROID_HOME`，或在本地 `local.properties` 指定 `sdk.dir`。该文件不提交到 Git。

```sh
./gradlew testDebugUnitTest lintRelease assembleDebug assembleRelease
# 连接可用设备/模拟器后运行端到端与数据库仪器测试
./gradlew connectedDebugAndroidTest
```

无签名配置时，Release 输出为 `app/build/outputs/apk/release/app-release-unsigned.apk`。正式签名从仓库外的配置文件或环境变量读取，开启签名后的构建中间文件也放在仓库外；不会自动创建或替换密钥。配置与后续发布步骤见 [RELEASING.md](RELEASING.md)。

`minSdk 26` 直接支持 `java.time.LocalDate`；backdrop 库要求 Compose 1.10，因此 `compileSdk` 为 36，`targetSdk` 仍为 35 并适配边到边显示。后续商店发布需按届时政策升级 targetSdk 并回归。

## 自动化与验证

GitHub Actions 在推送 `main`、提交 PR 或手动触发时运行单元测试、Release Lint、Debug/未签名 Release 构建，并保存短期构建产物。工作流只读仓库，不接触发布密钥，不自动发布 APK。

v1.2.2 通过了 38 项单元测试、19 项 Android 15 模拟器测试和 Release Lint。界面测试覆盖 Liquid Glass 底栏、开关与滑块的点击、拖动和按压效果。 [验证记录](VERIFICATION.md) · [GitHub Actions](https://github.com/yitiaosg/ZhangYi/actions/runs/46329413081)

无金额订单可作为看板和日历上的提醒条目。当前版本无系统通知、云同步、合并导入或加密备份。 [架构说明](docs/ARCHITECTURE.md) · [更新日志](CHANGELOG.md)

## 开源许可、开发者与 AI 辅助开发

开发者与版权持有人为本仓库所有者 [yitiaosg](https://github.com/yitiaosg)，负责维护与发布。原创项目代码和文档按 [MIT License](LICENSE) 开源，版权归项目所有者所有。

**本项目由 OpenAI Codex 与 Anthropic Claude Code 辅助开发。** 第三方依赖保留各自许可，不因本项目采用 MIT 而重新许可；完整清单与版权声明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

### 使用的开源项目

| 项目 | 许可 | 在账易中的用途 |
|---|---|---|
| [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) | Apache-2.0 | 以 Maven 依赖 `io.github.kyant0:backdrop:1.0.6` 引入其 backdrop 库（含依赖 `io.github.kyant0:shapes`），负责折射、模糊、色彩增强与高光渲染。悬浮底栏、开关和汇率校准滑块直接使用其示例应用中的 `LiquidBottomTabs`、`LiquidToggle`、`LiquidSlider` 与 `DampedDragAnimation`、`InteractiveHighlight`、`DragGestureInspector` 源码，固定在 [`896a94a`](https://github.com/Kyant0/AndroidLiquidGlass/tree/896a94a3ade1cc1a940b92365f942a34971fecda/catalog/src/main/java/com/kyant/backdrop/catalog)，见 `app/src/main/java/cn/zhangyi/ui/liquid/`。渲染层保持原样；改动包括包名、颜色改由系统主题传入、底栏整条接收触摸（按下即移动滑块、可拖动、可跟随分页位置）、开关整体接收并消费触摸以便在列表行中使用。每个文件头列出了具体改动。 |
| [chen08209/prism_ui](https://github.com/chen08209/prism_ui) | GPL-3.0 | 这是 Flutter 库，不能直接在 Compose 中调用。`app/src/main/java/cn/zhangyi/ui/prism/PrismPopupMenu.kt` 将其 `popup.dart` 等文件的锚定弹出菜单移植到 Compose，固定在 [`ace24ee`](https://github.com/chen08209/prism_ui/tree/ace24eedff50bcf66c0d052076e6f490629f80a5)。尺寸、分组、勾选图形、按压底色、阴影和弹簧参数沿用原项目，用于币种、分类和下拉选项菜单。 |

**许可说明**：`ui/prism` 中的移植代码是 prism_ui 的衍生作品，按 [GPL-3.0](LICENSES/GPL-3.0.txt) 授权。因此自 v1.2.2 起，**包含该代码的 APK 整体按 GPL-3.0 分发**，完整对应源码即本仓库。其余原创文件仍可按 MIT 单独使用，MIT 与 GPL-3.0 兼容。
