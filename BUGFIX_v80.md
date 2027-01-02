# v80 · 诊断台与驱动状态合并 / 框架图标映射 / UI 精简与 bug 检查

## 1. 诊断台 + 驱动与授信状态合并（真重复）
此前主页 `AuroraV2Header` 是一大块状态文字（轨道 / 样式 / 导航栏 / 电源 / 档位），
功能页「内核与直达」里又挂一份 `AuroraDriverStatusCard`（授信三态 + 9 项内核明细），
两处都在讲本机能力态，且主页页头默认就把整屏文字铺开。

修复：
- `AuroraDriverStatusCard(blueprint: AuroraCoreV2.Blueprint? = null)` 升级为综合卡：
  传 blueprint 时标题用能力态 headline（只读诊断台 / 内核控制台），
  状态行并入 `blueprint.statusLine`，展开区同时给出驱动明细与「架构与调度」契约，
  复制报告也追加架构 / 轨道 / 导航 / 电源段。
- `AuroraV2Header` 退成薄封装，主页页头直接就是这张综合卡；
  默认只显示标题 + 授信徽标 + 一行档位状态 + 一句短说明，明细全部收进展开区。
- 主页 kernel 分区不再重复挂驱动卡；功能页改传同一份 blueprint，两页一致。
- 展开态改走 MVC（`ToggleDetail` → `AuroraMvcModel`），与背景下拉同一架构。

## 2. 切界面风格后图标仍是「超级用户」（真因）
v79 只把标签表换成双轨目的地，5 套框架的 `FrameIcon(index = i)` 仍用**列表下标**
画几何图标：0=房子 / 1=盾 / 2=四格 / else=齿轮。只读态 3 项时，
「功能」落在下标 1 → 画成盾牌（超级用户），「设置」落在 2 → 画成四格。

修复：新增 `frameIcons()` 与标签同源，取 `Destination.materialOrdinal`：
HOME=0、FEATURE=2、SUPERUSER=1、MODULE=2、SETTINGS=3；
5 处 `FrameIcon` 调用全改 `icons.getOrElse(i) { 3 }`。
root 4 项与只读 3 项的图标、文字、点击分派、角标现在全部对齐。

## 3. 检查中抓到并修掉的编译级 bug
- 综合卡删 `mutableStateOf` 时误删 `remember` import（驱动明细 `remember { }` 要用）
- 页头薄封装误删 `background` import（`AuroraV2Deck` 的细线仍要 `.background`）
- 两处均在推送前用 import 使用扫描抓到，未让发布链白跑一次

## 4. 其他
括号 / import 使用扫描全绿；MVC、双轨导航、调度、电源态、v77～v79 修复全部保留；
`AuroraDriverStatusCard` 无参调用（Material 平铺首页）保持向后兼容。
