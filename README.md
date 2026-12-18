# 女仆：剑咒（tlm_bladespell）

《涟漪之篇》用的车万女仆扩展：**拔刀剑为主循环，法术为战术辅助**，是「万法皆通」的反向实现。

## 当前进度

| 阶段 | 内容 | 状态 |
| --- | --- | --- |
| M1 | 任务注册、索敌/追击、三连段、SA、魂与杀敌数、耐久保护、挥刀同步 | **0.2.13，已实测通过** |
| M2 | 法术辅助：0.3.0 内置四法术（止血/战意/缚锁/剑气）；0.4.x 改为调用铁魔法真法术 | **0.4.3，已实测通过** |
| M3 | 双刃重铸同源双持：主副手各一把刀交替出刀，魂/耐久/连段/SA 各记各的 | **0.6.4，已实测通过** |
| M3+ | 双持攻击动画渲染层（VMD 刀身轨迹 + 出鞘插值 + 手掌握刀 + 手臂稳定）与魂产量重做 | **0.8.1，已实测通过** |
| 一期收尾 | 0.9.0 全量体检：文档/元数据对齐、渲染热路径去分配、客户端状态清理、SPDX 头 | 已实测通过 |
| 同装兼容 | 0.9.1 与拔刀之招 / True POWER of Maid 同装避让（主手 tick 让出、渲染层按任务隔离、条件 compat mixin） | 0.9.2 已实测通过（4 个 compat mixin 注入、魂不翻倍）；同装 4 jar 随后移入 `mods-disabled` |
| 二期 A | 2.1.x 女仆连招表：2.1.2 起默认改为拔刀剑原生 `ComboState` 状态树（真正的力量式），保留 basic / arts / phantom / dash 风格预设；2.1.3 修双持原生节奏与 WAIT 日志刷屏；2.1.4 双刀 VMD 双臂共享驱动副手刀渲染 + 对齐 dual_combo_a3 副手刀光时机 | 2.1.4 已实测通过 |
| 二期 B | 2.2.0 刀身渲染动作扩展：单持接管 + 拔刀剑原生 `motionLoc` VMD（SA / 次元斩等通用），副手普通物品保留 TLM 原生持物渲染；2.2.1 修副手刀耐久与 standby 误当动作导致的副手 VMD 共享回归；2.2.2 改用 `bladeholder.pmd` 的 `hardpointA` 刀身骨骼采样并修正弧度/角度单位 | 2.2.2 已实测通过 |
| 二期 C | 2.3.x 铁魔法法杖 Pod：专属 Curios 法杖槽 + 独立于挥刀的施法进程 + 法杖悬停渲染与属性加成 + 投射物起点绑定法杖尖端；2.3.0 合入 2.2.2 全量体检修复；2.3.1 依赖改对齐铁魔法 3.15.4 并放开版本范围；2.3.2 补发 NATIVE 双持副手刀的 SA 与 HitEvent(SE)；2.3.3 双持 SA 改为主副手轮转并修复连段相位卡死 | 2.3.3 已实测通过 |
| 二期 D | 2.4.x 四件女仆专属饰品（车万女仆原生饰品栏）：魂灯护符（免死）、常世御守（常驻减伤 25%/延迟回复/脱战自愈）、剑魂勾玉（四刀追刀光 +3 魂）、咒咏勾玉（法术强度 +15%/冷却缩减 +10%/法杖 Pod 间隔 ×0.8）；含贴图、模型、配方、中英文语言与创造标签页。2.4.1 修复咒咏勾玉清理在客户端重复执行；2.4.2 常世御守重击减伤改为常驻减伤 | 2.4.2 已实测通过 |
| 二期 E | 2.5.x 多类型 Pod：装了铁魔法用法杖 Pod（原有）；没装铁魔法、装了 TaCZ 用枪械 Pod（复用 TaCZ `IGunOperator`，弹匣/射速/配件/换弹/背包弹药按枪械原数据）；两者都没装用弓/弩 Pod（识别力量/冲击/火矢/无限/多重射击/穿透/快速装填，可选耐久与耐久附魔）；三种 Pod 共用 `bladespell_staff` 专属槽并复用悬停渲染。2.5.2 按 TaCZ 实际版本号 `1.1.8-hotfix` 修正 `mods.toml` 下限；2.5.3 全量体检（Pod 任务/坐姿/卸刀自动收起并清理客户端残留、换武器监听收窄、弓弩方向退化不再白扣箭矢、登出清渲染缓存、配置加载后再打 Pod 模式日志、VMD 骨骼索引缓存与 SA 档位数组复用） | **2.5.3，待实测** |
| 二期 F | 2.6.x 两件玩家/女仆通用勾玉：刃咏勾玉（拔刀剑攻击力/精炼/杀敌/耀魂 → 法强/吟唱速度/冷却缩减）与咒刃勾玉（三项法术属性合计 50% → 拔刀剑伤害倍率，上限 +60%）；玩家经 Curios 新增 `bladespell_bauble` 槽（2 格）佩戴，女仆经 TLM 原生饰品栏佩戴；补挂女仆实体的 `slashblade:slashblade_damage` 属性。2.6.1 修主手同物品 NBT 变化误触发换武器监听导致 Pod 每 tick 清空、长吟唱法术连续重复起手扣咒力，以及 0 值属性修饰符重复判定变更导致勾玉日志刷屏 | **2.6.1，待实测** |

> 装了「双刃重铸」且女仆主副手各有一把拔刀剑时，自动切双持；没装该模组时走单持（原生连段 + 单刀 VMD 渲染）。

## 环境

- Minecraft 1.20.1 / Forge 47.4.16（生产实例用的是 47.4.29，向下兼容）
- JDK 17：`C:\Users\29687\AppData\Roaming\.minecraft\runtime\java-runtime-beta`
- Gradle 8.8（工程内已带 wrapper）
- 依赖 jar 放在 `libs/`，通过 `flatDir` + `fg.deobf('group:name:version')` 本地引用，不需要 CurseMaven

## 构建

```powershell
.\build.ps1            # 等价于 gradle build
.\build.ps1 runServer  # 无头服务端，验证加载与任务注册
.\build.ps1 runClient  # 开发端启动
```

`build.ps1` 已写死本机的 JDK 17 与 Gradle 8.8 路径；换机器时改脚本顶部的两个变量即可。

> 工程内的 `gradlew.bat` 需要联网下载 Gradle 发行版，本机首次尝试时 `services.gradle.org` 超时，
> 所以日常构建走 `build.ps1`。网络正常时 `.\gradlew.bat build` 一样可用。

产物：`build/libs/tlm_bladespell-1.20.1-2.6.1.jar`（已 reobf 到 SRG，可直接进生产客户端）

## 许可证

本模组以 **GPL-3.0-or-later** 发布，完整文本见 `LICENSE`，jar 内附带 `META-INF/LICENSE`。
Copyright (C) 2026 Ripple。
选择它的直接原因：双刃重铸是 GPL-3.0-or-later，M3 需要直接链接它的类；
同时 GPL 与车万女仆（MIT）、重锋（MIT）的代码许可兼容。
发布时请同时提供源码地址（GitHub 仓库或 Release 源码包）。

## 相关文档

- `PUBLISHING.md`：从「能编译」到「别人能玩」的完整清单
- `DEPENDENCIES.md`：三个运行依赖的版本、许可证与本地放置方式（**不需要 GeckoLib**）
- `CHANGELOG.md`：逐版记录与根因分析

## 开发期运行

`build.gradle` 里已给 dev run 加了 `mixin.env.remapRefMap=true` 与 `refMapRemappingFile`。
没有这两行，SlashBlade 的 `MixinBlockBehaviour` 会在 official 映射的 dev 环境里注入失败，
服务端直接崩在 Bootstrap 阶段（生产环境不受影响，但开发期没法跑）。

`runServer` 首次会在 `run/eula.txt` 写入 `eula=false` 并退出，改成 `true` 再跑。

## 已验证（0.2.12 实测日志）

- 追击寻路成功，距离从 20+ 格收敛到攻击范围内
- 三连 A1 / A2 / A3 各 7 次，节奏正常
- SA `judgement_cut → judgement_cut_slash_just` 正常释放并按 20 点扣魂
- 女仆击杀补魂、耐久恒为 `0/104`
- 玩家攻击铁傀儡后触发 `强制索敌`，女仆接上并击杀
- 全程无异常堆栈

0.3.0（M2）另外做了两次 dev 服务端冷启动：均到 `Done (6.3s / 6.6s)`，
第二次用已存在的配置文件启动，没有任何 `Incorrect key spell.*` 纠正告警，
说明 `[spell]` 段能稳定读写了。法术的实际手感仍需客户端实测。

## 代码结构

```
com.ripple.bladespell
├── BladeSpellMod          入口 + 配置注册 + 事件注册
├── Config                 战斗 / 索敌 / 法术 / 渲染 / 调试 五段配置
├── task
│   ├── TaskBladeSpell     任务外壳：UID、图标、行为树
│   ├── BladeTargeting     目标合法性（TLM canAttack + 中立兜底）、强制索敌、搜索半径
│   ├── MaidTargetBehavior 索敌：强制目标优先，其余保持粘性
│   ├── MaidChaseBehavior  追击：直接下导航指令，压过跟随主人
│   ├── MaidStopAttackBehavior 脱战：与索敌共用同一套判定
│   └── BladeAttackBehavior    每 attackInterval tick 一刀
├── combat
│   ├── BladeDriver        内核：真伤害 + 事件桥 + 连招表推进 + SA + 耐久保护 + 双持交替 + 状态表
│   ├── ComboTable         女仆连招预设表（native / basic / arts / phantom / dash，原生状态树驱动）
│   ├── HandAttributes     副手出刀时的攻击属性借位（摘主手修饰符、挂副手修饰符）
│   ├── MaidSoulHandler    女仆击杀补耀魂与杀敌数（附带击杀回咒）
│   ├── MaidAttackInterceptor 拦截原生近战，转交 BladeDriver
│   ├── MaidComboTicker    服务端每 tick 推 ComboState（A3 / SA）
│   ├── MaidLifecycleHandler 离开世界时清理战斗与施法状态
│   └── MaidDebugHandler   服务端诊断日志（debug=true）
├── spell
│   ├── SpellSupport       咒力 + 四个战术插槽的决策与结算
│   ├── SpellType          插槽枚举（顺序即优先级）
│   ├── MaidSpellTicker    服务端每 tick 施法钩子
│   └── MaidSpellBookWatcher 换书/换背包/换饰品/捡书 → 法术书缓存标脏
├── command
│   └── BladeCommand       /tlm_bladespell combo list|set（按最近剑咒女仆切换预设）
├── network
│   ├── NetworkHandler     SimpleChannel 注册
│   └── SwingPacket        挥刀同步包（服务端 → 追踪玩家）
├── client
│   ├── BladeRenderExtension   向 TLM 挂 Gecko 渲染层（@LittleMaidExtension）
│   ├── GeoLayerMaidBladeRenderer 单持/双持刀身渲染层：出鞘插值 + 双刀/原生 motionLoc VMD + 手掌握刀 + 探针
│   ├── GeoLayerMaidStaffPodRenderer 法杖 Pod 渲染层：肩后悬停浮动 + 施法瞄准倾斜 + 魔咒粒子
│   ├── StaffPodClientState   法杖 Pod 客户端同步缓存（state / 法杖 / 瞄准角）
│   ├── SlashMotionSampler 拔刀剑原生 motionLoc VMD 采样（单持 / SA / 次元斩）
│   ├── DualMotionSampler      双刃重铸 DualVmdPoseSampler 门面 + 裸刀→双刀连段映射
│   ├── ClientSwing            客户端重置 swinging / swingTime / swingingArm
│   └── ClientLifecycle        客户端实体离场清理渲染状态（含法杖 Pod 缓存）
├── mixin/client
│   ├── MaidHeldLayerMixin     接管期间取消 TLM 原生持物层
│   ├── MaidHoldAnimMixin      停用 hold_mainhand / hold_offhand 控制器
│   └── MaidSwingAnimMixin     强制播通用 swing_hand
└── compat
    ├── MaidBladeExtension 向 TLM 注册任务
    ├── dual
    │   └── DualWieldCompat 双刃重铸软依赖门面（DualWieldContext 上下文）
    ├── irons
    │   ├── IronsCompat    铁魔法软依赖门面（本类不含任何 io.redspace.* 引用）
    │   ├── StaffPodCaster 法杖 Pod 独立施法进程：状态机、索敌、法术/法杖灌注选取与同步
    │   ├── StaffAttributes 专属法杖槽铁魔法属性同步（法术强度/最大法力/冷却缩减/施法速度）
    │   ├── StaffPodPose   法杖悬停点/瞄准点/朝向共享公式
    │   ├── StaffProjectileRedirector 施法期间将投射物起点改道到法杖尖端并重定向速度
    │   ├── IronCastRuntime 铁魔法施法公共运行时（aim / castData / onCast / 咒力）
    │   └── IronsPodEvents 玩家追踪同步 + 投射物生成事件注册
    └── curios
        ├── CuriosCompat   Curios 软依赖门面（本类不含任何 top.theillusivec4.* 引用，含专属法杖槽）
        └── CuriosBooks    法术书/法杖 Curios 槽读取 + CurioChangeEvent 监听
```

## 关键实现点

1. **不能用 `EntityMaid#doHurtTarget` 当主入口。** 它走女仆自身攻击力；
   要吃到拔刀剑的连段倍率、附魔与横扫加成，必须调 `AttackManager.doMeleeAttack(maid, target, true, true)`。
2. **`doMeleeAttack` 绕过了 `doHurtTarget`**，所以 `MaidHurtTarget.Pre/Post` 和饰品 `onMeleeAttack`
   要手动补，否则其它模组的女仆饰品、受击事件全部失效。
3. **女仆没有玩家的输入与 `inventoryTick`**：`progressCombo` / `doChargeAction` 都不适用。
   连段由 `ComboTable` 的预设决定（2.1.0 起可切换，默认 `basic` = A1→A2→A3），SA 直接 `arts.doArts(Jackpot/Success, maid)`。
4. **`ComboState.tickAction` 要像玩家 `inventoryTick` 那样每 tick 调**：
   重锋的 `TimeLineTickAction` 是 `timeLine.get(adjustElapsed)` —— 只命中「刚好等于」预定 tick 的那一帧，
   少调一 tick 那一段动作就永久漏掉。A3 / 次元斩这类自己按 frame 触发的动作在 `MaidComboTicker`
   里单独只触发一次（`dual_combo_a3` 的两段刀光分别在 frame 3 / 8），其余状态交给 `tickAction`。
5. **原版 `TaskAttack` 的 `MaidMeleeAttack` 不保留**：它会在节奏之外再插一次女仆自身伤害。
6. **原版 `SetWalkTargetFromAttackTargetIfTargetOutOfReach` 不可用**：它要求 `WALK_TARGET` 为空，
   而 TLM 的 `MaidFollowOwnerTask` 以更高优先级不断把它设成主人；且内部写死 3.0 格。
   改为 `MaidChaseBehavior` 直接下导航指令。
7. **原版 `StopAttackingIfTargetInvalid` 不可用**：内部会再判一次 `mob.canAttack`，
   可能把刚被强制索敌选上的中立目标立刻清掉。改为 `MaidStopAttackBehavior`。
8. **魂与杀敌数要自己补**：重锋 `KillCounter` 只认 `getAttackingPlayer()`，女仆击杀时为 null。
9. **耐久**：`AttackHelper` 会调 `ItemSlashBlade#hurtEnemy` → `hurtAndBreak`。
   真实耐久在 capability，`ItemStack.damage` 只是显示，两边都要写；
   `Unbreakable` 只在结算期间临时挂，结束立刻摘，避免刀被玩家拿回去后永久不坏。
10. **状态双写**：capability 是运行时真值，`tag.bladeState` 是客户端 tooltip/耐久条读的快照，
    改完必须写回 tag 并发一次装备包。
11. **计时用 `maid.tickCount`**，不用 `level.getGameTime()`：换维度/换存档后 gameTime 不连续。
12. **法术不能进行为树**：女仆的大脑活动在脱战/坐下/骑乘时会切换，work 活动不一定每 tick 被 tick，
    而止血要在"没有目标"时也能放。法术走实体 tick 钩子（`MaidSpellTicker`），M1 的行为树一行没动。
13. **"剑为主"靠资源结构保证，不靠调参**：咒力只从挥刀命中（+4）与击杀（+18）来；
    内置四法术施法仍会占用一个挥刀窗口（`lockSwing` 8~12 tick），铁魔法走独立法杖 Pod 后不再阻塞近战；
    想要法术更弱，调高消耗即可；想彻底关掉，`[spell] enableSpells=false`。
14. **铁魔法要照抄它自己的非玩家路径**：`AbstractSpell#castSpell` 只收 `ServerPlayer`，
    女仆要走 `AbstractSpellCastingMob` 那一套 —— `CastSource.MOB` + `initiateCast` +
    每 tick `handleCastDuration`/`onServerCastTick` + 收尾 `onServerCastComplete`。
    用 SPELLBOOK 会掉进玩家分支，漏掉收尾钩子会让召唤类法术只放一半。
15. **铁魔法不需要 mixin**：3.16 的 `Utils.preCastTargetHelper` 是纯射线检测，
    施法前 `lookAt(EYES, target.getEyePosition())` 硬掰朝向即可；另塞一份 `TargetEntityCastData`
    给认这份数据的法术做精确锁定。
16. **书源三通道**（0.4.2 起，对齐「万法皆通」）：双手+背包 `getAvailableInv(true)`、
    Curios 饰品槽、TLM 自己的饰品栏。女仆的 Curios 槽是 **TLM 数据包**授的
    （`data/touhou_little_maid/curios/entities/curios.json` 含 `spellbook`/`scroll`），
    远古法典就放那里。卷轴本身是单格法术容器，扔背包即可。
    换书/换背包/换饰品/捡到书由事件即时标脏，40 tick 定时重扫兜底（TLM 不发背包内容变化事件）。
17. **双持刀身渲染层（0.7–0.8）**：TLM 原生主手只有 5 tick 拔刀一闪、副手永远静态挂腰。
    我们接管后，两只手各自解析当前连段（`resolveMotion` 沿 timeout 链推进），采样双刀 VMD
    （`DualVmdPoseSampler`）的「当前帧 − 起始帧」增量，**只取转动**叠在刀身矩阵上；出鞘/收鞘在
    腰位矩阵与手位矩阵之间插值（3 tick 出、20 tick 保持、6 tick 收）。
18. **握点在原点**：0.8.0 起 `applyHand` 去掉了从双刃重铸抄来的 `translate(±1/16, 0.125, -0.625)`
    —— 那是 1.12 时代「手持物品」的摆法，会把刀抬到手心上方 0.625 格（10 像素）。
    现在刀柄中心（blade 组 X=0）直接落在手骨 locator 原点，刀尖沿手骨系 -Z，0.8.1 再绕刀身长轴翻 180° 修正刀刃朝向。
19. **三个不能省的客户端 mixin**：`MaidHoldAnimMixin` 停用 TLM 的 hold_mainhand 控制器（否则每帧重播、手臂抽搐），
    `MaidSwingAnimMixin` 强制通用 `swing_hand`（很多模型包没有副手挥手动画），
    `MaidHeldLayerMixin` 在接管期间取消原生持物层，避免同一把刀画两遍。
20. **软依赖三重门面**：`DualWieldCompat` / `IronsCompat` / `CuriosCompat` 都不在门面类里直接引用第三方类型，
    真实现放在嵌套类/子类里，没装对应模组时不会被类加载，专用服务端也不会 NoClassDefFoundError。
21. **法杖 Pod（2.3.0）**：法杖槽位/属性/渲染/施法全走独立进程：`StaffPodCaster` 每 tick 维护自己的 `MagicData`
    与吟唱状态，不调用 `lockSwing`、不停寻路、不触发 `maid.swing()`，所以女仆可以一边挥刀一边让法杖悬停施法。
    法杖优先来自专属 Curios 槽 `bladespell_staff`（数据包受 `forge:mod_loaded irons_spellbooks` 条件控制，
    物品标签引用 `#irons_spellbooks:staff`，并附带空标签兜底避免无铁魔法环境 datapack 报错）；
    法杖属性经 `StaffAttributes` 以固定 UUID 瞬时修饰符同步到女仆；`StaffProjectileRedirector` 在 `onCast` 期间
    把新生成投射物的起点改到法杖尖端并沿瞄准方向重设速度。

## 铁魔法用法（2.3.0：法杖 Pod）

1. 装齐 5 个 jar：铁魔法 3.15.4（3.15.x 即可；若用 3.16.x 另加 Iron's Lib 2.4.0）+ Curios 5.14.1 + Player Animator 1.0.2-rc1 + GeckoLib 4.8.6 + 本模组（见 `DEPENDENCIES.md`）。
2. 在铭刻台给法术书写入法术，把书放进女仆的**背包**或 **Curios 饰品槽**（远古法典走饰品槽），卷轴直接扔背包。
3. 把铁魔法法杖放进女仆的 **Curios「法杖」专属槽**（`bladespell_staff`，槽位图标在饰品界面可见）；主手照常放拔刀剑。
4. 女仆的任务切成「剑咒」。之后法杖会悬停在女仆右肩后上方浮动，自动索敌并独立施法，不打断近战。
5. 配置 `[spell]`：
   - `useIronsSpellbooks=true`（默认）且 `[pod] enableStaffPod=true`（默认）走铁魔法法杖 Pod；任一关闭或没装铁魔法则退回内置四法术。
   - `[pod] podRequireStaffSlot=true`（默认）：专属槽没有法杖时不施放铁魔法（仅挥刀）；改为 `false` 可兼容旧书源/主手法杖（无杖也可放书源法术，投射物起点回退到眼睛）。
   - `[pod] podUseImbuedStaffSpell=true`（默认）：优先使用法杖自身灌注的法术（`ISpellContainer`），不可用则退回书源。
   - 其余：`podCastInterval=24`（待机施法间隔 tick）、`podRange=16.0`（Pod 索敌半径）、`podBindProjectileOrigin=true`（投射物起点绑定法杖尖端）、`podScale=0.6`（渲染缩放）。
6. 咒力消耗 = 法术法力消耗 × `ironsChargeScale`（默认 0.5，最低 6）；冷却 × `ironsCooldownScale`（默认 1.0）。
7. 排查：`debug=true` 后看日志里的 `[剑咒] 铁魔法起手 / 铁魔法完成 / 铁魔法待命 / 施法中断`，以及 `[剑咒] Pod 法杖属性生效`、`[剑咒] Pod投射物改道`。

## 女仆连招表（2.1.2 起：原生状态树）

默认按「车万女仆：真正的力量（True POWER of Maid）」的思路跟随拔刀剑原生 `ComboState` 状态图：每刀读取当前状态的 `getNext(maid)`，帧门控满足后调 `progressCombo(maid)` 推进（A1→A2→A3→A4 / A4_EX→A5、A3_END→B1→…；双持主手由双刃重铸自动重定向到 `dual_combo_*`）。

| 预设 | 名称 | 推进方式 | 说明 |
| --- | --- | --- | --- |
| `native`（`auto`） | 原生连段 | 拔刀剑原生状态树 | 默认；特殊分支由 `[combat]` 的 `nativeVoidSlash` / `nativeAirCombo` / `nativeRapidSlash` / `nativeJudgementCut` 控制（默认全开） |
| `basic` | 基础连段（仅地面） | 原生状态树（仅地面基础分支） | 忽略特殊分支开关，固定从 `combo_a1` 起手走地面链 |
| `arts` | 剑技连段 | 原生状态树 | 每一刀都尝试 SA（仍受 `artsCooldown` 与刀上耀魂约束） |
| `phantom` | 幻影剑连段 | 原生状态树 | 进入 `combo_a3` / `dual_combo_a3` 状态时向目标齐射 3 把召唤剑（伤害取「力量」附魔等级，保底 1） |
| `dash` | 突进连段 | 固定步骤 `a1 → a2 → piercing_just` | 收尾走拔刀剑原生突进状态：前 3 tick 前冲 + 1.1 倍范围攻击 |

- 原生分支配置（`[combat]`，默认全开）：`nativeVoidSlash`（地面冷却结束起手优先 `void_slash`，冷却 `nativeVoidSlashCooldown`=1000tick）、`nativeAirCombo`（空中 `aerial_rave` / 高处 `aerial_cleave` / 对空 `upperslash`）、`nativeRapidSlash`（目标 >2.5 格时 `rapid_slash` 切入）、`nativeJudgementCut`（允许 SA 触发次元斩系状态）。
- SA 释放时机保持按刀数 + 冷却（`artsEvery` / `artsEveryHit` + `artsCooldown`），不照搬真正的力量的 CHARGE 表。
- 双持原生节奏：`native` 模式下双持由主手统一驱动双刃重铸的 `dual_*` 状态树（状态内 tickAction 会带出副手刀光），不再主副交替出刀；`dash` 等固定步骤预设仍主副交替。原生帧门控未到时会安静等待 2 tick 重试（不刷日志）。
- 双刀渲染（2.1.4）：原生双持时主手 `dual_*` 状态的双刀 VMD 一次采样同时喂给两把刀（right arm → 主手刀，left arm → 副手刀），与双刃重铸玩家侧一致；`dash` 等副手仍有独立 combo 状态的场景仍各手独立采样。`dual_combo_a3` 两道刀光对齐原生 tick 2 / 5。
- 单持渲染（2.2.0）：`bladeAnimation` 不再要求双持双刃重铸；单持或双持中的 SA / 次元斩等无 `dual_*` 对应项的状态，改采拔刀剑自己给玩家播的 `combo.getMotionLoc()` VMD（`SlashMotionSampler`），同样只取手臂增量叠加刀身。TLM 原生持物层改为按手跳过拔刀剑分支，单持且副手拿火把/食物等普通物品时副手物品仍正常渲染。
- 按女仆单独切换：`/tlm_bladespell combo set <auto|native|basic|arts|phantom|dash>`（作用于 16 格内最近的剑咒任务女仆），`/tlm_bladespell combo list` 查看连招表与最近女仆当前预设。`auto` 清除按女仆覆盖。旧名 `dual` / `breaker` 兼容映射到 `native`。
- 全局默认：`config/tlm_bladespell-common.toml` → `[combat] maidComboPreset`（默认 `auto` = `native`）。
- 预设切换时清零连段进度，下一刀从新预设起手。冒烟时用 `debug=true` 观察 `女仆连招（手）[预设] -> 状态（原生·起手/推进，第 n 刀）` 与 `SA 释放/跳过`。

## 待办

- [x] M2 实战：咒力收支、四种法术触发时机
- [x] M2 铁魔法实战：法术书按冷却轮流施放、吟唱不被打断（0.7.5 日志 31 起手 / 0 预检失败）
- [ ] 2.3.0 二期 C 实机验证：法杖专属槽显示与拖入、Pod 悬停渲染/朝向、法杖属性生效日志、投射物改道日志、施法不阻塞近战
- [x] M3：双刃重铸同源双持（0.6.4）
- [x] M3+：双持刀身渲染层与手掌握刀（0.8.1）
- [x] 发布物料：图标 `icon/icon_64.png` 已接 `logoFile`
- [ ] 多女仆同场时检查 TPS 与连段串扰（5 / 10 女仆混战压力测试）
- [ ] 中性生物（牛/猪/羊）强制索敌的客户端确认
- [ ] 决定装了铁魔法后是否保留内置「止血」作为脱战兜底
- [ ] 商店页文案、截图/演示视频、源码仓库与 Issue 地址

