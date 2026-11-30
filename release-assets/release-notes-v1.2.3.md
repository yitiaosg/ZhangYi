账易 v1.2.3 修复底栏和开关的触控问题，加入滑动过渡，玻璃控件跟随系统主题色。支持 Android 8.0 及以上（versionCode 7），可从 v1.1.0 及之后的正式安装包覆盖升级。v1.0.0 用户请先导出备份再迁移。 [旧签名迁移说明](https://github.com/yitiaosg/ZhangYi/releases/tag/v1.1.0)

- 修复点击底栏栏目偶尔不切换的问题。现在整条底栏都能接收触摸：按下任一栏目时，玻璃滑块会立即移到手指下方；按住后可左右拖动，松手即切换到所在栏目。
- 开关整体接收触摸，按住即变为透明玻璃，可拖动或点击切换。在设置等列表中点按开关只会切换一次。
- 主栏目和日历月份左右滑动时，页面跟随手指过渡，松手后吸附到相邻页面。拖动页面时底栏滑块同步移动。
- 底栏、开关和汇率滑块使用系统主题色（Material You 动态配色）；关闭动态配色时使用应用默认配色。

安装包包含 prism_ui 的 GPL-3.0 移植代码，APK 整体按 GPL-3.0 分发，对应源码即本仓库。 [开源说明](https://github.com/yitiaosg/ZhangYi/blob/v1.2.3/THIRD_PARTY_NOTICES.md)

- APK SHA-256 为 `2806ed941f65cba897fbf7fbb59271bfa774b82113d5ff3e7df2e9b5eb1d0398`
- 签名证书 SHA-256 为 `69f7e77a223ab62d00f4ed53e9fae926c9b1df02b9d3eca78bfd5d88f844b7b7`

38 项单元测试、Release Lint 和 22 项 Android 15 模拟器测试均已通过。 [验证记录](https://github.com/yitiaosg/ZhangYi/blob/v1.2.3/VERIFICATION.md)
