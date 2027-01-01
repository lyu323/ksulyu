# v62 检查与修复清单 · 圈出的白罩与整套 UI 重制

## 一、截图圈出区域是什么（真因）

用户 v61 真机截图：卡片已变实色、壁纸已不透，但顶部仍是 **KSUYU 大字**，
右侧有一大片半透明白色弧罩，盖住「实时硬件监控」标题、GPU 频率 / GPU 温度 / LIVE /
采样状态，并向下延伸到工具中心与无线调试卡右侧。

逐文件核对渲染链后定位：

| 位置 | 问题 |
|---|---|
| `HomeMiuix.kt` `TopBar()` | `GlassTopAppBar(expandable = !splitPane, backdrop = backdrop, progressiveBlur = true, title = R.string.app_name)` —— KSUYU 大字就是它的 expandable 标题；渐进模糊把 layerBackdrop 捕获的内容铺成一片玻璃罩 |
| `HomeMiuix.kt` `HomePagerMiuix()` | `Box(Modifier.layerBackdrop(backdrop))` 把整页内容注册成模糊源，`rememberBlurBackdrop(enableBlur)` 一直生效 |
| `AuroraGlass.kt` | v61 只换了 `AuroraBackdrop` / `AuroraGlassCard`，**从未动顶栏玻璃层** |

结论：v61 改的是「底 + 卡片壳」，**顶栏玻璃罩与旧大标题仍在主渲染链上**，
所以肉眼「UI 还是没变」，且圈出的正是那片玻璃罩。之前几轮反复加架构文本、
没碰这两个 Composable，是同一类错误。

## 二、v62 修法：直接换掉主渲染链

- `TopBar()`：`backdrop = null`、`progressiveBlur = false`、`expandable = false`，
  标题改 `AuroraShellV2.chromeTitle(root)`（控制台式小标题），**白色弧罩不再生成**
- `Box(Modifier.layerBackdrop(...))` → 普通 `Box`，`rememberBlurBackdrop` 不再使用
- 内容首项放 `AuroraV2Header`：能力徽标 + 轨道 + 档位 + 调度契约，
  取代 KSUYU 大字的视觉地位

## 三、全新 UI 框架 `AuroraShellV2`（分区式控制台）

不再「大标题 + 一串玻璃卡平铺」，而是 **页头 + 5 个编号 Deck**：

| 编号 | root 后「内核控制台」 | 无 root「只读诊断台」 |
|---|---|---|
| 01 | 实时硬件 | 授权路径 |
| 02 | 环境工具 | 工具中心 |
| 03 | 内核与直达 | 内核与直达 |
| 04 | 核心状态 | 核心状态 |
| 05 | 扩展与资源 | 资源与说明 |

`AuroraV2Deck` = 编号刻度 + 标题 + 细线 + 提示 + 实色面板内容；
`AuroraV2Layout` 统一 16dp 分区间距。无 root 额外插入「00 授权路径」块
（含 Shizuku 卡），**两套骨架真实不同**，不是同一套改文案。
旧的两个 `AuroraSectionTitle` 大字分区标题被 Deck 标题取代，全部功能卡保留不丢。

## 四、新底层系统架构 `AuroraCoreV2`（管线式）

Sense → Gate → Schedule → Render → Act 五阶段单向流动，取代 v59~v61 的
「平铺 object 索引」。`assemble()` 产出的 `Blueprint` **真实驱动首页分区骨架**
（chrome / 样式 / 分区顺序 / 调度契约），不是只进报告的文本。
`AuroraRuntime` 作为十二层兼容容器新增 `Pipeline` 层，诊断报告内联
管线报告、调度报告与框架报告。

## 五、新性能调度架构 `AuroraSchedulerV2`（双轨执行契约）

| | 内核态轨道 | 只读态轨道 |
|---|---|---|
| 通道 | ksud / supercall / Rust 引擎 | Shizuku / secure settings / 本地只读信号 |
| 可写 | 是（需二次确认） | 否 |
| 并发 / 预算 | 2 / 8ms | 1 / 4ms |
| 基准 / 默认档 | 1000ms / 均衡 | 3000ms / 只读（→9000ms） |

**真实接入点**：`AuroraDeviceMonitor.acquire()` 的 `while(isActive)` 循环
`delay(AuroraSchedulerV2.intervalFor())`，每轮重取间隔，root 能力变化下一帧即切轨；
`AuroraV2Header` / Blueprint / 完整诊断读同一份 `Directive`。
四档只在轨道内缩放，绝不越轨。

## 六、查到并修的真 bug

| # | 问题 | 修复 |
|---|---|---|
| 1 | `progressiveBlur + layerBackdrop` 生成白色弧罩盖住标题与监控数值 | 顶栏关 blur / backdrop，Box 去掉 layerBackdrop |
| 2 | 旧 KSUYU expandable 大标题与旧平铺布局仍是首页主结构 | 新 chrome 标题 + 页头 + 5 Deck 骨架 |
| 3 | 监控采样固定 1000ms，与 v60/v61 宣称的双轨调度脱节 | 调度层真实驱动 delay |
| 4 | 初版给 `intervalFor()` 又叠了 1000ms 下限，流畅档 500ms 会被压回 1000ms | 去掉重复下限，`resolve()` 内已有 250ms 下限 |
| 5 | 架构层数文案在 Runtime / Design 之间十一 / 十二不一致 | 统一十二层并列出分层清单 |

全包做了 Compose 符号 ↔ import、括号平衡、委托扫描；
本轮仍**先推源码用 Build Manager 预检编译、通过后才打标签**。

## 七、未改动的已知边界

- `GlassTopAppBar` 组件类型保留（与 Miuix 滚动行为 / 重启菜单耦合），
  但玻璃层与渐进模糊已关；如需完全自绘顶栏，下一版再动。
- 部分未使用的 import（LocalEnableBlur / LayerBackdrop 等）保留，仅 warning，不影响编译。
- GKI 内核镜像仍不内置进 APK；ksud 无 `Kpm` / `temporary-root` 变体。
- 调度间隔 / 预算为执行契约，不是真机帧率测量；**真机观感、圈出区域是否消失、
  分区滑动手感与续航仍需用户确认**。
- 文档方案仅供技术学习与自查定位，本地自查 ≠ 检测器结果。

## 八、配套模块

本轮未改动词条模块，仍为 v1.13.0。

## 九、发布链编译修复（本轮实测）

首次 v62 预检 `:app:compileReleaseKotlin` 报两处
`AuroraShellV2.kt:33/34 TYPE_CANT_BE_USED_FOR_CONST_VAL`：
`Dp` 是内联值类，`const val` 只允许基本类型与 String。
`GAP` / `DECK_GAP` 改为普通 `val`；临时诊断工作流与日志已从仓库清理。
