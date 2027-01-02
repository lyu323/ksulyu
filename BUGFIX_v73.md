# v73 · 设置页完整回退到 v68

用户明确要求：「把设置退回到 68 版本，把功能全部弄回来」。

上一轮删自定义背景/外观组时把设置页一起删薄了：v71/v72 的
`SettingsMiuix.kt` 只剩 KsuIsValid 包裹的项 + 发送日志/关于，
无 root 时 KsuIsValid 隐藏，截图里设置页实际只剩两项；
`SettingsMaterial.kt` 也从 34KB 被削到 18KB。

本版按 v3.3.2-aurora.68 (commit c47ebd5a) 原样恢复两个设置页文件：

- `SettingsMiuix.kt`：检查更新 / 模块检查更新、自定义背景（样式、
  选择背景图片、恢复默认背景）、外观方案、玻璃透明度、强调色、
  玻璃效果主题、壁纸可见度、启动动画、动态效果、半透明玻璃、
  性能模式、启动动画预览、UI 模式、外观主题、SU 兼容模式、
  内核卸载模块、SELinux 隐藏、SU 日志、ADB Root、
  Shell SU 仅 ADB、软重启、默认卸载模块、Web 调试、自动越狱、
  卸载管理器、发送日志、关于 —— 全部恢复
- `SettingsMaterial.kt`：同口径恢复 v68 的 Material 版全部设置项
- `SettingsScreen.kt` / `SettingsUiState.kt` / `SettingsViewModel.kt` 无需改动，
  与 v68 完全一致，所有 `onSetAurora*` 回调一直都在，回退即可直接生效

只动设置页，不动首页、功能页、导航栏、卡片视觉、双轨调度、电源态、
内置下载安装与浏览器通道（v72 的修复全部保留）。
