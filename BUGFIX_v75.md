# v75 · 设置项全恢复 / 无 root 导航栏裁剪 / 背景层清空

## 1. 设置页 App Profile 模板等项全部回归
`SettingsMiuix.kt` / `SettingsMaterial.kt` 里共 7 处 `KsuIsValid { ... }`
与 1 处 `if (!AuroraUiStyle.isCompact) { ... }` 包裹被展开：无 root 或切换界面
风格（尤其 COMPACT）时不再整块隐藏。恢复项含 App Profile 模板、传统 SU
命令支持、卸载模块（内核级）、隐藏 SELinux 修改、SU 日志、ADB Root、
Shell SU 仅 ADB、软重启、默认卸载模块、Web 调试、自动越狱、卸载管理器、
模块检查更新等。界面风格切换后设置项保持一致。

## 2. 无 root 导航栏：主页 / 功能 / 设置
`AuroraNavArch` 改为目的地自动分配（v70 已验证形态）：内核态仍 4 项；
只读态为 HOME / FEATURE / SETTINGS 3 项，不再出现超级用户和模块。
新增 `FeaturePager`（Blueprint 自动生成的分区索引，点条目回主页）、
`aurora_nav_feature` 字符串；四个导航栏组件、MainActivity 的 pager 分派
与手势门控统一读同一份 destinations。

## 3. 背景暗雾 / 柔光 / 圈 / 阴影清空
- `AuroraV2Backdrop`：删等距网格、同心弧圈、大面积径向柔光 Canvas
- `AuroraFrostVeil`：删暗雾渐变蒙层与模糊壁纸副本（空壳）
- `AuroraStaticBackdrop`：删壁纸模糊副本与深蓝玻璃蒙层，自定义图原样清晰显示
- `AuroraFrostedBackdrop`：删 3 个圆形光斑、竖向蒙层、斜向渐变，仅留纯色底
- `AuroraSplash`：删 2 处文字发光阴影
- v74 已删的卡片描边 / 底栏投影 / 内阴影 / 搜索浮层阴影保持删除
