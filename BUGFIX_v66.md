# v66 检查与修复清单 · 首页过长 / 自定义背景被覆盖 / 启动动画架构

## 一、为什么主页把自定义背景图覆盖了（图二有图、图一无）

用户两张截图：App Profile 详情页能看到自定义人物壁纸，首页看不到。

根因是 v61 遗留的错误前提：
- `AuroraV2Backdrop` 用 `Brush.verticalGradient(listOf(s.baseTop, s.base, s.baseBottom))`
  铺**完全不透明**实底，注释明确写「不再依赖壁纸透出」；
- `AuroraV2Surface` 卡片壳同样实色不透明；
- `AuroraBackdrop` 在 `isNewFrame` 分支只画 `AuroraFrostVeil`，注释还停留在
  「新框架根层已铺满整屏壁纸」——v61 之后这句已经不成立；
- 二级页（App Profile）走 `AuroraPageBackdrop → AuroraStaticBackdrop`，
  仍会读 `AuroraBackgroundPrefs.imageUri` 解码壁纸，所以只有二级页有图。

即：根层既不解码壁纸、又用不透明底盖死，且首页还会额外叠第二份模糊壁纸。

**v66 修法（新 `AuroraWallpaperArch` 壁纸层契约）**
- 根层 `AuroraV2Backdrop` 成为**唯一壁纸源**：`AuroraStaticBackdrop` 复用
  `AuroraImageCache` 解码结果只画一次
- 上面叠按主题与 `backdrop` 档位计算的**半透明 scrim**（深 0.46 / 浅 0.34 基准），
  保证文字对比而不再整张盖掉
- `AuroraV2Surface` 卡片壳降到 0.74~0.80 alpha，描边与左竖条保留，壁纸从卡面透出
- `AuroraFrostVeil(wallpaperLayer = false)`：首页不再叠第二份 blur 壁纸
- 首页与 App Profile 共用同一份偏好 / 图片缓存，观感一致

## 二、为什么还要滑这么长（图一长截图约 20 屏）

v65 只把「单 item 全量组合」修成「每分区独立 LazyColumn item」，
但 **5~6 个分区全部展开**，分区内 5~10 张卡照旧全量组合：
滚动距离没变短，只是不再一次性组合。长截图里从「01 实时硬件」一路排到
「签名与更新 / 内置 LKM 全量资产 / 支持开发者」，正是全平铺的结果。

**v66 修法（新 `AuroraDeckArch` 分区展示契约）**
- 默认只展开前 **2** 个分区（通常是实时硬件 + 环境工具），其余收起为一行标题
- 收起时 `AuroraV2Deck` **完全不组合内部卡片**（连细线以下都不进组合树），
  直接省掉组合、测量、绘制与卡片触发的采样
- 点标题行即展开／收起；展开集合持久化于 `settings`，并在 root 能力切换后
  按当前蓝图 slot 过滤，不残留脏数据
- 页头「详情」展开区显示 `●/○` 分区状态与「全部展开 / 全部收起」，功能一张不删

## 三、启动动画与首帧架构（新 `AuroraBootArch`）

旧 `AuroraSplashOverlay` 的 LaunchedEffect 用固定 `delay`（按样式
2500 / 2700 / 3000ms、性能模式 1100ms），与首页首帧无关：快机白等 2.5~3 秒，
慢机动画先没、内容还没好。12 套动画本身已是「draw 阶段读 State，只重绘不重组」，
本轮不推翻该绘制链，只换退出时机并缩短时长。

v66：
- `MainActivity.SideEffect(contentReady=true)` → `AuroraSplashOverlay(ready)`
- 阶段契约 `COLD / DRAW / READY / DISMISS`，`styleTargetMs` 按样式给
  1500 / 1620 / 1800ms（性能模式 900ms），`maxSplashMs` 兜底 +600ms，
  淡出 260ms；`shouldDismiss(ready, elapsed, style)` 取代写死 delay
- `LaunchedEffect` 以 32ms 轮询阶段，不阻塞首帧；首页内容照常组合
- 12 套样式绘制链、蝴蝶/绝望逐字标语、扫光与进度条全部保留
- `reducedMotion()`：性能模式或电源态 SUSPEND 时缩短并降级

## 四、性能 / 耗电接续

- 分区收起 = 少组合几十张卡，是本轮最大的滚动与耗电收益
- 壁纸根层唯一解码，`AuroraImageCache` 复用；首页不再叠第二份 blur 壁纸
- 启动期不再白等 2.5~3 秒，且退出由首帧就绪驱动；draw 阶段重绘机制保留
- v65 电源态四态契约、双轨调度、双轨导航栏、slot 装配全部保留
- `AuroraRuntime` 扩到**十七层**（新增壁纸层 / 分区层 / 启动层），
  Blueprint 带 wallpaper / deck / boot 状态，设计页升级「系统架构 · v66」，
  新增「复制壁纸架构」「复制启动架构」入口

## 五、查到并修的真 bug 汇总

| # | 问题 | 修复 |
|---|---|---|
| 1 | 首页不透明实底盖掉自定义壁纸，二级页有图 | 根层唯一壁纸源 + 半透明 scrim / 卡片壳 |
| 2 | FrostVeil 在首页重复叠一份模糊壁纸 | `wallpaperLayer=false` |
| 3 | v65 后 5~6 分区仍全展开，下滑很久 | Deck 折叠契约，收起不组合 |
| 4 | 启动动画固定 2500~3000ms 与首帧无关 | contentReady 阶段驱动 |
| 5 | 启动白等 2500~3000ms 且与首帧无关 | 阶段契约 + 样式目标时长 + ready 门控 |
| 6 | 架构层数十四/十七不一致 | 统一十七层与报告链 |

全包做了 Compose 符号 ↔ import、括号平衡扫描；
本轮仍**先推源码用 Build Manager 预检编译、通过后才打标签**。

## 六、未改动的已知边界

- `IDLE 前台静止` 仍是预留态；实际在 前台 / 充电 / 熄屏 三态切换。
- 电源倍率、启动时长、scrim / 卡片 alpha 均为策略与渲染参数，
  **不是真机续航、冷启动耗时或逐帧观感测量**，未做长时间对照验证。
- `GlassTopAppBar` 类型仍保留（与 Miuix 滚动行为 / 重启菜单耦合）。
- GKI 内核镜像不内置进 APK；ksud 无 `Kpm` / `temporary-root` 变体。
- 词条模块仍为 v1.13.0，本轮未改动。
