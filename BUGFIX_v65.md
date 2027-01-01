# v65 检查与修复清单 · 首屏太长 / 下滑很久 / 底层耗电架构

## 一、截图能直接复现的 2 个问题

用户 v64 真机截图（root · 内核控制台）：

1. **副标题重复**：`L3 · 内核态 · 内核态 · 可写 · 档位 均衡`，「内核态」出现两次。
   v63 的 `statusLine` 用 `LinkedHashSet` 对**整串**去重，而
   `sense.level = "L3 · 内核态"`、`gate.status = "内核态 · 可写"` 是两个不同的串，
   去重完全没生效。v64 只修了无 root 态的「只读」重复，root 态同类问题漏掉。
2. **要下滑很久才看到其他功能**：首屏被页头 6 行文字、分区标题+提示各一行、
   大卡片占满，滑到「02 环境工具」就见底了。

## 二、真因：LazyColumn 其实只有一个 item

逐文件核对 `HomeMiuix`：`item { AuroraV2Layout { 全部 Deck } }` —— 所有分区
都塞进**单个 item** 里的一个 Column。这意味着：

- LazyColumn 的懒组合 / 复用完全失效，进首页就把 5 个分区、所有卡片一次性组合
- 卡片越多，首帧越重、滚动越往下越卡
- 外层 Column 的 16dp 间距 + 页头 6 行 + 每个 Deck 两行头部，把首屏高度吃光

这就是「下滑很久 + 性能不好」共同的根，不是单纯调间距能解决的。

## 三、v65 修法：密度 + 懒装配 + 耗电架构

### 密度与滚动
- `HomeMiuix` 改为 `item(header)` + `items(sections, key={slot})` + `item(footer)`，
  **每分区独立 item**，LazyColumn 真正按需组合、按需回收；间距 16→12dp
- `AuroraV2Header` 默认只 2 行（headline + 状态行 + 轨道/电源行），点击展开
  才显示门控 / 分区 / 导航栏 / 电源详情；padding 14→10、间距 6→4
- `AuroraV2Deck` 头部把 hint 并入编号+标题同一行，细线单独 1dp，
  **每个分区少占一整行**；GAP 10→8dp、DECK_GAP 8→6dp
- `statusLine` 改按 `" · "` **语义段**去重，root 态成
  `L3 · 内核态 · 可写 · 档位 均衡`

### 新底层耗电架构 `AuroraPowerArch`
四态电源契约，信号由系统 API 读取后传给纯判定层（不持有 Context、不注册广播）：

| 电源态 | 间隔倍率 | 预组合页 | 挂件推送 | 重探测 |
|---|---|---|---|---|
| 前台交互 | ×1.0 | 1 | 开 | 开 |
| 前台静止（预留） | ×1.5 | 1 | 开 | 关 |
| 后台 / 熄屏 | ×4.0 | 0 | 关 | 关 |
| 充电交互 | ×1.0 | 1 | 开 | 开 |

**真实接入点**（不是只写进报告）：
- `AuroraDeviceMonitor` 每轮 `syncPowerMode()`：`PowerManager.isInteractive` +
  sticky `ACTION_BATTERY_CHANGED`（每 4 轮读一次）+ `observers>0`（首页可见）；
  `release()` 归零时立即置 `SUSPEND`
- `AuroraSchedulerV2.intervalFor()` = 双轨基准 × 电源倍率，直接决定 `delay`
- 挂件推送改为 `allowWidgetPush()` 门控；`readSnapshotLegacy` 的 shellBatch /
  thermalZones 重扫改为 `allowHeavyProbe()` 门控
- `MainActivity` 的 `beyondViewportPageCount` 从写死 1 改 `AuroraPowerArch.beyondPageCount()`
- 页头、Blueprint、完整诊断、设计页、Runtime 十四层报告全部接入

## 四、架构接续

- 管线内核 `AuroraCoreV2`：五阶段不变，Blueprint 新增 `power` 字段
- 双轨调度 `AuroraSchedulerV2`：`intervalFor()` 叠加电源倍率，
  `trackBaseInterval()` 保留纯轨道基准供诊断对比；能力源统一 `Natives.isFullFeatured()`
- 双轨导航 `AuroraNavArch` 不变；`AuroraRuntime` 扩到**十四层**新增电源层
- 设计页升级「系统架构 · v65」，新增「复制耗电架构」与电源态状态行

## 五、查到并修的真 bug 汇总

| # | 问题 | 修复 |
|---|---|---|
| 1 | `statusLine` 整串去重无效，root 态「内核态」重复 | 按语义段 distinct |
| 2 | 首页单 item 全量组合，LazyColumn 失效 | 每分区独立 items(key=slot) |
| 3 | 页头 6 行 + Deck 两行头部挤满首屏 | 折叠页头 / Deck 单行头部 / 间距收紧 |
| 4 | 息屏后台仍按前台间隔轮询并推挂件 | 电源态四态契约 + 四处真实门控 |
| 5 | `AuroraPowerArch.resolve` 初版 `ACTIVE` 分支不可达 | 加 `interacting` 参数并接 `observers>0` |
| 6 | 架构层数十三/十四不一致 | 统一十四层 |

全包做了 Compose 符号 ↔ import、括号平衡扫描；
本轮仍**先推源码用 Build Manager 预检编译、通过后才打标签**。

## 六、未改动的已知边界

- `GlassTopAppBar` 类型仍保留（与 Miuix 滚动行为 / 重启菜单耦合）。
- `IDLE 前台静止` 目前是预留态：现有信号不足以区分「前台有交互 / 静止」，
  当前实际在 `ACTIVE / CHARGING / SUSPEND` 三态间切换，不伪装已接入。
- 电源倍率是策略约束，不是真机续航测量；未做长时间耗电对照验证。
- GKI 内核镜像不内置进 APK；ksud 无 `Kpm` / `temporary-root` 变体。
- 词条模块仍为 v1.13.0，本轮未改动。
