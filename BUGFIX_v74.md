# v74 · 删除 UI 阴影

仅删除截图中可见的阴影绘制，不改配色、布局、骨架、功能、架构。

- `FloatingBottomBar.kt`：去掉底栏胶囊 `dropShadow`（黑色外投影）、
  选中项 `innerShadow`（黑色内阴影）与按压时 `Color.Black` 遮罩绘制
- `AuroraUiV2.kt`：`AuroraV2Surface` 去掉 1dp `s.rim` 描边
- `AuroraGlass.kt`：`auroraGlassSurface` 去掉 `drawRect(rimBrush)` 折射描边，
  `AuroraBadge` / `AuroraIconTile` 去掉描边
- `GlassScreenSearch.kt`：去掉 `.glassShadow(...)` 搜索浮层阴影
- 清理对应未使用 import

保留：渐变底色、高光线、左侧竖条、编号 Deck、细线、几何层、柔光、
薄雾蒙层、壁纸适配、双轨调度、电源态、导航栏与全部功能卡。
