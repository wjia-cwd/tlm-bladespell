# 女仆：剑咒 · 第二期（Phase 2）实现方案

> 基线：0.9.2（`tlm_bladespell-1.20.1-0.9.2.jar`，SHA256 前 16 `2519118D1DEFB3DB`）
> 环境：Minecraft 1.20.1 / Forge 47.4.29 / TLM 1.5.3 / SlashBlade: Resharped 1.9.65 / 双刃重铸 2.3.1 / 铁魔法 3.16.4 / Curios 5.14.1 / 万法皆通 1.9.4.2。拔刀之招、True POWER 系列 4 个 jar 已移入 `mods-disabled`。

---

## 0. 需求与方案总览

| # | 二期需求 | 现状（0.9.2 已确认） | 本期实现方式 | 新增/改动主体 |
|---|---|---|---|---|
| 1 | 女仆能用的连招表 | 固定硬编码三连 `combo_a1 → combo_a2 → combo_a3`（`BladeDriver.MAID_COMBO`），每手独立进度；SA 按 `artsEvery` 节奏独立触发 | 引入可枚举的 `ComboTable` + 预设选择（默认 `auto`），女仆持久数据可切预设；命令与文档给出连招表 | `combat/ComboTable.java`、`BladeDriver`、命令类、`zh_cn/en_us` |
| 2 | 女仆使用拔刀剑渲染层的攻击动作 | A1/A2 经 `updateComboSeq` 的 `clickAction` 已出 SlashBlade 刀光（`EntitySlashEffect` + `SlashEffectRenderer`）；A3/SA 由 `tickComboBody` 手动 `doSlash`。但**动作层**只有 TLM 通用 `swing_hand` + 双刀 VMD 对刀身矩阵的增量；单持不接管、身体手臂没有 SlashBlade 的 VMD 动作 | 单/双持统一接管：按当前连段的 `ComboState.getMotionLoc()` 用 `BladeMotionManager` 采样 SlashBlade VMD，驱动女仆模型左右臂骨骼（失败回退到刀身矩阵增量）；所有连段步骤统一走 SlashBlade 刀光实体渲染 | `client/SlashMotionSampler.java`、`GeoLayerMaidBladeRenderer`、`DualMotionSampler`（收敛）、客户端 mixin 判据放宽到单持 |
| 3 | 铁魔法进程独立 + 专属法杖槽 + 尼尔 Pod 式独立攻击 + 法杖渲染 + 法杖属性加成 + 投射物起点绑定法杖 | `IronsCaster` 寄生在女仆 tick 上；施法时 `BladeDriver.lockSwing`、停寻路、挥手挥刀，和近战互斥；书源三通道（背包/饰品栏/Curios），无专属槽；法杖属性只在主手生效（`StaffItem.getDefaultAttributeModifiers` 仅 MAINHAND 返回修饰符）；铁魔法投射物由各法术 `onCast` 直接用 `entity.getEyePosition()/getLookAngle()` 生成，起点在女仆眼部 | Curios 新槽 `bladespell_staff`（数据包定义 + `#irons_spellbooks:staff` 标签 + 校验器）；法杖属性复制到女仆（只取魔法类属性）；`IronsCaster` 拆成共享 `IronCastRuntime` + 独立 `StaffPodCaster`（不锁刀、不停寻路、不挥手，独立节奏/索敌）；客户端新渲染层把法杖当悬停 Pod 画出来并带施法反馈；法杖灌注法术优先；**施法时拦截 `onCast` 中新生成并加入世界的投射物，把位置重定位到法杖头并按“法杖头→目标”重算速度朝向** | `data/tlm_bladespell/curios/*`、`data/curios/tags/items/bladespell_staff.json`、`compat/irons/IronCastRuntime.java`、`compat/irons/StaffPodCaster.java`、`compat/irons/StaffPodPose.java`、`compat/irons/StaffProjectileRedirector.java`、`compat/curios/CuriosCompat` 扩展、`spell/pod/*`、`client/GeoLayerMaidStaffPodRenderer.java`、`network/PodSyncPacket.java` |
| 4 | 4 个女仆专属饰品（生存 2、伤害 2） | 无任何物品注册；TLM 1.5.3 有 30 格原生饰品栏 + `IMaidBauble` 事件体系，扩展入口 `ILittleMaid#bindMaidBauble(BaubleManager)` 现成可用 | 4 件 TLM 原生 `IMaidBauble` 物品（不需要 Curios 槽）；生存：魂灯护符（免死）、常世御守（重击减伤+回复）；伤害：剑魂勾玉（蓄力追刀光）、咒咏勾玉（铁魔法属性 + Pod 提速） | `item/ModItems.java`、`item/bauble/*.java`、贴图/配方/语言键、`MaidBladeExtension#bindMaidBauble` |

版本号建议：二期合入一个 `0.10.0`，内部按 4 个里程碑分步构建与实测（见第 5 节）。

---

## 1. 现有情况确认（按本地源码与反编译逐项核实）

### 1.1 工程与安装状态

- 源码根：`src/main/java/com/ripple/bladespell`（共 35 个 Java 类），版本 0.9.2。
- 实例 `mods\` 已装：TLM 1.5.3、SlashBlade Resharped 1.9.65、双刃重铸 2.3.1、铁魔法 3.16.4、Curios 5.14.1、万法皆通 1.9.4.2、本模组 0.9.2。
- 拔刀之招 / True POWER 系列已移出到 `mods-disabled`，同装避让 mixin 保留但不再生效。

### 1.2 战斗与连招（对应需求 1）

- `BladeDriver` 关键事实：
  - `MAID_COMBO = {slashblade:combo_a1, combo_a2, combo_a3}`，每只手一份 `combos[hand]`、`SwingPlan[hand]`、`attackCount[hand]`、`lastArtsTick[hand]`；双持主副交替。
  - `performAttackInternal` → `swing`：`AttackManager.doMeleeAttack` → `advanceCombo` → `tryArts`。双持时副手走 `DualWieldCompat.withOffhand`。
  - 施法互斥：`performAttackInternal` 若 `IronsCompat.isCasting(maid)` 直接 return。
  - `tryArts` 按 `Jackpot → Success → Super → Fail` 四档降级；扣魂、按手冷却。
  - `tickComboBody`：`combo_a3` 在 frame 2/6 手动 `doSlash`；`dual_combo_a3` 在 3/8（第二刀进副手上下文）；`judgement_cut_slash_just` frame 1 调 `JudgementCut.doJudgementCutJust`；其余状态每 tick 调 `combo.tickAction(maid)`。
- 反编译核实：`ISlashBladeState.updateComboSeq` 会先 `setComboSeq` + `setLastActionTime`，再执行 `cs.clickAction(entity)`。因此 A1/A2 的刀光（`COMBO_A1.clickAction → AttackManager.doSlash(-10°)`、`COMBO_A2 → doSlash(170°)`）**已经**在走 SlashBlade 原生刀光渲染。
- `ComboStateRegistry` 一共注册 92 个连段状态（含 `combo_a1..a5ex`、`combo_b1..b7`、`combo_c`、`drive_*`、`judgement_cut*`、`sakura_end_*` 等），可直接作为连招表候选池；但每个状态是否适合“单次触发、无玩家输入依赖”需要逐个核对（`combo_a1/a2/a3/combo_c` 已确认安全）。
- **缺口**：没有“连招表”这一数据结构或可切换入口，玩家也看不到女仆能打哪些连招。

### 1.3 渲染层（对应需求 2）

- `GeoLayerMaidBladeRenderer`：
  - 仅在 `Config.BLADE_ANIMATION && Config.DUAL_WIELD && isBladeSpellTask && 双持且双手是刀` 时接管（`shouldOwnRendering`）。单持时完全走 TLM 原生 `SlashBladeRender`。
  - 双持时用 `DualMotionSampler`（双刃重铸的 `dual_player_motion.vmd`）按 `右臂/左臂` 采样增量，乘到**刀身矩阵**上；手臂本身不动。
  - 推进时间轴用的是 `maid.level().getGameTime() - state.getLastActionTime()`，并按 `combo.getTimeoutMS()` 逐段推进，做法与 SlashBlade `LayerMainBlade` 一致。
- 客户端 mixin：
  - `MaidHeldLayerMixin`：接管时跳过 TLM 原生持物层，避免双画。
  - `MaidHoldAnimMixin`：接管时让 TLM 的持物姿势控制器返回 `STOP`。
  - `MaidSwingAnimMixin`：接管时强制播通用 `swing_hand`（很多模型包没有副手挥手动画）。
- 反编译核实 SlashBlade 的渲染层：`LayerMainBlade` 用 `BladeMotionManager.getInstance().getMotion(combo.getMotionLoc())` 取 VMD，按 `getStartFrame/getEndFrame/getTimeoutMS/loop` 定位时间轴，驱动 `hardpointA/B` 渲染刀身与刀鞘；刀光/剑技实体由 `EntitySlashEffect`（`SlashEffectRenderer`）、`DriveRenderer`、`JudgementCutRenderer` 等实体渲染器负责。
- **缺口**：女仆的“攻击动作”目前只有通用挥手 + 刀身增量，没有用上 SlashBlade 每个连段自己的 `motionLoc` VMD；单持不接管，手感与双持不一致。

### 1.4 铁魔法施法与法杖（对应需求 3）

- `SpellSupport.tick`（由 `MaidSpellTicker` 在服务端对剑咒任务女仆调用）→ `reg` → 若 `Config.USE_IRONS && IronsCompat.isLoaded()` 则 `IronsCompat.tick(maid)`。
- `IronsCaster`：
  - 每女仆一份 `CastState`：`MagicData(true)`、`readyAt` 冷却表、`casting/castingLevel/castingFinishTick`、书缓存 40 tick。
  - 书源三通道：`maid.getAvailableInv(true)`（双手+背包）、`maid.getMaidBauble()`、`CuriosCompat.collect(maid, ISpellContainer::isSpellContainer)`；`addFromContainer` 用 `ISpellContainer.getActiveSpells()`。远古法典在 Curios 的 `spellbook` 槽里可被读到（0.9.x 已实测施法成功）。
  - 起手：`startCasting` → `aimAt` → `checkPreCastConditions` → `SpellSupport.trySpend` → `magicData.setAdditionalCastData(...)` → `initiateCast(spell, level, castTime, CastSource.MOB, SpellSelectionManager.MAINHAND)` → `onServerPreCast` → **`BladeDriver.lockSwing(maid, castTime + 8)`、`maid.getNavigation().stop()`、`maid.swing(MAIN_HAND)` + `SwingPacket`**。
  - 结论：整个施法进程寄生在女仆本体上，与近战互斥、停下来原地施法。
- 法杖属性（`javap` 核实）：`StaffItem.defaultModifiers` 保存法杖属性；`StaffItem.getDefaultAttributeModifiers(EquipmentSlot)` 仅在 `MAINHAND` 时返回 `defaultModifiers`，其它槽走 `CastingItem`（空）。因此法杖放进任何非主手槽位都不会给女仆加属性。
- 铁魔法属性读取（反编译 `AbstractSpell`）：`getSpellPower` 读 `AttributeRegistry.SPELL_POWER` + 学派 `xxx_SPELL_POWER`；`getEffectiveCastTime` 读 `CAST_TIME_REDUCTION`；此外还有 `COOLDOWN_REDUCTION`、`MAX_MANA`、`MANA_REGEN`、`SUMMON_DAMAGE` 等。
- Iron's jar 自带 `data/irons_spellbooks/tags/items/staff.json`（6 根法杖）与 `data/irons_spellbooks/curios/slots/spellbook.json`（Curios 槽定义样例）。
- 铁魔法投射物生成方式（反编译 `irons_spellbooks-3.16.4` 核实）：铁魔法没有统一的“生成投射物”入口，每个法术在 `AbstractSpell#onCast(Level, spellLevel, LivingEntity, CastSource, MagicData)` 里自行 `new XxxProjectile(world, entity)` → `setPos(entity.getEyePosition()/entity.position()+eyeHeight)` → `shoot(entity.getLookAngle())` → `world.addFreshEntity(projectile)`。例如 `FireboltSpell` 用 `entity.getEyePosition() + (0, eyeHeight - bboxHeight*0.5, 0)`，`FireballSpell` 用 `entity.getEyePosition() + entity.getDeltaMovement() - (0, bboxHeight/2, 0)`；投射物基类 `AbstractMagicProjectile extends Projectile`。
- `SpellOnCastEvent` 只在 `AbstractSpell#castSpell(..., ServerPlayer, ...)` 里对 `ServerPlayer` 触发（L284–296），女仆走 `CastSource.MOB` 的 `onCast` 路径不会触发它，因此**不能**靠 Forge 事件改投射物起点，只能在我们自己的 `onCast` 调用外层做拦截。
- **缺口**：没有法杖槽；没有独立于女仆本体的施法进程；没有法杖渲染；没有法杖属性加成；投射物仍从女仆眼部生成。

### 1.5 TLM 扩展点（对应需求 3、4）

- 扩展发现：`AnnotatedInstanceUtil.getModExtensions()` 扫描所有模组注解，实例化 `@LittleMaidExtension` 且实现 `ILittleMaid` 的类；我们已有 `compat/MaidBladeExtension`（注册任务）与客户端 `client/BladeRenderExtension`（挂 Gecko 渲染层）。
- 饰品注册：`ILittleMaid.bindMaidBauble(BaubleManager manager)`；`BaubleManager.init()` 遍历所有扩展后调用 `bind(Item, IMaidBauble)`；`BaubleItemHandler.isItemValid` 判定 `BaubleManager.getBauble(stack) != null` —— 注册后物品即可放进女仆饰品栏。
- `IMaidBauble` 可用钩子（1.5.3 源码）：`onTick`、`onInjured(…, MutableFloat damage)`（返回 true 取消，伤害可改）、`onDeath`（返回 true 取消死亡）、`onPutOn/onTakeOff`、`onMeleeAttack`、`onRangedAttack`、`onMaidEat`、`onFavorabilityLevelChange`、`syncClient`。
- 钩子调用点：`EntityMaid` 每 tick 调 `onTick`（L493）；`doHurtTarget` 调 `onMeleeAttack`（L848）；`MaidLivingEntityEvent` 调 `onInjured`（L35）；死亡流程调 `onDeath`（L957）。由于 `AttackManager.doMeleeAttack` 绕过 `doHurtTarget`，`BladeDriver` 已在 L401–403 手动补发 `maid.getMaidBauble().fireEvent(... onMeleeAttack ...)`，所以伤害饰品挂 `onMeleeAttack` 能生效。
- TLM Curios 兼容：女仆 Curios 槽通过数据包 `data/touhou_little_maid/curios/entities/*.json` 授予（`curios.json` 含 `spellbook/scroll/ring/...`）；TLM 自己的 `CuriosContainer` 读取 Curios 所有可见槽位并分页（每页 36 格），所以新增我们自己的 Curios 槽会直接出现在女仆 Curios 界面里。
- TLM 还提供客户端 `ILittleMaid#registerMagicCastingAnimation(MagicCastingAnimationManager)`（万法皆通用来给女仆施法播动画），本期 Pod 方案不需要女仆本体播施法动作，可不接。

### 1.6 联网检索确认（用于方案选型的公开资料）

- Curios 1.20.x 官方文档：自定义槽位走数据包 `data/(namespace)/curios/slots/<id>.json`（`size/operation/order/icon/add_cosmetic/drop_rule/validators` 等字段）；给实体授槽用 `data/(namespace)/curios/entities/<file>.json`（`entities` + `slots`）；物品进槽靠标签 `data/curios/tags/items/<slot>.json`。
- Iron's 官方 Wiki：法杖（Graybeard / Artificer's Cane / Ice Staff / Pyrium Staff / Rod o' Lightning / The Blood Staff）在手持时提供法术强度、学派法术强度、冷却缩减、吟唱缩减、法力回复等；3.16 版本改动说明“学派法杖 15% 学派强度 + 5% 法术强度 + 1 条额外属性，通用法杖 10% 法术强度 + 1~2 条额外属性”。这与本地 `javap` 看到的“属性只在 MAINHAND 生效”互为印证。
- TLM 1.4.2 版本说明：饰品系统重做，饰品栏扩到 30 格，强化了饰品接口与事件机制 —— 对应源码里的 `IMaidBauble` + `BaubleManager`。
- 双刃重铸 Modrinth 页面：双刀独立连段分支、独立 VMD 动画、副手刀保持出鞘、临时刀具上下文归属刀光与 SE —— 与本模组现有 `DualWieldCompat` 做法一致。
- SlashBlade: Resharped CurseForge/Modrinth 页面：`ComboState / SlashArts` 数据驱动、刀光与 VMD 动作体系（本地反编译进一步确认 `LayerMainBlade` 与 `ComboStateRegistry` 细节）。
- 尼尔 Pod 参考：Pod 是跟随角色、自动锁定目标独立开火的支援单元（如 Pod 自动开火模式只对锁定目标生效）；NieR:Automata 的 Pod Pilot 模组把 Pod 实现为“围绕角色在可配置范围内自由悬停、独立攻击”的实体 —— 作为本期“独立进程 + 悬停渲染”的行为参考。

---

## 2. 需求 1：女仆连招表

### 2.1 数据结构

新增 `com.ripple.bladespell.combat.ComboTable`：

```java
public final class ComboTable {
    public record Step(ResourceLocation state, int minTicks, boolean finisher) {}
    public record Entry(ResourceLocation id, String langKey, List<Step> steps, boolean dualOnly) {}
    public static final ResourceLocation BASIC  = id("basic");
    public static final ResourceLocation DUAL   = id("dual");
    public static final ResourceLocation BREAK  = id("breaker");  // 可选预设：A1→A2→C
    public static final ResourceLocation ARTS   = id("arts");     // 可选预设：A1→SA（每刀后尝试 SA）
    public static List<Entry> all();
    public static Entry resolve(EntityMaid maid);       // 读持久数据 → 预设
    public static ResourceLocation stepAt(Entry e, int index, boolean dual);
    public static boolean isFinisher(ResourceLocation state);
}
```

内置预设（第一版全部用已确认安全的 SlashBlade 状态）：

| 连招 ID | 名称 | 步骤 | 说明 |
|---|---|---|---|
| `basic` | 基础三连 | `slashblade:combo_a1` → `combo_a2` → `combo_a3` | 与 0.9.2 行为完全一致，默认预设；单持/双持通用 |
| `dual` | 双刃三连 | `combo_a1` → `combo_a2` → `double_edged_reforged:dual_combo_a3` | 仅双持可选；双刃重铸重定向后的双段 A3 |
| `breaker` | 破势连段 | `combo_a1` → `combo_a2` → `slashblade:combo_c` | 用两段 0.88 系数的 C 替代 A3 收尾，适合打硬直/单体 |
| `arts` | 剑技连段 | `combo_a1` → `combo_a2` →（SA 判定优先） | 每刀都尝试 `tryArts`，不依赖 `artsEvery` 计数 |

> 92 个连段里很多带玩家输入依赖（空中连段、疾走、锁定方向等），连招表只收白名单状态，白名单变更需先在日志里实测。

### 2.2 状态与持久化

- 女仆持久数据：`maid.getPersistentData().putString("tlm_bladespell:combo", id)`；未设置时 `Config.COMBO_PRESET`（默认 `auto`：双持走 `dual`，否则 `basic`）。
- `BladeDriver.CombatState` 增加 `ResourceLocation activeCombo`，每 tick/每次推进时与 `ComboTable.resolve(maid)` 对齐；切换预设时重置 `combos[hand]=0` 并 `state.updateComboSeq(maid, none)`（避免半截连段跨表）。

### 2.3 `BladeDriver` 改造点

- `advanceCombo`：由 `MAID_COMBO[combos[hand]++]` 改为 `ComboTable.stepAt(entry, index, dual)`；`index` 到末尾后归零。
- `isComboA3` → `ComboTable.isFinisher(comboId)`（仍然包含 `slashblade:combo_a3` 与 `dual_combo_a3`；`combo_c` 不需要手动刀光，因为 `COMBO_C` 的 `tickAction` 自带 frame 2/3 的 `doSlash`，走通用 `combo.tickAction(maid)` 分支）。
- `ARTS` 预设下 `tryArts` 的触发条件改为“每次出手后”（仍受 `ARTS_COOLDOWN` 与魂量约束）。
- 双持 `dual_combo_a3` 第二段仍走副手上下文，保持不变。

### 2.4 命令与展示

- 新增 `command/BladeCommand.java`（注册到 Forge `RegisterCommandsEvent`）：
  - `/tlm_bladespell combo list`：聊天栏列出所有预设（名称 + 步骤）。
  - `/tlm_bladespell combo set <preset>`：作用于 16 格内最近剑咒女仆（或 `/tlm_bladespell combo set <preset> @e` 简化成最近女仆），写持久数据并聊天反馈。
- 可选：剑咒任务图标 tooltip 或 `TaskBladeSpell#getDescription` 里附当前预设（只读）。
- 语言键：`combo.tlm_bladespell.{basic,dual,breaker,arts}`、`command.tlm_bladespell.combo.*`。
- README 增补“女仆连招表”一节（连招名、按键/触发条件、每步伤害系数、适用单/双持、SA 插入节奏）。

---

## 3. 需求 2：拔刀剑渲染层的攻击动作

### 3.1 现状复用

- 刀光/剑技实体：A1/A2 的 `clickAction` 与 A3/SA 的手动 `doSlash` 已经在用 SlashBlade 自己的 `EntitySlashEffect` + `SlashEffectRenderer`；SA 的 `tickAction`（如次元斩、幻影剑、Drive）同样生成原生实体。此部分保留，确保每个连段步骤至少触发一次 `doSlash`（roll/系数按 `ComboStateRegistry` 配置对齐）。
- 刀身渲染：保留现有双持 VMD 增量做兜底。

### 3.2 新增：按 `motionLoc` 采样 SlashBlade VMD

- 新增 `client/SlashMotionSampler.java`：
  - 用 `BladeMotionManager.getInstance().getMotion(combo.getMotionLoc())` 取当前连段的 VMD（与 `LayerMainBlade` 同源）。
  - 时间轴换算完全复用 `LayerMainBlade` 逻辑：`elapsedMs = getMSecFromTicks(level.getGameTime() - state.getLastActionTime() + partialTicks)`，按 `combo.getTimeoutMS()` 逐段推进直到命中当前 `combo`，再按 `startFrame/endFrame/loop` 截断到 `[start, end]`，`time = start + min(span, time)`。
  - 采样 `MMD 骨骼`：`MmdVmdMotionMc`（`BladeMotionManager` 返回类型）先 `setVmd(motion)` + `updateMotion((float) time)`，然后取 `hardpointA/B`（刀身/刀鞘挂点）以及 `right arm` / `left arm`（骨骼名先按 MMD 标准名，运行时若命中不到则退回 hardpoint 矩阵路径，并打一次 `[剑咒][动作探针]` 日志）。
- `GeoLayerMaidBladeRenderer` 改造：
  - `shouldOwnRendering` 从“必须双持”放宽为：`Config.BLADE_ANIMATION && isBladeSpellTask(maid) && 主手是刀`（单持也接管；单持时副手槽无刀自然只画主手）。接管后仍由 `MaidHeldLayerMixin` 屏蔽 TLM 原生持物层。
  - `DrawState` 为左右手各保存 `Motion`；主手取主手刀的 `comboSeq`，副手取副手刀的 `comboSeq`；先试 `DualMotionSampler`（双刃重铸专属双刀 VMD），取不到再用 `SlashMotionSampler`（SlashBlade 原生单刀 VMD）。
  - 手臂骨骼驱动：在渲染层里通过 TLM 暴露的骨骼对象（现有探针日志 `[剑咒][骨骼]` 用的同一入口）按 `right arm` / `left arm` 的 VMD 增量旋转手臂骨骼；若模型骨骼名不匹配或开启 `Config.WRIST_MOTION=false`，则把增量继续乘到刀身矩阵（与现行为一致）。
  - `MaidSwingAnimMixin`：接管且手臂骨骼已由 VMD 驱动时不再强插 `swing_hand`，改为 `PlayState.STOP`，避免两套动作打架；没有 VMD 命中时回退 `swing_hand`。
- 性能：采样按实体距离裁剪（现有 64 格）、同 tick 内同实体只采样一次、`float[16]` 与矩阵复用（延续 0.7.3 热路径去分配约定）。

### 3.3 兼容与回退

- 双刃重铸在装：双持走 `dual_player_motion.vmd`（现行为），单持走 SlashBlade 原生 VMD。
- 双刃重铸不在装：`DualMotionSampler` 门面继续短路；单持依旧可用 SlashBlade VMD 动作。
- 模型包骨骼不统一：优先 arm 骨骼，失败退回 hardpoint 刀身矩阵，日志限流只打一次。

---

## 4. 需求 3：铁魔法进程独立 + 法杖槽 + Pod 渲染 + 属性加成

### 4.1 专属法杖槽（Curios 数据包）

新增资源文件：

1. 槽位类型 `data/tlm_bladespell/curios/slots/bladespell_staff.json`：

```json
{
  "replace": false,
  "size": 1,
  "operation": "SET",
  "order": 520,
  "icon": "tlm_bladespell:slot/staff_slot",
  "add_cosmetic": false,
  "drop_rule": "DEFAULT"
}
```

   贴图 `assets/tlm_bladespell/textures/slot/staff_slot.png`（32×32 法杖槽图标；Curios 默认槽图标位于 `assets/curios/textures/slot/`，自绘放本模组命名空间）。

2. 授槽给女仆 `data/tlm_bladespell/curios/entities/maid_staff.json`：

```json
{
  "conditions": [
    { "type": "forge:mod_loaded", "modid": "irons_spellbooks" }
  ],
  "entities": ["touhou_little_maid:maid"],
  "slots": ["bladespell_staff"]
}
```

3. 物品准入 `data/curios/tags/items/bladespell_staff.json`：

```json
{
  "replace": false,
  "values": ["#irons_spellbooks:staff"]
}
```

4. 可选校验器（只收 `StaffItem` 及其附属子类）：`data/tlm_bladespell/curios/validators/staff_item.json` + `compat/curios/StaffSlotValidator`（`curios:validator` 接口返回 `SlotResult` 校验；若 5.14.1 的校验器加载方式有出入，以标签为准，校验器作为增强项）。

5. TLM 侧无需改 GUI：`CuriosContainer` 读取全部 visible slots，新槽位自动出现在女仆 Curios 分页里。

### 4.2 服务端读取 + 法杖属性加成

- `compat/curios/CuriosCompat` 增加 `Optional<ItemStack> staffOf(EntityMaid)`：读 `bladespell_staff` 槽 0；`CuriosBooks` 的 `ChangeHandler` 已监听 `CurioChangeEvent`，扩展为同时调用 `StaffPodCaster.invalidateStaff(maid)`。
- 新增 `compat/irons/StaffAttributes.java`（全部铁魔法类型关在门面后，不污染主包）：
  - `sync(EntityMaid maid)`：取当前法杖（优先专属槽，其次主手法杖，便于未开槽位时兼容），比较 `ItemStack` + 物品签名，变化时先移除旧修饰符再应用新修饰符。
  - 修饰符来源：`stack.getAttributeModifiers(EquipmentSlot.MAINHAND)`（`javap` 已确认 `StaffItem` 仅 MAINHAND 返回 `defaultModifiers`，包含法术强度、学派强度、冷却缩减、吟唱缩减、法力上限/回复、召唤物伤害等）。
  - 过滤：只保留 `AttributeRegistry` 的魔法类属性（`SPELL_POWER`、各 `*_SPELL_POWER`、`COOLDOWN_REDUCTION`、`CAST_TIME_REDUCTION`、`MAX_MANA`、`MANA_REGEN`、`SUMMON_DAMAGE`、`SPELL_RESIST`、`CASTING_MOVESPEED`），过滤掉 `generic.attack_damage / attack_speed / forge:entity_reach`，避免法杖白送近战属性。
  - 应用方式：`AttributeInstance.addTransientModifier(new AttributeModifier(uuid, "tlm_bladespell:staff_slot", amount, operation))`；UUID 用固定命名空间 + 属性名派生，保证幂等；记录已应用列表，`MaidLifecycleHandler` 卸载/死亡、`StaffPodCaster.invalidateStaff`、`onTakeOff` 时全部 `removeModifier`。
  - 结果：`AbstractSpell.getSpellPower / getEffectiveCastTime` 以及冷却缩减都会自然吃到法杖属性（已从反编译确认读取的是实体属性）。
- `SpellSupport` 增加咒力上限/充能的饰品修正钩子（供需求 4 的咒咏勾玉使用）。

### 4.3 独立施法核心（Pod 进程）

把现有 `IronsCaster` 拆成两层：

- **`compat/irons/IronCastRuntime.java`（公共施法运行时）**：保留已验证过的铁魔法调用序列——`MagicData(true)`、`initiateCast(..., CastSource.MOB, SpellSelectionManager.MAINHAND)`、`onServerPreCast`、`onServerCastTick`、`onServerCastComplete`、`checkPreCastConditions`、`CONTINUOUS` 每 10 tick `onCast`、失败冷却、书缓存与三通道扫描（背包/饰品/Curios）+ 新增“法杖灌注法术优先”通道。
- **`compat/irons/StaffPodCaster.java`（独立 Pod 进程）**：新状态 `PodState`（独立于 `BladeDriver.CombatState`）：
  - 触发条件（服务端）：非客户端、存活、非坐乘、剑咒任务女仆、已装铁魔法、`Config.POD_ENABLE`、专属槽有法杖（`Config.POD_REQUIRE_STAFF` 默认 true）、咒力足够、冷却到点。**不再要求 `BladeDriver.canAttackNow`，不再 `lockSwing`，不 `maid.swing`，不停寻路**——女仆可以边挥刀边让 Pod 施法。
  - 节奏：`podCastInterval`（默认 24 tick，可配）+ 法术自身冷却 `readyAt`；每次只施一个法术。
  - 索敌：独立选目标——优先女仆当前 `maid.getTarget()`（合法且在 16 格内），否则 `BladeTargeting.findNearest(maid, Config.POD_RANGE)`；`CONTINUOUS` 类法术沿用 `shouldAIStopCasting` 否决与每 10 tick 重定向。
  - 起手：调用 `IronCastRuntime`，`aimAt(maid, target)` 后开始；因铁魔法以 `LivingEntity caster` 计算法术强度/位置，caster 仍是女仆实体（属性已由 4.2 加成），Pod 只是“独立进程 + 独立节奏”。投射物起点与朝向由 4.5 绑定到法杖头。
  - `SpellSupport.tick`：`USE_IRONS` 时改为 `StaffPodCaster.tick(maid)`；`BladeDriver.performAttackInternal` 去掉 `IronsCompat.isCasting` 的让路判断（Pod 施法不再阻塞近战）。
  - 旧 `IronsCaster` 删除或保留为薄封装（只转发 `StaffPodCaster`），`IronsCompat` 仍然是对外门面：`tick(maid)`、`forget(maid)`、`isCasting(maid)`、`invalidateBooks(maid)`、`invalidateStaff(maid)`、`staffOf(maid)`。

### 4.5 铁魔法投射物起点绑定到法杖

目标：所有由女仆 Pod 施放产生的铁魔法投射物，出生位置 = 法杖头（Pod 手持法杖的顶端，与 4.4 渲染位置同一套坐标），初速度方向 = 法杖头 → 瞄准点（目标实体中心或女仆视线落点），而不是女仆眼部。

1. **统一法杖位姿 `compat/irons/StaffPodPose.java`（服务端/客户端共用，不引用任何客户端类）**：
   - `hoverPoint(EntityMaid maid)`：以女仆脚底为原点，按 `maid.yBodyRot` 旋转的局部偏移 `(右 0.34, 上 1.15, 后 0.18)`，对应 4.4 渲染层里法杖的悬停基点；渲染层直接调用同一个方法，保证画出来的法杖与投射物起点完全重合。
   - `tip(EntityMaid maid, Vec3 aimPoint)`：`hoverPoint` 沿“法杖头朝向”前移 `±0.45` 格（法杖长度的一半，按法杖缩放 `Config.POD_SCALE` 等比）；法杖头朝向 = `aimPoint - hoverPoint` 归一化（无目标时用女仆视线方向）。
   - `aimPoint(EntityMaid maid, LivingEntity target)`：有目标取 `target.getBoundingBox().getCenter()`；无目标取 `maid.getEyePosition().add(maid.getLookAngle().scale(16))`（或 `CastingMobAimingData` 正在使用的瞄准点，保持与 `aimAt` 一致）。

2. **`onCast` 捕获窗口 `compat/irons/StaffProjectileRedirector.java`**：
   - `IronCastRuntime` 在调用 `spell.onCast(world, level, maid, CastSource.MOB, magicData)` 前后包一层：`StaffProjectileRedirector.begin(maid, tip, aimPoint)` → `try { spell.onCast(...) } finally { StaffProjectileRedirector.end(); }`。`CONTINUOUS` 法术每 10 tick 的 `onCast`、`LONG/INSTANT` 收尾的 `onCast` 都经过这层包装。
   - 内部用 `ThreadLocal<Capture>`（服务端单线程 tick，`try/finally` 保证异常也不残留）；订阅 Forge `EntityJoinLevelEvent`（仅 `!event.getLevel().isClientSide()` 且 `capture != null` 时处理）。
   - 判定是否改道：
     - 实体必须是投射物：`event.getEntity() instanceof Projectile`（覆盖 `AbstractMagicProjectile` 全部子类、原版 `AbstractArrow`/`Fireball` 等）；
     - 归属匹配：`projectile.getOwner() == capture.maid` 或 `getOwner() == null`；
     - 位置护栏：改道前实体位置距女仆眼部 ≤ 2.5 格（防止把“生成在目标脚下/目标身上的投射物型法术”误传送到法杖）；不满足则跳过并记一次 debug 日志。
   - 改道动作：
     - `entity.setPos(tip)`，同时把旧位置同步成 tip（避免客户端首帧从女仆眼部插值拉出一条拖尾）；
     - 若实体已有初速度（`deltaMovement.lengthSqr() > 1e-6`）：`speed = 原速度长度`，`dir = aimPoint - tip` 归一化（退化时用 `maid.getLookAngle()`），`entity.setDeltaMovement(dir.scale(speed))`，并按 `dir` 重算 `yRot/xRot` 及 `yRotO/xRotO`；
     - 若原速度为 0（原地生成型投射物）：只改位置不改速度；
     - 多投射物同一 tick 生成（飞弹连发等）：每个都从 tip 发出，后续可加垂直方向 0.06 格的扇形偏移，第一版允许重叠。
   - 调试日志：`debug=true` 时每个被改道实体打印一行 `[剑咒] Pod投射物改道：实体=类名 起点=(x,y,z) 速度=... 目标=...`；每个施法最多打印一次汇总，避免刷屏。

3. **与瞄准系统的衔接**：
   - 现有 `IronsCaster.aimAt` 通过 `maid.getLookControl().setLookAt(target, 30F, 30F)` 让女仆转头瞄准；Pod 独立施法保留这套转向（不影响女仆近战），但投射物速度/朝向不再依赖 `entity.getLookAngle()`，而是用 `aimPoint - tip`，因此即使女仆模型朝向略有偏差，投射物仍从法杖头飞向目标。
   - 连续光束类（`Ray of Siphoning` 等非实体、每 tick 从 `entity.getEyePosition()` 射线判定的法术）不属于“投射物”，第一版不改起点；如后续需要，再评估在 `IronCastRuntime` 的 `continueCasting` 外层临时重定向 `getEyePosition`（不优先做，因为会波及渲染与 AI 视线）。

4. **不采用的方案**：
   - mixin `Entity#getEyePosition()/getLookAngle()`：影响该实体所有调用方（渲染、AI、其他模组），ThreadLocal 作用域也容易与客户端渲染线程冲突，风险远高于收益；
   - 给每个法术单独 mixin 注入 `onCast`：铁魔法有上百个法术类，枚举不可维护；
   - 依赖 `SpellOnCastEvent`：源码已确认只对 `ServerPlayer` 触发。
- 配置段 `pod`（COMMON）：
  - `enableStaffPod`（true）
  - `requireStaffSlot`（true；false 时退回旧行为：扫书即施法、主手施法）
  - `podCastInterval`（24 tick）
  - `podRange`（16.0）
  - `podUseImbuedStaffSpell`（true）
  - `podBindProjectileOrigin`（true；关闭后投射物起点回到女仆眼部，便于对照排查）
  - `podFollowRange`（渲染/同步用，默认 32）
  - `podScale`（0.6）

### 4.4 Pod 渲染（客户端把法杖画出来）

- 同步：新增 `network/PodSyncPacket`（服务端 → 追踪该女仆的客户端；触发点：法杖槽变化、开始/结束施法、进服/开始追踪）。包体：`entityId`、`ItemStack staff`、`int podState`（0=无、1=待机悬停、2=施法中、3=冷却闪烁可选）、可选 `float aimYaw/aimPitch`。客户端存 `client/StaffPodClientState`（`Map<UUID, …>`，`ClientLifecycle` 在实体移除/登出时清理）。
- 新渲染层 `client/GeoLayerMaidStaffPodRenderer`（在 `BladeRenderExtension.addAdditionGeckoMaidLayer` 中与刀身层一起挂载，只对剑咒任务女仆渲染）：
  - 取客户端缓存的法杖 `ItemStack`；空则不画。
  - 位置：以女仆模型为基准（世界坐标/模型空间按 TLM Gecko 模型约定转换，复用现有刀身层里已验证的坐标基准）：右肩后上方悬停，`y = 1.15 + 0.06*sin(age*0.12)`，`x = 0.34*cos(age*0.05)`，`z = -0.28`，随 `ageInTicks` 缓慢环绕；施法状态时法杖朝目标方向倾斜、并加附魔光效或铁魔法颜色粒子（客户端 `level.addParticle`，带限流）。
  - 渲染：`ItemRenderer.renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, poseStack, buffer, level, seed)`，缩放 `0.55~0.65`、前倾 15–25°；`PyriumStaffItem` 等带 BEWLR 的法杖由原版 `ItemRenderer` 走 `initializeClient` 自定义渲染，无需特殊处理。
  - 性能：64 格外跳过；`poseStack` push/pop 成对；不每帧 new 对象（延续现有热路径去分配约定）。
- 可选：施法瞬间在法杖头位置放 3–5 个 `Enchantment`/法术学派颜色粒子，增强“Pod 在施法”的观感。

---

## 5. 需求 4：4 个女仆专属饰品（2 生存 + 2 伤害）

### 5.1 注册方式

- `item/ModItems.java`：`DeferredRegister<Item>` 注册 4 件物品（`Item.Properties().stacksTo(1)`，稀有度可选 `UNCOMMON`/`RARE`）。
- `MaidBladeExtension` 增加：

```java
@Override
public void bindMaidBauble(BaubleManager manager) {
    manager.bind(ModItems.SOUL_LANTERN_CHARM.get(), new SoulLanternCharmBauble());
    manager.bind(ModItems.TOKOYO_OMAMORI.get(), new TokoyoOmamoriBauble());
    manager.bind(ModItems.BLADESOUL_MAGATAMA.get(), new BladeSoulMagatamaBauble());
    manager.bind(ModItems.SPELLSONG_MAGATAMA.get(), new SpellSongMagatamaBauble());
}
```

- 注册后自动可放进 TLM 女仆 30 格原生饰品栏（`BaubleItemHandler.isItemValid` 判定），无需 Curios 标签或额外数据包。
- 资源：4 张 16×16 物品贴图、4 条 `zh_cn/en_us` 名称与 tooltip、4 个合成配方（如 TLM 御币/铁魔法墨汁/拔刀剑耀魂碎片/紫水晶等，具体配方实现阶段定稿）；创造模式标签页放在本模组新建的 `tlm_bladespell` 页签或 TLM 页签下。

### 5.2 四件饰品设计（全部只挂在已确认的 `IMaidBauble` 钩子上）

| 类别 | 物品 ID | 名称 | 钩子 | 效果（第一版数值） |
|---|---|---|---|---|
| 生存 1 | `soul_lantern_charm` | 魂灯护符 | `onDeath` | 免死一次：冷却 120s；触发条件为主手刀当前耀魂 ≥ 30（不足则消耗 60 点咒力替代，两者都不够则不触发）；触发后回复 30% 最大生命，清除燃烧/中毒并给 3s 抗性提升 I；冷却用物品 NBT 存 `getGameTime()`。 |
| 生存 2 | `tokoyo_omamori` | 常世御守 | `onInjured` + `onTick` | 单次受击伤害 ≥ 最大生命 25% 时，伤害 ×0.75（`MutableFloat` 直接改），并在 40 tick 内分次回复所减伤害的 60%，冷却 160 tick；脱战（8s 未受击）每 40 tick 回 1% 最大生命。 |
| 伤害 1 | `bladesoul_magatama` | 剑魂勾玉 | `onMeleeAttack` + `onTick` | 每命中 4 次（计数存 `ItemStack` NBT），下一次命中追加一次 SlashBlade 刀光 `AttackManager.doSlash(maid, -10F + 随机角, false, false, 0.44F)`（走 `EntitySlashEffect` 原生渲染），并为该饰品当前主手刀额外 +3 耀魂；计数在脱战 60 tick 或换手时清零。 |
| 伤害 2 | `spellsong_magatama` | 咒咏勾玉 | `onPutOn`/`onTakeOff`/`onTick` + Pod 查询 | 佩戴期间给女仆常驻临时属性：`SPELL_POWER +0.15`、`COOLDOWN_REDUCTION +0.10`（`AttributeInstance.addTransientModifier`，用 `onTick` 低频校验幂等，脱戴/死亡清理）；同时 `StaffPodCaster` 检测到该饰品时施法间隔 ×0.8。 |

> 说明：`BladeDriver` 已在每次拔刀剑命中后手动补发饰品 `onMeleeAttack`（0.9.x 既有逻辑），伤害 1 不需要再改攻击链；`onInjured/onDeath` 由 TLM 自身事件派发，无需 mixin。饰品属性不直接改 `Config` 全局值。

### 5.3 饰品与“女仆专属”的边界

- 4 件物品都是 TLM `IMaidBauble`，玩家无法装备，只有女仆饰品栏能放 —— 天然满足“女仆专属”。
- 若后续想兼容 Curios，可在数据包里把它们加入 `charm` 标签并监听 Curios 变更（不在本期范围）。

---

## 6. 里程碑与改动清单

| 里程碑 | 内容 | 主要文件（新增以 + 标注） | 验收方式 |
|---|---|---|---|
| 0.10.0-A 连招表 | `ComboTable` + 4 预设 + 命令 + 语言/README | +`combat/ComboTable.java`、+`command/BladeCommand.java`、`BladeDriver`、`Config`、`zh_cn/en_us.json` | dev 冒烟；真机 `/tlm_bladespell combo list/set`，日志确认连段序列切换与 SA 节奏 |
| 0.10.0-B 渲染动作 | `SlashMotionSampler` + 单持接管 + 手臂骨骼驱动 + `swing_hand` 回退 | +`client/SlashMotionSampler.java`、`GeoLayerMaidBladeRenderer`、`DualMotionSampler`、`MaidSwingAnimMixin` | 真机截图/录屏：单持与双持各打一套三连 + SA，看挥砍动作与刀光；`[剑咒][动作探针]` 日志 |
| 0.10.0-C 法杖 Pod | 槽位数据包、属性复制、`IronCastRuntime`/`StaffPodCaster` 拆分、投射物起点改道、同步包、Pod 渲染层 | +`data/tlm_bladespell/curios/slots/bladespell_staff.json`、+`data/tlm_bladespell/curios/entities/maid_staff.json`、+`data/curios/tags/items/bladespell_staff.json`、+`assets/tlm_bladespell/textures/slot/staff_slot.png`、+`compat/irons/IronCastRuntime.java`、+`compat/irons/StaffPodCaster.java`、+`compat/irons/StaffPodPose.java`、+`compat/irons/StaffProjectileRedirector.java`、+`compat/irons/StaffAttributes.java`、+`client/GeoLayerMaidStaffPodRenderer.java`、+`client/StaffPodClientState.java`、+`network/PodSyncPacket.java`、`IronsCaster`/`IronsCompat`/`SpellSupport`/`CuriosCompat`/`CuriosBooks`/`BladeDriver`/`BladeRenderExtension`/`ClientLifecycle`/`MaidLifecycleHandler`/`Config` | 女仆 Curios 界面出现法杖槽且只收法杖；放法杖后日志打印属性修饰符；近战挥刀同时 Pod 独立施法（无锁刀/停步/挥手）；画面可见悬停法杖；火球/火弹等投射物从法杖头出现并飞向目标（日志 `Pod投射物改道`）；换下法杖属性移除 |
| 0.10.0-D 饰品 | 4 件物品 + 4 个 `IMaidBauble` + 贴图/配方/语言 + 创造标签页 | +`item/ModItems.java`、+`item/bauble/*.java`、+`assets/tlm_bladespell/textures/item/*.png`、+`data/tlm_bladespell/recipes/*.json`、+创造标签页类、`MaidBladeExtension`、`Config` | 放进女仆饰品栏后逐项触发：免死一次、重击减伤回复、第 4 刀追刀光、法杖属性+Pod 提速；脱戴无残留属性 |

构建与部署沿用现有流程：`.\build.ps1 build *> build-0xx.log` → 旧 jar 移入 `mods-disabled` → 新 jar 复制进实例 `mods\` → 用户真机实测 → 按 GBK 读 `logs\latest.log` 核对日志探针。

---

## 7. 风险与注意点

1. **Curios 槽图标路径**：Curios 槽图标按 `assets/<namespace>/textures/slot/<path>.png` 解析（铁魔法样例为 `curios:slot/spellbook_slot`）；如果实测图标空白，先核对贴图路径与 `icon` 字段。
2. **TLM 模型包手臂骨骼名不统一**：VMD 手臂驱动必须提供 hardpoint 刀身矩阵回退；对不匹配的模型包不做强制，避免二次出现“刀飘/刀不显示”。
3. **投射物改道的边界**：铁魔法投射物由各法术 `onCast` 自行 `world.addFreshEntity`，改道依赖 `onCast` 同步窗口 + `EntityJoinLevelEvent` 捕获，因此必须保留“距女仆 ≤ 2.5 格 + 归属匹配 + `instanceof Projectile`”三重护栏，防止误伤生成在目标处的实体型法术；多投射物/延迟生成（如飞弹逐个延迟加入世界）若不在同一 tick 加入，需要后续用“同施法 ID 的延迟窗口”扩展（第一版先记录 debug 日志观察实际法术覆盖情况）。连续光束类法术（虹吸射线等）为非实体射线，本期不改起点。
4. **属性修饰符清理**：`StaffAttributes` 与咒咏勾玉的所有临时修饰符必须在女仆卸载、死亡、饰品更换、法杖更换时移除，防止重复叠加；统一走 `UUID` 幂等移除。
5. **Pod 与万法皆通/其他施法模组并存**：`StaffPodCaster` 只挂在剑咒任务的 `SpellSupport.tick` 下，不处理非剑咒女仆；`IronsCompat` 门面不出现 `io.redspace.*` 类型，保证没装铁魔法时类加载安全。
6. **渲染性能**：VMD 采样与 Pod 渲染沿用 64 格裁剪、同实体每帧只算一次、热路径不新建对象；`MaidSwingAnimMixin` 与 VMD 驱动不要同时生效。
7. **版本/文档同步**：bump `gradle.properties`、`mods.toml`、`README.md`、`CHANGELOG.md`、`PUBLISHING.md`；带 SPDX 头。

---

## 8. 参考资料（联网）

- Curios 1.20.x 自定义槽位（槽位类型字段）：https://docs.illusivesoulworks.com/curios/slots/slot-register
- Curios 1.20.x 槽位数据包示例：https://docs.illusivesoulworks.com/1.20.x/curios/slots/datapack-example
- Curios 1.20.x 给实体授槽：https://docs.illusivesoulworks.com/1.20.x/curios/slots/entity-register
- Curios 1.20.x 物品进槽标签与校验器：https://docs.illusivesoulworks.com/1.20.x/curios/items/assign-slots
- Iron's Spells n Spellbooks 法杖与法术书属性：https://iron.wiki/spellbooks/
- Iron's Spells n Spellbooks 更新日志（Staff Balance 段）：https://iron.wiki/changelog/
- Touhou Little Maid 1.4.2 更新说明（饰品系统重做、30 格饰品栏、接口与事件机制）：https://modrinth.com/mod/touhou-little-maid/version/1.4.2-forge+mc1.20.1
- double edged reforged（双刃重铸）机制说明：https://modrinth.com/mod/slashbladedouble-edged-reforged
- SlashBlade: Resharped：https://www.curseforge.com/minecraft/mc-mods/slashblade-resharped
- NieR:Automata Pod Pilot（Pod 悬停/独立支援的参考实现描述）：https://www.nexusmods.com/nierautomata/mods/860
- NieR:Automata Pods 能力概述（跟随/自动锁定/独立开火）：http://www.shturl.cc/21d25316c10200ebdfe75a4125c7d4ec