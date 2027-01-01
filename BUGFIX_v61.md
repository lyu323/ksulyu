# v61 检查与修复清单 · 首页 UI 真正重制

## 一、为什么 v60「UI 还是没变」（本轮根因）

用户真机截图反馈：仍是透明玻璃透出人物壁纸、KSUYU 大标题、原卡片排版。
逐文件核对渲染链后确认，v60 的改动**没有落到首页主渲染链**：

| 位置 | v60 实际改了什么 | 截图里看到的是什么 |
|---|---|---|
| `AuroraUiScheme.Style` | 只传给 `AuroraSection`（工具中心那个小壳） | 整页仍是 `AuroraGlass.kt` 的半透明玻璃 |
| `AuroraBackdrop` | 没动；`isNewFrame` 分支只画一层薄雾 veil | 根层壁纸清晰透出（人物背景） |
| `AuroraGlassCard` | 没动；仍 `auroraLiquidGlassTint` + 折射边 | 监控卡/隐藏卡/直达卡全是旧壳 |
| 报告 / 设计页 | 加了双风格双架构文本 | 策略数据齐全，但画面不变 |

结论：改的是**描述架构的文本**，不是**渲染画面的组件**。v61 直接改公共渲染入口。

## 二、全新视觉层 `AuroraUiV2`（真实渲染组件）

- `AuroraV2Backdrop`：**不透明实底**整页覆盖，根层壁纸/自定义背景不再透出
- `AuroraV2Surface`：**实色渐变卡 + 1dp 细描边 + 左侧强调竖条**，
  保持与 `AuroraGlassCard` 相同参数形状，首页 60+ 处调用点无需逐个改
- 接管点只有两处：`AuroraBackdrop`、`AuroraGlassCard` 开头分支，
  `AuroraUiV2.ENABLED` 一处可回退

**root 后 / 无 root 两套可辨结构**（不是换两行字）：
- 内核态「深空控制台」：等距霓虹网格 + 冷光描边 + 顶部 3dp 能力色带
- 只读态「晨雾纸面」：柔和同心弧 + 细线卡片 + 蓝色竖条

**明度跟随系统主题**：四套配色（深/浅 × root/无 root），避免「深底深字」
或「浅底浅字」不可读——卡片内文字仍用各处 `AuroraTextPrefs.fg()`，
底色必须与之同明度，不能硬编码深色。

性能：几何层用一次 `Canvas` 静态绘制（网格线 / 同心弧），
不逐帧重绘、不 blur 壁纸、不启动协程；比原「18dp 高斯模糊叠壁纸」更轻。

## 三、底层与调度架构接续

- `AuroraRuntime` 扩到**十一层**，新增 `Visual` 层（v61 视觉层索引与状态）
- 系统诊断内联 `AuroraUiV2.report`，复制一份完整诊断即含视觉层说明
- 性能调度仍是 v60 的双轨四档（root / 无 root 硬门控），本轮不改策略，
  只把视觉层挂进同一运行时与报告链
- 设计页升级「系统架构 · v61」，「风格」分页加视觉层状态与明度说明

## 四、查到并修的真 bug

| # | 问题 | 修复 |
|---|---|---|
| 1 | `AuroraBackdrop` 的 `isNewFrame` 分支只画薄雾 veil，壁纸一直透到首页 | v61 分支直接铺不透明新底并 return |
| 2 | `AuroraGlassCard` 仍是旧玻璃壳，换风格只影响工具中心小壳 | 公共入口委托 `AuroraV2Surface` |
| 3 | `AuroraHubCard` 的 `remember { mutableStateOf(arch.defaultPage) }` **无 key**，root 能力 false→true 后 `arch.defaultPage` 变了选择态却停在旧页，新 UI 架构默认页永远不生效 | `remember(capability.root)`，能力轨道切换时按新架构重置 |
| 4 | 若新风格硬编码深色底，浅色主题设备上卡片内深色文字会不可读 | 明度跟随 `isInDarkTheme()`，四套配色 |

全包做了 Compose 符号 ↔ import、括号平衡、块体函数末行与委托扫描。
本轮**先推源码用 Build Manager 预检编译、通过后才打标签**，避免发布链往返。

## 五、未改动的已知边界

- 首页顶部 `GlassTopAppBar` 结构保留（与 Miuix 滚动行为耦合），
  但其背景现在取自新不透明底，标题区观感随之改变；未做自定义标题栏替换。
- GKI 内核镜像仍不内置进 APK；ksud 无 `Kpm` / `temporary-root` 变体。
- 调度间隔 / 预算 / 帧预算是策略约束，不是真机逐帧测量；
  **真机观感、滑动手感与续航仍需用户确认**。
- 文档方案仅供技术学习与自查定位，本地自查 ≠ 检测器结果。

## 六、配套模块

本轮未改动词条模块，仍为 v1.13.0（四型设备数据单源 + 只读兜底）。
