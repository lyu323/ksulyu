# v63 检查与修复清单 · 真机截图暴露的装配错位与口径矛盾

## 一、截图里能直接数出来的 4 个问题

用户 v62 真机截图（无 root / 只读诊断台）：

1. **分区标题与内容整体错位一位**：「01 授权路径」下面挂的是实时硬件监控卡；
   「02 实时硬件」下面挂的是工具中心卡。
2. **「授权路径」出现两次**：01 授权路径（空标题块）+ 00 授权路径（Shizuku 卡），
   且 00 是游离在蓝图之外的硬编码 Deck，页头却只报 5 个分区。
3. **标题重复**：顶栏 `AURORA / 只读诊断台` 与页头卡 `AURORA / 只读诊断台`
   同文案出现两次；页头副标题 `L0 · 只读态 · 只读态 · 禁写 · 只读`，
   「只读」重复 3 次（level / gate.status / tier.label 各带一份）。
4. **采样口径矛盾**：页头写「采样 9000ms」，监控卡角标仍硬编码 `1s 采样`。

## 二、根因（v62 装配方式）

`AuroraCoreV2` 的 `ROOT_SECTIONS` 与 `READ_ONLY_SECTIONS` 是两套不同顺序的分区表，
但 `HomeMiuix` 的内容装配按 **root 版下标** `sec[0]…sec[4]` 硬塞，
另外再 `if (!cap.root)` 插一个游离的 "00" Deck。无 root 时标题取自只读表、
内容取自内核态表，于是错位一位并重复授权路径。

## 三、v63 修法

- `Section` 新增 **`slot`** 装配键；`HomeMiuix` 改为 `for (sec in blueprint.sections)`
  + `when (sec.slot)` 装卡片，标题、提示、编号、内容同源，不再按下标
- 无 root 蓝图的 00 授权路径**正式纳入 `sections`**（共 6 个），
  删掉游离 Deck；`compact` 参数让 assemble 去掉末尾扩展分区，
  页头报的分区数与真实渲染数一致
- 顶栏 `chromeTitle()` 改短标题 `AURORA`；页头主标题用 `blueprint.headline`
  （「内核控制台」/「只读诊断台」），去掉重复前缀
- `Blueprint.statusLine` 用 `LinkedHashSet` 去重，副标题成
  `L0 · 只读态 · 只读态 · 禁写 · 档位 只读` 中的重复项被合并
- `AuroraSchedulerV2.intervalLabel()` 从真实 `intervalFor()` 生成上屏文案，
  `AuroraHomeSections` 的 `1s 采样` 硬编码换成它，与 `delay` 同源；
  500ms 显示 `0.5s 采样`，9000ms 显示 `9s 采样`
- `AuroraV2Backdrop` 的柔光中心/半径从固定 `Offset(800f,260f)/1400f`
  改为按 `size` 比例计算，避免不同分辨率下光斑偏到边角
- 监控组件里 3 处「1 秒一次 / 1s 采样」注释同步改成调度契约口径

## 四、架构接续（本轮不推翻，只做实）

- 管线内核 `AuroraCoreV2`：五阶段不变，Blueprint 现在**同时**是
  分区骨架与内容装配契约（slot），不再只是标题清单
- 双轨调度 `AuroraSchedulerV2`：新增 `intervalLabel()`，
  采样循环、页头档位、监控角标、完整诊断四处口径统一
- `AuroraShellV2`：页头/Deck 组件不变，改为消费去重后的 `statusLine` / `headline`
- `AuroraRuntime` 十二层容器、设计页 v62 报告链不变

## 五、未改动的已知边界

- `GlassTopAppBar` 组件类型仍保留（与 Miuix 滚动行为 / 重启菜单耦合）。
- 截图里卡片右侧的斜切浅色高光，本轮只收掉根底光斑的硬编码位置，
  **未确认其最终来源**，真机观感仍需用户复看。
- GKI 内核镜像不内置进 APK；ksud 无 `Kpm` / `temporary-root` 变体。
- 调度间隔 / 预算是执行契约，不是真机帧率测量；未做长时间续航验证。
- 词条模块仍为 v1.13.0，本轮未改动。
