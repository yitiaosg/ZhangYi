账易 v1.2.2 换用上游开源项目的原版组件来实现 iOS 风格界面。支持 Android 8.0 及以上（versionCode 6），可从 v1.1.0 及之后的正式安装包覆盖升级。v1.0.0 用户请先导出备份再迁移。 [旧签名迁移说明](https://github.com/yitiaosg/ZhangYi/releases/tag/v1.1.0)

- 悬浮底栏、开关和汇率校准滑块直接使用 [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) 的 `LiquidBottomTabs`、`LiquidToggle`、`LiquidSlider`，通过其 backdrop 库（`io.github.kyant0:backdrop:1.0.6`）渲染折射、模糊和高光效果。可以按住并拖动底栏指示器来切换栏目。
- 币种、分类和下拉选项改用移植自 [prism_ui](https://github.com/chen08209/prism_ui) 的锚定弹出菜单，包括分组标题、勾选标记、按压底色和展开动效。币种菜单保留搜索。
- 新建分类移到分类菜单末尾的「新建分类…」。
- 手动校准汇率（以美元为基准，可用滑块或输入框）、月份与主栏目滑动、分类绑定与分组，以及含手动汇率的设置备份均保持可用。

**许可变更**：安装包包含 prism_ui 的 GPL-3.0 移植代码，因此 APK 整体按 GPL-3.0 分发，对应源码即本仓库。原创源码仍按 MIT 授权。 [开源说明](https://github.com/yitiaosg/ZhangYi/blob/v1.2.2/THIRD_PARTY_NOTICES.md)

- APK SHA-256 为 `907e705789906fe32b9f385653eea2e7536f881f15ecb6b130521f737188f1a4`
- 签名证书 SHA-256 为 `69f7e77a223ab62d00f4ed53e9fae926c9b1df02b9d3eca78bfd5d88f844b7b7`

38 项单元测试、Release Lint 和 19 项 Android 15 模拟器测试均已通过。 [验证记录](https://github.com/yitiaosg/ZhangYi/blob/v1.2.2/VERIFICATION.md)
