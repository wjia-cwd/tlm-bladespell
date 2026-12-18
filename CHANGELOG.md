# Changelog

## 2.6.1（2026-12-18）— 修复 Pod 被主手 NBT 变化反复重置与勾玉日志刷屏

**修复**
- `MaidSpellBookWatcher.onEquipmentChange` 只在主手**物品本身**变化时调用 `PodCompat.invalidateWeapon`：拔刀剑的连段/杀敌/耀魂等 NBT 在战斗中每 tick 变动会触发 Forge `LivingEquipmentChangeEvent`，原逻辑把它当换武器，每 tick 清空 Pod 状态。日志表现为长吟唱法术（如 `dragon_breath` 110 tick）连续重复起手 9 次、每次扣 7 咒力却从不完成，`Pod 法杖属性生效` 与 `Pod 待命` 也每 tick 刷屏。
- `StaffAttributes.sync` 改为比较实际要复制的铁魔法属性集合（属性、UUID、数值、操作）而不是整份 `ItemStack` NBT；法杖 NBT 变动不再触发每 tick 摘挂属性与日志。
- `BladeSpellBaubleEffects.ensureModifier` 在旧修饰符不存在且目标值为 0 时直接返回 `false`；修复吟唱速度加成为 0 时 `changed` 恒为 true、刃咏勾玉日志每 10 tick 重复输出的问题。

**其他**
- 版本号 2.6.1。

## 2.6.0（2026-12-18）— 二期 F：剑咒互通勾玉（玩家 / 女仆通用）

**新增**
- **刃咏勾玉**（`bladechant_magatama`）：按手持拔刀剑强化铁魔法属性——法术强度 `+攻击力×3%`（上限 45%）、吟唱速度（施法时间缩减）`+精炼×0.5%`（上限 25%）、冷却缩减 `+杀敌×0.02% + 耀魂×0.005%`（上限 20%）。
- **咒刃勾玉**（`spellblade_magatama`）：按当前法术强度、吟唱速度、冷却缩减「超过 100% 基准的部分」合计的 50% 提升 `slashblade:slashblade_damage` 拔刀剑伤害倍率（上限 +60%）。
- **玩家 Curios 佩戴**：新增 `bladespell_bauble`（剑咒饰品，2 格）玩家槽位、物品标签与中英文槽位名；通过 Curios `ICurioItem` 注册，穿上 / 每 10 tick / 卸下与女仆共用同一套结算。
- **女仆饰品栏佩戴**：`MaidBladeExtension` 绑定两件 `IMaidBauble` 适配器（共 6 件），效果同样每 10 tick 对账。
- **女仆伤害倍率属性**：在 `EntityAttributeModificationEvent` 中给 `touhou_little_maid:maid` 补挂 `slashblade:slashblade_damage`（SlashBlade 原版只给玩家挂），咒刃勾玉与 SlashBlade 倍率才能对女仆生效。
- 补齐 16×16 像素贴图、物品模型、工作台配方（分别由剑魂勾玉 / 咒咏勾玉升级）、Curios 槽位图标、中英文语言与创造标签页条目；两件饰品 tooltip 标明玩家/女仆双端可用。

**说明**
- 两件饰品均软依赖铁魔法：未安装铁魔法时仍可佩戴，但法强/吟唱/冷却相关转换不生效。
- 刃咏勾玉主手优先、主手非拔刀剑时回退副手读取；所有属性修饰符使用固定 UUID 瞬时挂载，数值变化才重建，脱戴/死亡/未持刀自动清理。

## 2.5.3（2026-12-18）— 2.5.x 全量体检与优化

**修复**
- Pod 生命周期补齐：任务切走、坐下/骑乘、主手换下拔刀剑、`enableSpells=false`、Pod 关闭或 `useIronsSpellbooks=false` 时，自动收起当前 Pod 分支、摘除铁魔法法杖属性并向客户端广播 `STATE_HIDDEN`，不再残留悬浮武器/施法姿态；玩家开始追踪非激活女仆时也补发隐藏状态。
- 换武器监听收窄：主手切换调用 `PodCompat.invalidateWeapon` 收起旧 Pod；护甲/副手变化不再无谓清空法术书缓存；背包/饰品/捡取事件统一走 `PodCompat.invalidateBooks`。
- 弓/弩 Pod 瞄准方向退化（向量长度近 0）时改为先判定再扣箭，不再白白消耗箭矢。
- 退出存档时同时清空 `GeoLayerMaidBladeRenderer` 的渲染状态表，避免跨世界残留。
- 启动日志「Pod 当前模式」推迟到 `ModConfigEvent` 配置加载后输出，避免铁魔法环境提前读取配置触发 `Cannot get config value before config is loaded`。

**优化**
- VMD 采样器缓存 `hardpointA` 骨骼索引，热路径不再每帧按名称查找。
- `BladeDriver.tryArts` 复用静态 SA 档位数组，避免每刀分配数组。
- 法杖 Pod 渲染层复用局部 `Minecraft` 实例，避免重复 `getInstance()`。

**其他**
- 版本号 2.5.3。

## 2.5.2（2026-12-18）— 再次修正 TaCZ 版本范围（实际 mod 版本无 `1.20.1-` 前缀）

**修复**
- 2.5.1 把下限写成 `[1.20.1-1.1.8-hotfix,)`，但 TaCZ 的 `mods.toml` 使用 `${file.jarVersion}`，实际向 Forge 报告的版本是 `1.1.8-hotfix`（无 `1.20.1-` 前缀）；`1.20.1-1.1.8-hotfix` 仍比 `1.1.8-hotfix` 大，加载继续被拒（日志：`Expected range: '[1.20.1-1.1.8-hotfix,)' Actual version: '1.1.8-hotfix'`）。
- 下限改为 `[1.1.8-hotfix,)`；版本号 2.5.2。

## 2.5.1（2026-12-18）— 修复 TaCZ 版本范围拒绝 1.1.8-hotfix

**修复**
- `mods.toml` 的可选 `tacz` 依赖下限写成 `[1.20.1-1.1.8,)`，而 Forge/Maven 版本比较把 `1.1.8-hotfix` 视为 `1.1.8` 之前的预发布版本，导致真实 TaCZ `1.1.8-hotfix` 被拒绝加载（`Mod tlm_bladespell only supports tacz 1.20.1-1.1.8 or above; Currently, tacz is 1.1.8-hotfix`）。下限改为 `[1.20.1-1.1.8-hotfix,)`，兼容当前编译目标 `tacz-1.20.1-1.1.8-hotfix.jar` 及更高版本。
- 版本号 2.5.1。

## 2.5.0（2026-12-18）— 二期 E：多类型 Pod（弓弩 / 枪械；铁魔法缺席时自动切换）

**新增**
- **三种 Pod 按环境自动选择**（`PodCompat#tryTickPod`，主入口仍在 `SpellSupport` 的 Pod 分支）：
  - 装了铁魔法且 `useIronsSpellbooks=true`：原有铁魔法法杖 Pod；
  - 没装铁魔法、装了永恒枪械工坊（TaCZ）：**枪械 Pod**（`TaczGunPodCaster`）；
  - 没装铁魔法、也没装 TaCZ：**弓/弩 Pod**（`RangedPodCaster`）；
  - Pod 被 `enableStaffPod=false` 关闭（或装了铁魔法但关闭铁魔法法术层）时才退回内置四法术。
- **专属槽通用化**：女仆 Curios 槽 `bladespell_staff` 不再只在装铁魔法时授予，未装铁魔法也会出现，显示名改为「法杖 / Pod 武器」；物品标签接受 `#irons_spellbooks:staff`、`minecraft:bow`、`minecraft:crossbow` 以及可选的 `tacz:modern_kinetic_gun`（缺失物品用 `required:false` 兜底，不在日志里报未知物品）。铁魔法环境下仍只认法杖，弓弩/枪械放进去不会触发法杖 Pod。
- **弓/弩 Pod**：悬停武器复用 `PodSyncPacket`/`StaffPodClientState`/`GeoLayerMaidStaffPodRenderer`。独立索敌并拉弓/上弦（弓 20 tick；弩 25 - 5×快速装填，最低 5 tick），从女仆可用背包消耗箭矢（箭/光灵箭/药水箭，药水箭会带效果）；箭矢起点绑定 Pod 尖端。
  - 附魔识别：**力量**（额外伤害 `0.5×等级 + 0.5`）、**冲击**（击退等级）、**火矢**（点燃 100 tick）、**无限**（背包至少有一支箭时不消耗；仅弓）、**多重射击**（弩一次 3 箭 ±10°）、**穿透**（穿透等级）、**快速装填**（弩蓄力缩短）、**耐久**（仅在 `podRangedDurability=true` 时按原版概率减耐久）；光灵箭额外 +2 基础伤害。
- **枪械 Pod（TaCZ 软依赖）**：新增 `TaczCompat` 门面（不出现任何 `com.tacz.*` 类型，TaCZ 缺席时不触发类加载）+ `TaczGunPodCaster`。直接调用 TaCZ 的 `IGunOperator.fromLivingEntity(maid)`（TaCZ Mixin 把操作器注入所有 LivingEntity），复用 `draw → shoot` 流程，弹匣、射速、散射/后坐力、配件、换弹、拉栓、过热与背包弹药全部按枪械原始数据结算；女仆背包通过 TLM 的 `ITEM_HANDLER` 能力供 TaCZ 消耗弹药。Pod 自动瞄准目标并受 `podCastInterval` 之外的枪械自身冷却限制；装填/拉栓由 TaCZ 自带的 LivingEntity tick 推进。
- **事件与生命周期统一**：新增始终注册的 `PodEvents`（玩家开始追踪女仆时按当前分支补发 Pod 同步，替代原 `IronsPodEvents#onStartTracking`）；`PodCompat` 统一转发 `forget`/`invalidateWeapon`/`invalidateBooks`/`syncToPlayer`，`MaidLifecycleHandler` 与 `CuriosBooks.ChangeHandler` 改为调用它。
- **渲染**：悬停渲染器按背包/槽位物品通用渲染法杖/弓弩/枪械；附魔粒子只在铁魔法法杖物品（`#irons_spellbooks:staff`）瞄准时生成，弓/弩/枪械不喷魔法粒子。
- **配置**：`podCastInterval` 同时作为弓弩 Pod 两箭之间的最短周期；`podRequireStaffSlot=false` 仍兼容回退主手对应武器；新增 `podRangedDurability`（默认 `false`，弓/弩 Pod 每次射击不消耗耐久，避免女仆无法修弓导致爆掉）。
- **构建与元数据**：新增 `libs/tacz-1.20.1-1.1.8-hotfix.jar` 作为 compileOnly 依赖（`fg.deobf`），不在运行时打包；`mods.toml` 增加可选 `tacz` 依赖 `[1.20.1-1.1.8,)`；版本号 2.5.0。

**已知待实测**
- 无铁魔法环境的弓弩 Pod、TaCZ 环境的枪械 Pod 均需真机验证；开发服务器冒烟测试在无铁魔法/无 TaCZ 环境启动到 `Done`，未出现本模组启动异常（Curios 无法在 dev 映射环境加载，槽位数据需真机确认）。

## 2.4.2（2026-12-18）— 常世御守改为常驻减伤

**调整**
- 常世御守移除「单次受击 ≥ 最大生命 25%」的重击门槛与 160 tick 冷却，改为**每次受击常驻减伤 25%**（伤害 ×0.75）。
- 减免部分的 60% 仍会在 40 tick 内分次回复；脱战 8 秒后每 40 tick 回 1% 最大生命的自愈保留。
- 同步更新中英文物品 tooltip 与日志标记（`常世御守常驻减伤`）。

## 2.4.1（2026-12-18）— 二期 D 实测首轮修复

**修复**
- 咒咏勾玉的 `onTakeOff`/`onDeath` 清理未做客户端侧判断，女仆死亡/饰品移除时服务端与客户端（Render thread）都会执行一次属性移除并重复打印日志；现在清理只在服务端执行。
- 常世御守补充受击调试点：每次 `onInjured` 打印本次伤害与 25% 最大生命重击线（未达线也会记录），重击减伤进入冷却时打印剩余 tick，便于实测确认 `onInjured` 是否触发以及单次伤害是否达到重击线。

## 2.4.0（2026-12-18）— 二期 D：4 个女仆专属饰品

**新增**
- **魂灯护符**（`soul_lantern_charm`，生存）：`onDeath` 免死一次，冷却 120 秒。触发优先扣主手刀 30 耀魂，不足则扣 60 咒力，两者都不够不触发；触发后回复 30% 最大生命、清除燃烧/中毒并给 3 秒抗性提升 I。
- **常世御守**（`tokoyo_omamori`，生存）：单次受击 ≥ 最大生命 25% 时伤害 ×0.75，冷却 160 tick；被减免伤害的 60% 在 40 tick 内分次回复；8 秒未受击后每 40 tick 回 1% 最大生命。
- **剑魂勾玉**（`bladesoul_magatama`，伤害）：每第 4 次近战命中追加一次原生 `AttackManager.doSlash` 刀光（`-10° + 随机角`、comboRatio 0.44），并为当前主手刀额外 +3 耀魂；计数存物品 NBT，脱战 60 tick 或主手刀变化清零。
- **咒咏勾玉**（`spellsong_magatama`，伤害）：佩戴期间挂常驻临时属性 `irons_spellbooks:spell_power +0.15`、`cooldown_reduction +0.10`（固定 UUID、`onTick` 20 tick 幂等补挂、脱戴/死亡清理）；`StaffPodCaster` 检测到佩戴时间隔 ×0.8。
- 四件饰品全部绑定 TLM 原生 `IMaidBauble`（`MaidBladeExtension#bindMaidBauble`），只能放进女仆饰品栏；补齐 16×16 贴图、物品模型、四个工作台配方、中英文名称/ tooltip 与「女仆：剑咒」创造标签页。
- `StaffPodCaster` 冷却计算接入铁魔法 `cooldown_reduction` 属性（与铁魔法 `Utils.applyCooldownReduction` 同公式），此前只复制到女仆属性却未被 Pod 读取；现在法杖属性与咒咏勾玉的冷却缩减都会实际作用于 Pod 法术冷却。
- 版本号 2.4.0。

## 2.3.3（2026-12-17）— 双持 NATIVE 副手 SA / SE 修复后的 SA 主副手轮转

**修复**
- **双持只释放单一 SA**：NATIVE 双持改为「轮转权」调度：`nextArtsHand` 记录下一次优先出 SA 的手，成功释放一次立即切到另一只手，实现主手→副手→主手→副手循环；不再让两只手各自按 `attackCount` 错峰独立抢冷却，避免一只手的 SA 连续刷屏而另一只手长期轮不到。
- **星幻 `x_drive_ex` 在特定连段相位 `doArts` 返回 none**：轮到的手有 SA、有魂且不在冷却但四档 `doArts` 均返回 none 时，下一刀立即重试（`artsRetryNext`），不再等 `artsEvery=4` 的整周期，避免永远卡在 `dual_combo_sky_2` 等同一相位。
- 兜底：轮到的手无 SA / 魂不足时允许另一把刀救场；连续 6 次 `doArts` none 也允许另一只手救场，但轮转权仍保留给原来那只手，下次仍优先它，正常时保持严格主副交替。
- 版本号 2.3.3。

## 2.3.2（2026-12-17）— 双持 NATIVE 模式副手刀 SA / SE 补发

**修复**
- **副手刀 SA 不触发**：NATIVE 双持统一由主手驱动 `dual_*` 连段后，`pickSwingSlot` 恒为主手，原 `tryArts` 只对主手状态调用，副手刀的 `state.getSlashArts()` 从不参与判定；现按错峰节奏（每 `combat.artsEvery` 刀里主手占 0 位、副手占中间位；`artsEveryHit` / `artsEvery=1` 时按奇偶交替）在 `DualWieldContext(OFFHAND)` 上下文里调用 `tryArts`，SA 状态写入副手 `BladeState` 并交给 `tickCombo(OFFHAND)` 推进，魂消耗/冷却/连招日志均归属副手刀。
- **副手刀 SE 不触发**：`AttackHelper.handleEnchantmentsAndDurability` 只对 `attacker.getMainHandItem()` 调 `ItemSlashBlade#hurtEnemy`，导致 `SlashBladeEvent.HitEvent` 只落在主手刀；NATIVE 双持每次真实命中后，额外在副手上下文里为副手刀补发一次 `HitEvent`（同时挂副手攻击属性，便于 SE 计算伤害），不重复扣血、不重复扣耐久；SE 修改的刀状态会写回 tag 快照并在 swing 末尾统一同步装备。
- 调试日志新增 `[剑咒] 副手 SE 命中派发`（仅 `debug=true` 且副手刀带有 SE 时打印），可配合 `[剑咒] SA 释放（副手）` 一起验收。
- 版本号 2.3.2。

## 2.3.1（2026-12-17）— 铁魔法依赖对齐 3.15.x（3.15.4）

**修复 / 兼容**
- **《涟漪之篇》启动崩溃**：2.3.0 的 `mods.toml` 把可选铁魔法依赖范围写成了 `[1.20.1-3.16.0,)`，在铁魔法 3.15.4 环境中被 Forge 预加载阶段直接拒绝，报错 `Mod tlm_bladespell only supports irons_spellbooks 1.20.1-3.16.0 or above`；已把范围放开为 `[1.20.1-3.15.0,)`。
- **编译依赖降到 3.15.4**：`build.gradle` / `libs` 改以《涟漪之篇》实际环境里的 `irons_spellbooks-1.20.1-3.15.4.jar` 编译（3.16.4 旧 jar 归档到 `libs/_archive-iron-3.16.4/`）；已核对 `AbstractSpell`、`MagicData`、`ISpellContainer`、`SpellSlot/SpellData`、`CastingMobAimingData`、`SpellSelectionManager`、`StaffItem` 与 `AttributeRegistry` 的签名在 3.15.4 与 3.16.4 间保持兼容，源码无需逻辑改动。
- 3.15.x 不需要 Iron's Lib；3.16.x 仍按原样需要 Iron's Lib 2.4.0。
- 版本号 2.3.1。

## 2.3.0（2026-12-17）— 二期 C：铁魔法法杖 Pod（独立施法进程）+ 2.2.2 全量体检修复

**新特性（二期 C）**
- **专属 Curios 法杖槽 `bladespell_staff`**：数据包为女仆授予 1 格法杖槽（受 `forge:mod_loaded irons_spellbooks` 条件控制），物品标签引用 `#irons_spellbooks:staff` 并附带空标签兜底避免无铁魔法环境 datapack 报错；新增 16×16 法杖槽图标 `textures/slot/staff_slot.png` 与中英文槽位名「法杖 / Staff」。
- **独立施法进程（类尼尔 Pod）**：新增 `StaffPodCaster`，自己维护 `MagicData`、吟唱状态、冷却与索敌，不调用 `lockSwing`、不停寻路、不触发 `maid.swing()`；女仆可一边近战挥刀、一边由法杖独立施放铁魔法。支持法杖灌注法术优先（`podUseImbuedStaffSpell=true`），否则回退到背包/TLM 饰品栏/Curios 法术书与卷轴；施法间隔 `podCastInterval`（默认 24 tick）、索敌半径 `podRange`（默认 16 格）、连续吟唱自动重索敌与超时中断。
- **法杖属性加成**：新增 `StaffAttributes`，把法杖 `MAINHAND` 属性中注册命名空间为 `irons_spellbooks` 的属性（法术强度、最大法力、冷却缩减、施法速度等）以固定 UUID 瞬时修饰符同步到女仆，换杖/卸下/女仆卸载时精确移除；不复制原版攻击力/攻速/触及距离。
- **投射物起点绑定法杖**：新增 `StaffProjectileRedirector`，在铁魔法 `onCast` 期间捕获新生成投射物，把起点改到法杖尖端并沿女仆瞄准点重设速度/朝向（`podBindProjectileOrigin=true`）。
- **法杖渲染**：新增 `GeoLayerMaidStaffPodRenderer` + `StaffPodClientState` + `PodSyncPacket`：法杖悬停在女仆右肩后上方浮动（可调 `podScale`），待机绕 Y 摆动、施法时按瞄准 yaw/pitch 倾斜并冒魔咒粒子；支持新玩家追踪时补发同步、实体离场/退登清理。
- **近战不再被铁魔法阻塞**：`BladeDriver` 删除 `IronsCompat.isCasting` 让路判断；旧的 `IronsCaster` 由 `StaffPodCaster` + `IronCastRuntime` 取代并删除。
- **配置 `[pod]` 段**：`enableStaffPod`（默认 true，关闭后退回内置四法术）、`podRequireStaffSlot`（默认 true：专属槽没有法杖不施放铁魔法；设 false 兼容旧书源/主手法杖，无杖时投射物起点回退眼睛）、`podCastInterval`、`podRange`、`podUseImbuedStaffSpell`、`podBindProjectileOrigin`、`podScale`。

**全量体检修复（2.2.2 遗留与性能）**
- `GeoLayerMaidBladeRenderer.baseOwns` 纳入 `!isTooFar(maid)`，超过 64 格时本层不再接管，修复远处整把刀消失。
- `GeoLayerMaidBladeRenderer.renderBlade` 去掉每刀每帧 `new Matrix4f()`，复用 `DrawState` 缓冲。
- `SpellSupport.countAttackable` 在 AABB 过滤后增加球形距离过滤，避免方形角落越距。
- `BladeDriver.enforceProtectedDurability` 使用静态常量数组，不再每次分配。
- 新增 `TaskBladeSpell.isBladeSpellTask(EntityMaid)` 统一 `instanceof` + UID 兜底判断，替换十余处散落判断。
- `Config.DUAL_WIELD` 注释与 `mods.toml` 描述同步；清理中英文语言文件中未使用的连招键。
- 修正 `StaffPodCaster` 预检失败/咒力不足后的重试节奏：统一由 `nextCastTick` 控制，避免每 tick 重复尝试。

**兼容性**
- 版本号升到 2.3.0（二期 C 大阶段）。铁魔法为可选软依赖：无铁魔法时 Pod 数据包槽位不授予、退回内置四法术；铁魔法法杖渲染/属性/改道/专属槽需实机验证。

## 2.2.2（2026-12-17）— 修原生 motionLoc VMD 采样（BladeHolder hardpointA）

**修复**
- **单持 / SA / 次元斩等原生状态探针恒为 `rot=0.0 pos=0.0`**：拔刀剑原生 `combostate/motion.vmd` 是 `bladeholder.pmd` 的刀架动画，骨骼为 `hardpointA` / `hardpointB` 及 `JointA/B` 链，并没有 `alex.pmd` 的 `right arm` / `left arm`。2.2.0 的 `SlashMotionSampler` 用 `alex.pmd` 查手臂骨骼查不到，直接返回全 0，导致所有走 `combo.getMotionLoc()` 的状态都没有刀身动作。
  - 改为加载 `slashblade:model/bladeholder.pmd`，取 `hardpointA` 的 `_skinning_mat` 计算当前帧相对连段起始帧的变换 `M(origin)^-1 * M(current)`，提取相对旋转的欧拉角并换算为**度**后写入现有 delta 管线（与渲染层 `rotationDegrees` 单位一致）。
  - 同时修正 2.2.0 `SlashMotionSampler` 把弧度直接当角度传入渲染层的问题。
  - `hardpointA` 是单把刀骨骼、没有左右手之分，因此采样结果同时写入 right/left 两个槽，主手/副手单独解析原生状态时都能取到同一份刀身动作；双持 `dual_*` 仍走双刃重铸双臂 VMD 不变。
  - 位移仍仅用于渲染探针（`pos=`），`applyHand` 继续只吃旋转、不吃平移。
- 版本号 2.2.2。

## 2.2.1（2026-12-17）— 修副手刀耐久 + 修 standby 误当动作

**修复**
- **女仆副手刀消耗耐久（旧问题复发）**：2.1.3 起 `native` 双持改为主手统一驱动，副手伤害由双刃重铸 `dual_*` 状态的 `tickAction` / A3 手动 `doSlash` 在延迟刀光命中时结算，绕开了 `BladeDriver.swing` 里只为直接挥刀挂的临时 `Unbreakable` 与还原逻辑；主手每刀 `swing` 前会把自身耐久压回 0，副手没有这一步，于是慢慢掉耐久。现在：
  - 新增 `MaidBladeDurabilityMixin`，在 Forge `Item#damageItem`（`ItemSlashBlade.damageItem`）入口拦截：`maidBladeDurability=false` 且是剑咒任务女仆时直接返回 0，主手直击 / 副手刀光 / SA 全路径都不扣耐久；
  - `BladeDriver.tickCombo` 每 tick 兜底检查主副手刀，把旧版本残留或外部路径写入的耐久压回 0（仅在有变化时写 NBT 并同步装备包）。
- **2.2.0 双持副手刀 VMD 回归**：`SlashMotionSampler.supports` 把 `slashblade:none` / `slashblade:standby` 也算作有动作（两者都挂 `ExMotionLocation`），导致双持主手播 `dual_*` 时副手的 `offMotion` 不再为 null，2.1.4 的「一次采样双臂共享」分支未命中，探针里副手退化成 `standby rot=0.0 pos=0.0`。现在排除这两个站姿空动作，双持副手恢复 `dual_*·左臂` 采样。
- 版本号 2.2.1。
## 2.2.0（2026-12-17）— 二期 B：单持接管 + 拔刀剑原生 motionLoc VMD

**新特性**
- **单持刀身渲染接管**：`bladeAnimation` 不再要求「装了双刃重铸且双持两把刀」。剑咒任务女仆只要手持拔刀剑，单持也进入本模组的出鞘/收鞘与 VMD 刀身动画；双持逻辑保持不变。
- **拔刀剑原生 motionLoc VMD**：新增 `SlashMotionSampler`，用拔刀剑给玩家播的同一批 `combo.getMotionLoc()` VMD（`slashblade:model/pa/alex.pmd` 骨架）采样 `right arm` / `left arm` 增量，驱动：
  - 单持的整套原生连段（`combo_a1/a2/a3/...`）；
  - 双持中的 SA「次元斩」等没有 `dual_*` 对应项的状态（2.1.4 时这些状态解析不到动作）。
  - 坐标换算与双刃重铸 `DualVmdPoseSampler` 一致，仍由 `wristScale` 统一缩放，不改 Gecko 手臂骨骼。
- **TLM 持物层按手跳过**：`MaidHeldLayerMixin` 由「整层 cancel」改为分别 `@Redirect` 主/副手 `SlashBladeRender` 调用。单持且副手拿火把/食物等普通物品时，副手物品继续由 TLM 原生持物层渲染，不再被顺带隐藏。
- `MaidHoldAnimMixin` 按手停用 `predicateMainhandHold` / `predicateOffhandHold`：只跳过被本模组接管的那只手的持物姿势，副手普通物品保留原生持物动画。
- 渲染探针：单持 / SA 状态下主手栏会显示 `slashblade:* rot=… pos=…`（不再是无动作），副手非刀时为 `无动作`。

**兼容性**
- 不再依赖双刃重铸才能渲染刀身动画；未装双刃重铸时走单持原生连段 + 原生 motionLoc VMD。
- 版本号 2.2.0（二期 B 阶段起点）。

## 2.1.4（2026-12-16）— 双刀 VMD 双臂共享 + dual_combo_a3 副手刀光对齐

**修复**
- **渲染层副手刀动画丢失**：2.1.3 把 `native` 双持改为主手统一驱动后，副手刀的 `comboSeq` 不再更新，渲染层对副手独立 `resolveMotion` 解析不到状态（日志探针 23/23 条恒为 `副手[无动作]`）。现在改为与双刃重铸玩家侧 `DualBladeRenderHelper.renderDualBladesInHands` 一致：主手 `dual_*` 状态的双刀 VMD 只采样一次，`rightArm` 交给主手刀、`leftArm` 交给副手刀；`dash` 等固定步骤交替预设中副手仍有独立 combo 状态时，继续走每手独立采样。
  - 渲染探针副手一栏会显示 `double_edged_reforged:dual_*·左臂 rot=… pos=…`，不再恒为 `无动作`。
- **dual_combo_a3 副手刀光时机**：手动 A3 特判从 `elapsed >= 3 / >= 8` 改为 `>= 2 / >= 5`，与双刃重铸 `TimeLineTickAction` 经 `getTicksFromFrames` 截断后的 tick 2 / 5 对齐（考虑 plan 起点晚 1 tick，实际触发时刻正好是出手后第 3 / 6 tick）。
- 版本号 2.1.4。

## 2.1.3（2026-12-16）— 修双持原生连招节奏 + WAIT 日志刷屏

**修复**
- **双持原生连招节奏**：`native` 模式下双持改由主手统一驱动。双刃重铸会把主手的 slashblade 状态重定向到 `double_edged_reforged:dual_*`（状态自带的 tickAction 会带出副手刀光），主手每 4 tick 左右推进一次，落在拔刀剑原生 `TimeoutNext` 的帧门控和状态超时窗口内；不再因为主副严格交替（每只手 8 tick 才轮到一次）导致 `aerial_rave_a1` / `dual_combo_sky_1` 等短状态超时回 `end/none`、连段反复重新起手。
  - `dash` 等固定步骤预设仍保持主副交替。
  - 原生模式下副手不再单独挥刀与单独释放 SA；双刃重铸的 `dual_*` 状态 tickAction 负责带出副手刀光，SA 由驱动手（主手）释放。
- **WAIT 刷屏**：原生状态树帧门控未到时（如 `void_slash` 长达 2.2 秒的自循环）现在安静等待 2 tick 后重试，不再每 2 tick 打印一次 `performAttack 进入`；`performAttack 进入` 调试日志移到确认出刀之后才打印。
- 版本号 2.1.3。

## 2.1.2（2026-12-16）— 二期 A 改写：照搬「真正的力量」的原生状态树连招

**改动（核心）**
- 按车万女仆：真正的力量（True POWER of Maid + sbr_core `SlashBladeAttackUtils`）的连招实现重写连招推进：
  - 不再按写死步骤出刀，改为跟随拔刀剑原生 `ComboState` 状态图：每刀读当前状态的 `getNext(maid)`，可推进时调 `ISlashBladeState#progressCombo`，因此自动进入 A1→A2→A3→A4 / A4_EX→A5、A3_END→B1→…，双持主手由双刃重铸 `BladeMotionEvent` 自动重定向到 `dual_combo_*` 状态树。
  - 帧门控（`TimeoutNext`）没到时返回 `next == current`，女仆等待 2 tick 后重试，不空挥也不提前吞刀；状态到尽头 / `none` 才重新起手。
  - 起手按真正的力量规则并做成配置开关（`[combat]`，全部默认开启）：`nativeVoidSlash`（虚空斩，冷却 `nativeVoidSlashCooldown` 默认 1000 tick）、`nativeAirCombo`（空中 aerial_rave / 高处 aerial_cleave / 对空 upperslash）、`nativeRapidSlash`（目标 >2.5 格时 rapid_slash 切入）、`nativeJudgementCut`（允许 SA 触发次元斩系状态）。
  - SA 释放时机按你的选择保持现有逻辑：仍按 `artsEvery` / `artsEveryHit` 刀数 + `artsCooldown` + 魂量，不引入 CHARGE 表。
- 预设表改写为「原生树 + 风格」：
  - `native`（默认 / `auto`）：完整原生树；
  - `basic`：原生树但仅地面基础分支（忽略特殊分支开关）；
  - `arts`：原生树 + 每刀尝试 SA；
  - `phantom`：原生树 + 进入 `combo_a3` / `dual_combo_a3` 时齐射幻影剑；
  - `dash`：保留线性突进三连 `a1 → a2 → piercing_just`。
  - 旧预设名 `dual` / `breaker` 兼容映射到 `native`；命令补全/提示同步更新。
- 新增 `ComboTable.isJudgementCut`；`BladeDriver` 增加原生推进预判/起手选择/虚空斩冷却。
- 版本号 2.1.2。

**实测关注点（debug=true 日志关键字）**
- `女仆连招（主手）[native] -> slashblade:combo_a1（原生·起手，第 n 刀）` 之后应看到 `combo_a3`、`combo_a4`（或 `combo_a4_ex`）、`combo_a5` 等原生推进日志，而不是每 3 刀回到 a1。
- 首次起手若看到 `slashblade:void_slash` 为正常（虚空斩分支默认开，50 秒一次）。
- 双持/双刃重铸下主手状态应显示 `double_edged_reforged:dual_combo_*`。

## 2.1.1（2026-12-16）— 二期 A 增量：幻影剑 / 突进类连招

**新增**
- `ComboTable` 新增两个预设：
  - `phantom` 幻影剑连段：`slashblade:combo_a1 → combo_a2 → combo_a3`，每轮 A3 收尾时向目标方向齐射 3 把拔刀剑的召唤剑（`EntityAbstractSummonedSword`，伤害取刀上「力量」附魔等级，保底 1；颜色/朝向沿用刀的颜色）。
  - `dash` 突进连段：`slashblade:combo_a1 → combo_a2 → slashblade:piercing_just`，收尾走拔刀剑原生突进状态，前 3 tick 自带前冲与 1.1 倍范围攻击，收尾后给 12 tick 动画时间。
- `ComboTable.Entry` 增加 `Finisher` 字段（`NONE` / `PHANTOM_SWORDS`），为后续连招收尾动作留出扩展点。
- 命令补全与 `combo list` 增加 `phantom` / `dash`；`zh_cn` / `en_us` 增加对应连招名。
- 顺手补齐双刃重铸主手重定向状态 `double_edged_reforged:dual_combo_c` 的 12 tick 收尾延迟（`ComboTable.isComboC` 现在同时匹配 `slashblade:combo_c` 与 `dual_combo_c`）。
- 版本号 2.1.1。

**实测关注点（debug=true 日志关键字）**
- `女仆连招（主手）[phantom]` / `[dash]`
- `幻影剑齐射：女仆=… 目标=… 数量=3 单剑伤害=…`
- `女仆连招（…）[dash] -> slashblade:piercing_just（第 3/3 刀）`

## 2.1.0（2026-12-16）— 二期 A：女仆连招表

**新增**
- 新增 `combat/ComboTable`：把写死的三连抽成连招预设表，每次出刀按当前预设取下一步；预设切换时清零两手进度，避免半截旧连段跨表。
  - `basic` 基础三连：`slashblade:combo_a1 → combo_a2 → combo_a3`（默认，与 0.9.x 完全一致）
  - `dual` 双刃三连：`slashblade:combo_a1 → combo_a2 → double_edged_reforged:dual_combo_a3`（双持专用，未双持自动退回 `basic`）
  - `breaker` 破势连段：`slashblade:combo_a1 → combo_a2 → combo_c`（收尾给 12 tick 动画时间，刀光由 `ComboState.tickAction` 自己播放）
  - `arts` 剑技连段：与基础三连同步骤，但每一刀都尝试 SA（仍受 `artsCooldown` 与魂量约束）
- 新增命令 `/tlm_bladespell combo list` 与 `/tlm_bladespell combo set <auto|basic|dual|breaker|arts>`：作用于 16 格内最近的剑咒任务女仆，按女仆写入持久数据 `tlm_bladespell:combo`，优先级高于配置。
- 新增 COMMON 配置 `combat.maidComboPreset`（默认 `auto`，双持走 `dual`、否则 `basic`；未知值等同 `auto`）。
- `zh_cn` / `en_us` 增加连招名与命令反馈文本。

**改动**
- `BladeDriver`：`MAID_COMBO` 硬编码数组移除，改由 `ComboTable` 解析；`isComboA3` 等判定收敛到 `ComboTable`；`tickCombo` 每 tick 对齐当前预设；日志改为 `女仆连招（手）[预设] -> 状态（第 n/m 刀）`，预设切换时打 `连招预设切换`。
- `BladeSpellMod` 注册 `BladeCommand`。
- 版本号 2.1.0（`gradle.properties` / `mods.toml`）。版本规则：`大版本.小版本.修订号`——大版本随一期/二期这类需求期变更（本期为二期 = 2）；小版本随需求期内阶段变更（A 阶段 = 1）；修订号用于阶段内部改动（如 2.1.1）。

**实测关注点（debug=true 日志关键字）**
- `女仆连招（主手）[basic]` / `[dual]` / `[breaker]` / `[arts]`
- `连招预设切换：女仆=… -> …`
- `SA 释放` / `SA 跳过`（`arts` 预设应每刀尝试，受 `artsCooldown` 限制）

## 0.9.2（2026-12-16）— 同装实测修正：屏蔽 True POWER 受击强制索敌

**0.9.1 同装实测日志（22:11:35–22:13:30，正常退出无崩溃）**：0.9.1 装载、3 个 compat mixin 全部成功注入（debug.log：Mixing TruePowerTickYieldMixin / TruePowerKillYieldMixin / DangdangRenderYieldMixin）；
剑咒女仆 462 双持三连 a1→a2→a3 共 30 刀、SA（主手 judgement_cut→judgement_cut_slash_just / 副手 drive_horizontal）、铁魔法 6 次施放、击杀监守者加魂 +35 未翻倍，战斗主循环全部正常。

**发现的新问题**：战斗中「构建战斗大脑」在 22:12:45–22:13:03 间以约 1 秒一次重复打印（对比 0.8.1 会话只打印 1 次）。
根因是 True POWER of Maid 的 `MaidGuardHandler.onLivingAttackEvent`（LOWEST）对任意主手持刀女仆、**每次受击**都调 `trickToTarget` → `maid.refreshBrain(level)` + `setTarget(attacker)` + 可能瞬步；
被监守者连续命中时每秒重建一次大脑，会反复停掉并重建剑咒的索敌/追击/出刀行为。

**改动**
- 新增 `TruePowerGuardYieldMixin`（common）：注入 `MaidGuardHandler.onLivingAttackEvent(LivingAttackEvent)` HEAD，剑咒任务女仆整段 cancel（受击索敌与反击由我方 `MaidTargetBehavior` / `BladeAttackBehavior` 负责）
- `tlm_bladespell_compat.mixins.json` mixins 增加 `TruePowerGuardYieldMixin`；启动日志的避让说明同步补上「受击强制索敌」
## 0.9.1（2026-12-16）— 与拔刀之招 / True POWER 同装兼容层

针对同功能模组「拔刀之招双持统一版 2.2.1（`tlmdangdang`）」与「True POWER of Maid 1.2.3（`true_power_of_maid`，依赖 `truepower` / `sbr_core`）」
与本模组同装时的重复驱动冲突，做静态分析（两家反编译源码）后采取「我方主动避让 + 条件兼容 mixin」方案。

**冲突根因（两家源码核对）**
- 拔刀之招 `CommonEvents.onMaidTick`、True POWER `MaidTickHandler.onMaidTickEvent` 都会对**任意**主手持刀女仆每 tick 调
  `ItemStack.inventoryTick → ComboState.tickAction(living)`；我们 `BladeDriver.tickCombo` 对剑咒女仆也调一遍
  → 时间线（刀光/音效/实体）按帧精确匹配会被放两遍
- True POWER `MaidKillEntityHandler.onLivingDeathEvent` 对**任意**持刀女仆击杀都加 ProudSoul（带 0.8 倍率）
  → 与我们的 `MaidSoulHandler` 叠加，魂翻倍；杀别人宠物还会改索敌
- 拔刀之招客户端 `GeoLayerMaidDualBladeRenderer.shouldOwnRendering(EntityMaid)` 不看任务，双持就接管
  → 剑咒任务女仆会被它再画一层刀 + 它的 hold/swing 动画 mixin 也会重复生效
- 我方渲染层 `shouldOwnRendering` 原来看任务，也会去画拔刀之招 / True POWER 任务的女仆

**改动**
- 新增 `compat/SiblingMods`：只读 modId（不引用对方类），`dangdang()` / `truePowerOfMaid()` / `otherTicksMainhandBlade()` / `any()` / `describe()`
- `BladeDriver.tickComboBody` 末尾「其它连段/SA 状态」：`SiblingMods.otherTicksMainhandBlade()` 且主手（hand==0）时**跳过** `combo.tickAction(maid)`，
  把主手时间线让给对方；副手（hand==1）仍由我们 tick（两家的副手 tick 均不触发 tickAction）
- `GeoLayerMaidBladeRenderer.shouldOwnRendering` 增加「只接管剑咒任务女仆」判断（`task instanceof TaskBladeSpell || UID 相同`）
- 新增第二份 mixin 配置 `tlm_bladespell_compat.mixins.json`（`required:false`、`defaultRequire:0`、`plugin: com.ripple.bladespell.mixin.CompatMixinPlugin`）：
  - `DangdangRenderYieldMixin`（client）：注入 `tlmdangdang` 的 `GeoLayerMaidDualBladeRenderer.shouldOwnRendering` HEAD —— 剑咒任务女仆返回 false
  - `TruePowerTickYieldMixin`（common）：注入 `true_power_of_maid` 的 `MaidTickHandler.onMaidTickEvent` HEAD —— 剑咒任务女仆整段 cancel
  - `TruePowerKillYieldMixin`（common）：注入 `true_power_of_maid` 的 `MaidKillEntityHandler.onLivingDeathEvent` HEAD —— 剑咒任务女仆击杀 cancel（防魂翻倍）
  - `CompatMixinPlugin`：按 `ModList` / `LoadingModList` 里是否加载对应 modId 决定是否应用每个 mixin；没装时完全不碰
  - `build.gradle` manifest `MixinConfigs` 改为 `tlm_bladespell.mixins.json,tlm_bladespell_compat.mixins.json`
- `BladeSpellMod` 启动日志：检测到同装时输出一行说明（避让内容 + 双方各自注册独立任务，按选择的任务走）

**未屏蔽（观察项）**：True POWER 的 `AttackHelper.getRankBonus`（按集中力改女仆伤害倍率）与 `MaidGuardHandler.trickToTarget`（被攻击强制索敌）对剑咒女仆仍生效；按测试结果再决定是否加屏蔽。

## 0.9.0（2026-12-16）— 一期收尾全量体检

一期（M1 + M2 + M3 + 双持渲染）收尾，做一次从元数据到渲染热路径的体检与优化。

**0.8.1 实机日志（21:49:30–21:50:49，1738 行）**：`tlm_bladespell 0.8.1` 正常装载；
`[剑咒]` 104 行无 WARN/ERROR、`com.ripple` 堆栈 0 条；performAttack 21 / 三连主 11 副 10 / SA 4 / 铁魔法起手 4 完成 4 / 击杀 1；
探针 `刃向` 字段已输出（`主=(-0.85,0.12,-0.51)` 等，随朝变化）。

**一、渲染热路径（纯优化，不改手感）**
- `GeoLayerMaidBladeRenderer.sampleHand`：每帧每只手 `new float[6]` ×2 改为复用 `DrawState` 里的两块 scratch；
  `DualMotionSampler.sampleDeltas` 写入前先清零，保证复用缓冲不与上一帧串数据
- 探针字符串（`comboId + " rot=" + String.format(...)`）原先**每帧每只手都拼**，即使 debug=false；
  现在整段收进 `if (Config.DEBUG.get())`，热路径上不再有 String.format / 字符串拼接
- `resolveMotion` 不再每帧拼 `slashblade:combo_a2→double_edged_reforged:dual_combo_a2` 字符串，
  改为存两个 `ResourceLocation`，调试时才由 `Motion.describe()` 拼

**二、生命周期清理**
- 新增 `client/ClientLifecycle`（`@Mod.EventBusSubscriber(value = Dist.CLIENT)`）：
  `EntityLeaveLevelEvent` 时清 `GeoLayerMaidBladeRenderer` 的 `STATES / LOGGED / BONE_LOGGED` 三张 UUID 表
  （此前只增不减；放在 client 包是为了专用服务端不加载 Gecko 客户端类）
- `BladeDriver.tickCombo` 的副手 tick 条件由 `DUAL_WIELD && 副手是刀` 统一成 `isDualWielding(maid)`
  （没装双刃重铸时不再空转副手连段）
- `BladeRenderExtension` 的挂载日志加一次性去重（TLM 会挂两次，原先日志打两行）

**三、代码清理**
- 删 3 处无用成员：`HandAttributes.active()`、`SpellSupport` 的 `lastCastTick`、`DualMotionSampler.isLoaded()`
- 全部 35 个 `.java` 文件加上 SPDX 头（`Copyright (C) 2026 Ripple / SPDX-License-Identifier: GPL-3.0-or-later`），
  GitHub / 扫描器可直接识别许可证

**四、元数据与文档对齐（发布准备）**
- `mods.toml`：description 删掉过期的「双刃重铸同源双持仍在开发中，当前版本不提供」，
  改写为当前实际能力（装了双刃重铸自动双持 + 双刀 VMD 渲染）；依赖注释同步；
  新增 `logoFile="logo.png"`（自绘定稿图标 `icon/icon_64.png` 复制为 `src/main/resources/logo.png`）
- `DEPENDENCIES.md`：双刃重铸一行改为已实现；构建依赖表补全 `libs/` 里 5 个 jar 及必需/可选标注
- `README.md`：进度表更新到 0.9.0；代码结构树补全 client / mixin / compat.dual / HandAttributes / SpellBookWatcher；
  修正第 4 条「tickAction 不能每 tick 调」的过期说法（实为必须每 tick 调，时间线按帧精确匹配）；
  新增第 17–20 条渲染层与软依赖门面说明；待办清理
- `PUBLISHING.md`：状态表更新到 0.9.0；勾掉已完成的项（logoFile、4.5 状态清理等）
- `.gitignore`：补上 `libs/`（此前 `PUBLISHING.md` 说已忽略、实际没忽略，避免把第三方 jar 提交进公开仓库）

**已知遗留（未在本次动，已在 README/PUBLISHING 标注）**
- SA 状态（`judgement_cut_slash_just` / `drive_horizontal`）无 VMD 采样，探针会短暂显示「无动作」
- 与拔刀之招 / True POWER 同装时无冲突提示
- 多女仆压力测试、无本模组客户端的联机表现未做

## 0.8.1（2026-12-16）— 刀刃朝反了：绕刀身长轴翻 180°

0.8.0 实机确认刀已经握在手上（截图里刀柄贴在手心），但**刀刃/刀背装反了**。

- `applyHand` 末尾（缩放前、blade 局部坐标系）加 `XP(180)`：绕刀身长轴（blade 组 X）翻 180°，
  只对调刀背与刀刃，刀尖方向（手骨系 -Z）和握点（原点）都不动
- 探针 `刃向` 修正：原先取的是矩阵 -Z 轴（其实对应手骨 +X，是刀身侧面方向），
  改为矩阵第 0 列取负 = blade 局部 (-1,0,0)（刀尖 = -X）的世界方向

## 0.8.0（2026-12-16）— 刀握在手上（去掉飘在胸口的旧偏移）

**0.7.5 实机日志（21:27:03–21:32:24，2554 行）体检结论：战斗与法术侧没有退化**
- performAttack 96 次全命中；SA 24 次（主手 `judgement_cut` 12 / 副手 `drive_horizontal` 12）0 跳过
- 铁魔法起手 31 次、完成 28 次，**「铁魔法预检失败」0 次**（0.7.5 把 `aimAt` 提到预检前生效，针灸 `acupuncture` 7 次全部起手成功）
- 渲染探针 80 条：主手有 VMD 动作 31 条、副手 28 条（0.7.4 是 16 / 6），`两手[无动作]` 只剩 6 条；
  副手 `slashblade:combo_aX_end2/end3 → dual_combo_aX_end2/end3` 映射已出现在探针里
- 本模组堆栈 0 条

**问题（用户截图）：战斗时两把刀横在胸前 / 斜指上方，两只手垂在身侧空着**

把 `applyHand` 的变换链按 4×4 矩阵复算，刀身各关键点在「手骨坐标系」里的落点是：

| 刀身局部 X | 含义 | 手骨系落点 (x, y, z) |
|---|---|---|
| +41 | 柄尾 | (-0.063, **0.625**, 0.195) |
| 0 | 柄中心 | (-0.063, **0.625**, -0.125) |
| -35 | 护手 | (-0.063, **0.625**, -0.398) |
| -291 | 刀尖 | (-0.063, **0.625**, -2.398) |

整把刀在手心正上方 0.625 格（10 像素）、沿 -Z 水平放着——正好就是截图里「胸口高度横着」的位置。
这个 `translate(±1/16, 0.125, -0.625)` 是从双刃重铸（dangdang）的 `applyHand` 原样抄来的，
那是 1.12 时代给「手持物品」用的偏移，套到 332 单位长的 `blade.obj` 上等于把刀抬到了胸口。

**0.8.0 改动（只动 `GeoLayerMaidBladeRenderer.applyHand`）**
- 删掉 `translate(±1/16, 0.125, -0.625)`：刀柄中心（blade 组 X=0）直接落在手骨 locator 原点，
  也就是 TLM 自己拿普通物品时物品所在的那个点
- 删掉副手多出来的 `translate(0.25, -0.15, 0)`：两只手用同一个「握点在原点」的基准
- VMD 手臂增量只取**转动**，不再叠平移（原 `delta[3..5]/16`，探针里 pos 能到 8.2 → 平移 0.5 格，
  手骨不会跟着 VMD 走，一平移刀就离开手心）
- 探针新增 `刃向 主=(x,y,z) 副=(x,y,z)` 与 `yaw=`：刀尖方向 = 手位矩阵作用在 (0,0,-1) 上的单位向量（世界系），
  下轮日志不靠截图也能判断刀是朝前 / 朝后 / 朝上

几何：变换链去掉平移后，刀柄在原点、刀尖沿手骨系 **-Z**（模型正面方向）、
刀身 +Y 对应手骨 +Y（刀背/刀刃随模型定），主副手一致。

## 0.7.5（2026-12-16）— 补副手收招段的 VMD 映射 + 铁魔法预检前先瞄准

0.7.4 实机日志（21:17:02–21:20:11，2143 行）：**53 次 performAttack 全部命中（0 落空）**，
双持全部 `true`；SA 释放 12 次（主手 `judgement_cut` 6 次、副手 `drive_horizontal` 6 次）0 跳过；
击杀/加魂正常（史莱姆 +10、苦力怕 +11、监守者 +35，上限 40）。

渲染探针这次终于有内容了：

``
[渲染探针] maid=29 出鞘=1.00 战斗=true 腕Y=0.857 腰Y=0.328 主手[dual_combo_a3 rot=122.2 pos=5.1] 副手[slashblade:combo_a2→dual_combo_a2 rot=108.7 pos=8.2]
[渲染探针] maid=29 出鞘=1.00 战斗=true 腕Y=0.436 腰Y=-0.001 主手[dual_combo_a1 rot=30.7 pos=1.7] 副手[slashblade:combo_a1→dual_combo_a1 rot=26.8 pos=0.3]
``

`腕Y / 腰Y` 再也不是 0，而且手位明显高于腰位 —— 0.7.3 的 `prepMatrixForLocator` 语义修正生效；
主手 16 条、副手 6 条探针都采到了非零 VMD 增量，**副手动画的采样链路是通的**。

### 日志里还能看到两个问题

1. **副手收招段丢动画**：探针里 11 次 `主手[无动作] 副手[无动作]`，其中副手的 `combo_aX` 超时后会走进
   `slashblade:combo_a1_end2 / combo_a2_end2 / combo_a3_end2 / combo_a3_end3`，而 `dualCounterpart`
   只映了 `combo_a1/a2/a3` 和 `_end` 六个 —— `_end2` / `_end3` 没映到，返回 null → 采样结果为「无动作」。
   主手的 `_end2` 是双刃重铸自己的状态，本来就带双刀 VMD，所以只有副手缺这一截。
   - 补齐 `combo_a1_end2 / combo_a2_end2 / combo_a3_end2 / combo_a3_end3` 四个映射。
2. **`铁魔法预检失败：irons_spellbooks:acupuncture` 连败 10 次**：针灸的 `checkPreCastConditions`
   调 `Utils.preCastTargetHelper`，沿施法者视线做 32 格射线找目标；我们在预检**之后**才 `aimAt`，
   预检时女仆还朝着上一帧的方向，射线扫空 → 永远失败。
   - 把 `aimAt(maid, target)` 提到 `checkPreCastConditions` 之前。

### 仍未覆盖（日志无法验证）

- SA 状态（`slashblade:judgement_cut_slash_just`、`slashblade:drive_horizontal`）没有双刀 VMD：
  双刃重铸只有 `dual_sa_before/after` 两帧过渡态。SA 期间刀身仍无 VMD 轨迹。
- 0.7.4 的待机外观（鞘 + 刀身 + 柄）只能靠观感确认，日志里看不出。

## 0.7.4（2026-12-16）— 待机收鞘时把整把刀交回 TLM 原生渲染

0.7.3 这一轮日志是**纯待机**：`performAttack` 0、击杀 0、18 行探针全是
`出鞘=0.00 战斗=false 腕Y=0.000 腰Y=0.000 主手[未采样] 副手[未采样]`。
女仆从头到尾没出过刀，所以走的始终是「`draw < DRAW_EPS` 收鞘」那条分支。

而那条分支从 0.7.2 起只画了 `sheath` 组（当时为了消腰上 z-fighting 加了 `if (!drawn) return;`）。
查 `slashblade:model/blade.obj` 的顶点范围：

``
sheath   X[-296.23, -35.40]    ← 只是鞘
blade    X[-290.96, +41.74]    ← 刀身 + 护手 + 刀柄，比鞘多出 +35→+41 那截柄
``

**柄和刀身都在 `blade` 组里**，只画 sheath 在画面上就是一根没有柄的黑杆 —— 截图里就是它。
TLM 原生 `SlashBladeRender.renderMaidMainhandSlashBlade` / `renderMaidOffhandSlashBlade`
是把 `sheath` + `sheath_luminous` + `blade` + `blade_luminous` 四个组一起画的，0.6.x 一直如此。

### 改动

- `GeoLayerMaidBladeRenderer#render`：`if (!drawn)` 分支不再自己画半截鞘，改为直接调用
  TLM 原生 `renderMaidMainhandSlashBlade` / `renderMaidOffhandSlashBlade`，
  与 0.6.x 的待机外观完全一致（两把刀的鞘 + 刀身 + 柄都在腰上）。
- 出鞘（`draw > 0.02`）分支不变：仍是「鞘在腰上 + 刀身从腰 lerp 到手 + VMD 增量」。
- 0.7.3 的 `prepMatrixForLocator` 语义修正保留；**本轮没有战斗，尚未实测到**。

## 0.7.3（2026-12-15）— 刀不见了的根因：`prepMatrixForLocator` 的返回值不是「成功」

0.7.2 实机一轮：**79 刀全命中、40 杀、SA 释放 19 次 0 跳过**（主手 `judgement_cut` 9 次、
副手 `drive_horizontal` 10 次）。战斗和魂经济都没问题。

但刀不见了，副手动画也没了。日志里探针这次终于打出来了（58 行），第一眼就是：

``
[渲染探针] maid=42 出鞘=0.33 战斗=true 腕Y=0.000 腰Y=0.000 ...
[渲染探针] maid=42 出鞘=1.00 战斗=true 腕Y=0.000 腰Y=0.000 主手[无动作] 副手[无动作]
``

**腕Y 和腰Y 都是 0**，说明 `renderBlade` 在赋值之前就返回了 —— 也就是 0.7.2 新加的那句
`if (!prepMatrixForLocator(...)) return false;` 判定为「失败」，两只手全被跳过。

### 为什么会判反

TLM 的 `RenderUtils`：

``java
public static boolean scaleMatrixForBone(PoseStack poseStack, ILocationBone bone) {
   poseStack.scale(scaleX, scaleY, scaleZ);
   return scaleX == 0.0F && scaleY == 0.0F && scaleZ == 0.0F;   // ← 三轴全 0 才 true
}

public static boolean prepMatrixForLocator(PoseStack poseStack, List<? extends ILocationBone> locatorHierarchy) {
   boolean scaleCheck = false;
   for (...) { if (prepMatrixForBone(...)) scaleCheck = true; }
   ...
   return scaleCheck;
}
``

它返回的是「**这条骨链上有骨骼的三轴缩放全是 0**」—— 模型坏掉的标志，**不是定位成功**。
正常 maid 模型当然不会出现全 0 缩放，于是每个健康模型都被我判成失败。

TLM 自己的 `GeckoLayerMaidHeld` 用法正好相反：

``java
boolean scaleResult = this.translateToHand(arm, poseStack, geoModel);
if (!scaleResult) {          // 只有「没坏」才画
   poseStack.translate(0.0, -0.0625, -0.1);
   ...
   this.itemInHandRenderer.render(...);
}
``

0.7.2 的写法等于把「模型正常」当成了「模型坏了」，刀整段不画；
主手原生渲染只有 `lastActionTime` 5 tick 内才有东西，副手原生渲染是静态挂腰 ——
这就是「刀的渲染丢失、副手刀动画丢失」的全部来源。

修正：

``java
boolean degenerate = RenderUtils.prepMatrixForLocator(pose, bones);
...
if (degenerate) { return false; }   // 只有真坏才回退
``

并且把 `腕Y / 腰Y` 的记录提到判定之前 —— 哪怕这一帧画不出来也要留下数值，
否则探针永远是 0，看不出是「没取到手骨」还是「取了但没画」。

### 顺带加的骨骼普查

每只女仆第一次渲染时打一行，把四个锚点的骨骼数量摊开：

``
[剑咒][骨骼] maid=42 手骨 左=3 右=3 腰骨 左=0 右=0
``

手骨数量决定刀能不能拿到手的矩阵；腰骨为 0 时刀鞘会退到 TLM 的默认坐标 `(±0.25, 1.25)`，
也就是**贴着胸口**，从正面基本看不见 —— 这能解释一部分「鞘也不见了」。

### 0.7.2 保留的改动

`wristScale=0.5`、收鞘不画刀身、按时间的衰减、收鞘跳过采样、64 格外跳过，全部保留。

### 验证

- `BUILD SUCCESSFUL`，jar 120,477 B，SHA256 `EBCEEF477BAE9525E506D1FC177E6A36B10C51D735C7BDAEF1A3A5369EDA152C`
- 已装机，哈希一致

## 0.7.2（2026-12-15）— 探针一行没打出来的原因 + 渲染层收口

0.7.1 实机一轮（23:41:26–23:45:12，2113 行、438 行 `[剑咒]`）：**战斗侧全绿，SA 偏心彻底修好。**

| 指标 | 0.7.1 | 0.7.0 |
| --- | --- | --- |
| 出刀 / 命中 | 57 / 57 | 29 / 29 |
| 主手 / 副手 | 29 / 28 | 15 / 14 |
| 双持判定 false | 0 | 0 |
| **SA 释放 / 跳过** | **13 / 0** | 2 / 5 |

SA 现在两只手都在放：主手 7 次 `judgement_cut`、副手 6 次 `drive_horizontal`，**一次都没被跳过**。
魂稳定在 200–315 区间（击杀 +10，SA 扣 20），经济已经完全够用。

### 一、探针为什么一行都没打

`probeTick` 的哨兵写的是 `Long.MIN_VALUE`，判断是 `now - probeTick < 40`。
`now - Long.MIN_VALUE` 直接溢出成负数，条件恒成立 → **每帧都提前 return，一行日志都没输出**。

这已经是本工程第三次栽在同一个坑上（0.6.2 `IronsCaster.state()` 的脏数据检查同样漏了 MIN_VALUE 哨兵）。
这次不改成 `MIN_VALUE / 4` 糊过去，而是显式判哨兵：

``java
if (state.probeTick != Long.MIN_VALUE && now - state.probeTick < 40L) return;
state.probeTick = now;
``

### 二、截图里的刀看着不在手上：判断依据补进探针

从你给的截图我只能确认「刀在身体附近、朝向别扭」，但没法区分是
**手骨 locator 没取到**（刀掉回腰位）还是 **数值标定偏了**。所以探针现在多打两个数：

``
[剑咒][渲染探针] maid=140 出鞘=1.00 战斗=true 腕Y=1.284 腰Y=0.512 主手[...] 副手[...]
``

`腕Y` 是手位矩阵的局部高度、`腰Y` 是腰位的。两者应该明显不同（手比腰高）：
差得开 = 锚点在手上，问题只是标定；几乎相等 = 手骨 locator 根本没取到。
下一轮给我这几行，就能直接定死是哪一类，不用再来回猜。

同时加了兜底：`RenderUtils.prepMatrixForLocator` 现在检查返回值，
取不到 locator 时不再硬画（那样刀会落在脚底），而是**这一只手回退到 TLM 原生渲染**。

### 三、渲染层的实质改动

**1. VMD 手腕增量收窄到 0.5（新增 `wristScale`）**

这是我认为截图里「刀像脱手」最可能的主因。双刃重铸那条 `dual_player_motion.vmd` 录的是
**整条手臂**的位移（上臂 + 前臂 + 手腕一起），而我们的女仆手臂只播 TLM 的通用 `swing_hand`，
并没有跟着 VMD 摆。把整段手臂增量直接压到刀身上，刀就会甩出比手大得多的轨迹 —— 看着像脱手。
现在默认按 0.5 收窄，只留手腕级的幅度；`wristScale=1.0` 可以退回原来的全量行为做对比。

**2. 收鞘时不再画刀身**

`draw` 接近 0 时刀身正好叠在腰位刀鞘上，两套网格互相 z-fighting。
现在 `draw < 0.02` 只画刀鞘，刀身直接不画。

**3. 衰减改成按真实时间，不再按帧**

原来每帧 `*0.72`：60 帧下刀大约 0.15 秒回中位，200 帧下只要 0.04 秒 —— 换台机器手感就不一样。
改成 `exp(-dt / 0.075s)`，与帧率无关。

**4. 性能：不该算的时候不算**

- 收鞘状态（`draw < 0.02`）直接跳过 VMD 采样，闲置女仆每帧零开销；
- 64 格以外的女仆整层跳过（原来无论多远都每帧采两次双刀 VMD，每次采样还要跑两遍求差）。

**5. 顺带核对过的两件事**

- `Axis` 的 SRG 字段名用 `srg_to_official_1.20.1.tsrg` 逐条查过：
  `f_252529_=XP`、`f_252436_=YP`、`f_252403_=ZP`，与参考实现完全一致，矩阵链没有抄错。
- 副手刀的 NBT 确实会同步到客户端（`syncHands` 每刀广播 `ClientboundSetEquipmentPacket`，两手一起），
  所以副手动画的数据源没有问题。

### 验证

- `BUILD SUCCESSFUL`，jar 120,271 B，SHA256 `AAD6A5CFFEB4ACD74BF4EFA182DCB423CB1F213188BC2025DA66954053394B5D`
- 已装机，哈希一致；`wristScale = 0.5` 已写进实例配置
- dev 专用服务器冒烟 `Done (6.245s)` 通过

## 0.7.1（2026-12-15）— SA 永远只落副手

0.7.0 实机一轮（23:33:55–23:36:19，1828 行日志、167 行 `[剑咒]`）：**零崩溃、零 mixin 报错、零渲染异常**。

### 0.7.0 的验证结果

| 指标 | 0.7.0 | 0.6.4 |
| --- | --- | --- |
| 出刀 / 命中 | 29 / 29 | 31 / 31 |
| 双持判定 false | 0 | 0 |
| 主手 / 副手 | 15 / 14 | 16 / 15 |
| 耐久异常 | 0 | 0 |
| SA 释放 / 跳过 | 2 / 5 | 2 / 5 |
| 击杀 | 10 | 26 |

**魂改动确认生效**：史莱姆 `加魂=10`（原来 1），监守者 `加魂=35`（10 + 500/20），
两手魂值一路涨到 79 / 89，SA 从「20 杀一发」变成「2 杀一发」。

**渲染层确认接管**：`[剑咒] 双持刀身渲染已接管 maid=67f7eb7e… 出鞘`，
三个客户端 mixin 全部静默生效（日志里没有任何 `tlm_bladespell` 的 mixin 失败行）。
连段结算后主手是 `double_edged_reforged:dual_combo_a1/a2/a3` 各 5 次、
副手是裸刀 `slashblade:combo_a1/a2/a3`（5/4/3），正好印证副手需要等价映射那条处理。

### 真 bug：7 次 SA 尝试全部落在副手

把每条 SA 日志和它前面最近一条 `performAttack` 对齐，7 条全部是副手：

``
SA 跳过：魂不足 2/20   <= 副手   ×5
SA 释放（副手）        <= 副手   ×2
``

主手魂都 89 了，一次 SA 都没放过。根因在 `BladeDriver`：

``java
s.attackCount++;                                        // 全局一个计数器
if (s.attackCount % Config.ARTS_EVERY.get() == 0) { ... }  // artsEvery 默认 4
``

双持是**严格主副交替**：第 1 刀主手、第 2 刀副手、第 3 刀主手、第 4 刀副手……
`artsEvery` 是偶数时，取模为 0 的那一刀**永远是同一只手**。
`lastArtsTick` 也是全局共享的，等于副手把 SA 通道整个占死了。

改成按手分开计数、按手分开冷却：

``java
final long[] lastArtsTick = new long[]{Long.MIN_VALUE, Long.MIN_VALUE};
final int[] attackCount = new int[2];
...
s.attackCount[hand]++;
if (s.attackCount[hand] % artsEvery == 0) { arts = tryArts(maid, currentState, hand); }
``

SA 总尝试频率不变（每手各 4 刀一次 ≈ 全局每 8 刀两次），但现在两只手都吃得到。
`SA 跳过` 日志也补上了手别，方便下轮直接核对。

### 渲染探针

渲染层原来只有一条一次性的「已接管」日志，没法从日志判断刀身到底动没动。
新增每 40 tick 一行（仅 `debug=true` 时）：

``
[剑咒][渲染探针] maid=140 出鞘=1.00 战斗=true 主手[slashblade:combo_a1→double_edged_reforged:dual_combo_a1 rot=42.3 pos=1.8] 副手[...]
``

`rot` / `pos` 是三个分量绝对值之和，非零就说明 VMD 增量真的作用到刀身上了；
`无动作` / `采样失败@…` 则直接指出是哪一步断的。

### 验证

- `BUILD SUCCESSFUL`，jar 119,032 B，SHA256 `B674A6F1AA820ADEF1E60DE1C770C343B09C3813CD99C89C99C62B66CC68EA1A`
- 已装机，实例 mods 目录唯一剑咒 jar，哈希一致

## 0.7.0（2026-12-15）— 双持攻击动画渲染层 + 魂产量重做

0.6.4 实机一轮（23:11:05–23:13:16，约 2 分 11 秒、1837 行日志）：31 刀全命中、双持判定 false 0 次、
起手异常 0、引导换目标 0、排程作废 0，铁魔法 6 起手 5 完成。**战斗主循环已经收敛，这一轮没有新 bug。**
唯一长期不对劲的是 SA：上一轮 113 刀里 SA 被跳过 26 次，原因全是「魂不足 x/20」。

所以这一版不动战斗逻辑，只做两件事：**把攻击动画做出来**、**把魂的经济修顺**。

### 一、魂产量：根因是公式，不是配置没调够

原来的加魂公式只有一句：

``java
int base = Math.min(maxSoulPerKill, Math.max(1, (int)(victim.getMaxHealth() / 20.0F)));
``

`maxSoulPerKill = 10` 是**上限**不是产量。而僵尸、僵尸村民、史莱姆这些常见怪最大生命都 ≤ 20，
`maxHealth / 20` 取整之后一律是 0 或 1 → **每杀一只只给 1 魂**。
SA 一次要 20 魂，等于 20 次击杀才够一发；双持时两把刀各记各的账，每把只吃自己那只手的击杀，
攒得更慢。这就是 SA 长期哑火的全部原因。

改成「基础产量 + 生命加成，再封顶」：

| 配置项 | 默认 | 说明 |
| --- | --- | --- |
| `soulPerKill` | **10** | 每次击杀固定给多少魂（新增） |
| `soulHealthBonus` | true | 是否按目标最大生命额外加魂，每 20 点 +1（新增） |
| `maxSoulPerKill` | **40**（原 10） | 单次击杀加魂上限 |

僵尸类现在约 **11 魂/杀**，SA 约 **2 杀一发**。血厚的怪仍然更值钱。
测试实例的 `maxSoulPerKill` 已同步改成 40（旧值备份在 `tlm_bladespell-common.toml.bak-064`），
否则老配置文件里的 10 会把新产量重新压回去。

### 二、攻击动画：为什么之前「完全没有动作」

翻 TLM 1.5.3 的 `compat/slashblade/SlashBladeRender`：

- `renderMaidMainhandSlashBlade`：只有 `gameTime - lastActionTime < 5` 时一段**固定旋转**，
  是「拔刀一闪」，不是连段动画；
- `renderMaidOffhandSlashBlade`：**根本不读 lastActionTime**，只有一句 `translateToWaist(RIGHT)`，
  副手刀永远静态挂在腰上。

所以双持时看到的就是「伤害数字在跳、刀不动」。

新渲染层 `client/GeoLayerMaidBladeRenderer`（挂在 TLM 的 `addAdditionGeckoMaidLayer` 上）：

1. **手臂骨骼不改**，只播通用挥手；两把刀各自的挥砍轨迹由双刃重铸的 `dual_player_motion.vmd`
   采样出的增量，单独作用在**刀身矩阵**上；
2. 刀身在「腰位矩阵」和「手位矩阵」之间按出鞘进度 `lerp` + `smoothstep`：
   出鞘 3 tick、脱战保持 20 tick、收鞘 6 tick，不再有布尔量驱动的瞬移；
3. 刀鞘永远画在腰位，不参与插值。

**和参考实现（拔刀之招双持统一版 2.2.1）最大的区别**：它是双刀同时挥、只有一条时间轴；
我们是左右交替，所以改成**每只手各解析各的连段** —— 主手吃自己 combo 的 `right arm` 通道，
副手吃自己 combo 的 `left arm` 通道，没出刀的那只手增量按 0.72 系数平滑衰减回零。

这里有个必须处理的坑：双刃重铸的 `DualComboRedirectHandler` **只在主手上下文里做重定向**，
我们副手是在 OFFHAND 上下文里出刀的，连段状态仍然是裸刀 `slashblade:combo_aX`，拿不到双刀 VMD。
`DualMotionSampler.dualCounterpart` 在**取姿态时**把它等价映射到 `dual_combo_aX`，
并按两段帧跨度缩放时间轴 —— 只影响渲染，不动任何战斗状态。

### 三、三个客户端 mixin（本工程第一次引入 mixin）

| Mixin | 目标 | 作用 |
| --- | --- | --- |
| `MaidHeldLayerMixin` | `GeckoLayerMaidHeld.render` | 我们接管时取消原生持物层，避免同一把刀画两遍 |
| `MaidHoldAnimMixin` | `AnimationManager.predicateMainhandHold` / `predicateOffhandHold` | 返回 `STOP` |
| `MaidSwingAnimMixin` | `AnimationManager.predicateSwing` | 强制 `swing_hand` + `CONTINUE` |

第二条是**待机手臂抽搐的根治**：TLM 的持物姿势控制器每帧都重播 `hold_mainhand`，
动画反复从头开始，手臂就在起始帧和抬刀帧之间来回跳。
第三条解决「很多模型包没配副手挥手动画，副手挥刀手臂完全不动」。

工程配置：全部 `remap = false`（目标都是模组类，方法名不混淆），**不需要 refmap**，
因此不引入 mixingradle 插件和注解处理器，只加 `compileOnly org.spongepowered:mixin:0.8.5`，
mixin 配置走 jar manifest 的 `MixinConfigs`（和双刃重铸、拔刀之招同一套做法）。

三个开关都在新的 `[render]` 段：`bladeAnimation` / `wristMotion` / `stabilizeArmPose`，默认全开。
任何一项关掉都能退回更接近原生的表现，方便对比排查。

### 验证

- `BUILD SUCCESSFUL`，jar 118,022 B，SHA256 `DD7FF6BAD5A42F5F1BE8DDF6BB1F6D6A6DA1825A60960155FFD053F1016D42B5`
- jar 内已确认含 `tlm_bladespell.mixins.json` + 三个 mixin class，manifest 带 `MixinConfigs`
- dev 专用服务器冒烟 `Done (6.166s)`，任务注册正常，客户端扩展类在服务端不触发类加载
- 渲染与 mixin 只能在真机客户端验证（dev 带双刃重铸必崩，已知死路）

## 0.6.4（2026-12-15）— 引导换目标没写大脑记忆

0.6.3 实机一轮（23:03:35–23:07:13，约 3 分 38 秒、113 刀全命中、零崩溃、零起手异常）。战斗主循环这一轮是干净的。

### 0.6.3 的验证结果

| 指标 | 0.6.3 | 0.6.2 |
| --- | --- | --- |
| 出刀 / 命中 | 113 / 113 | 116 / 116 |
| 双持判定 false | **0** | 18（全是另一只单持女仆） |
| 主手 / 副手 | 57 / 56 | 67 / 49 |
| 起手异常（NPE） | **0** | 2 |
| 射线完整结算 | 2 / 4 起手 | 2 / 15 起手 |
| 排程作废 | 0 | 0 |

交替出刀几乎完美对半（57/56），`dual_combo_a1/a2/a3` 各 19 次、单持 `combo_a1/a2/a3` 各 18 次。首次施法 NPE 彻底消失。

### 修复：`retarget` 只写了 vanilla target，没写大脑记忆

新增的引导换目标逻辑确实触发了，但日志暴露它没生效：

``
06.659 脱战：目标=730 原因=目标不再合法
06.705 铁魔法引导换目标：新目标=873
06.756 铁魔法引导换目标：新目标=873
06.807 铁魔法引导换目标：新目标=873
06.856 铁魔法引导换目标：新目标=873
06.907 铁魔法引导换目标：新目标=873
07.056 铁魔法施法中断（目标丢失）
``

连续 5 tick 换到同一个目标，说明换完根本没留住。根因是 TLM 覆写了 `getTarget()`：

``java
public LivingEntity m_5448_() {   // getTarget
    return this.brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
}
``

它**只读大脑记忆**。而 vanilla `Mob.setTarget` 写的是 `Mob.target` 字段，两者不是一回事。我们的 `MaidTargetBehavior` 一直是两处都写（`setTarget` + `setMemory`），新加的 `retarget` 漏了后半句。

改动：`retarget` 补上 `maid.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, next)`。

### 记录：本轮 SA 几乎放不出来（未改，等手感反馈）

SA 释放 2 次、跳过 26 次，全部是「魂不足 x/20」：7/20 十三次、13/20 六次、17/20 五次。本轮击杀只有 23（前两轮 132 / 82），魂产出跟不上。两把刀魂值：主手 25→42、副手 5→24。

这是资源节奏问题，不是缺陷。可选方向（等实测手感再定）：提高击杀产魂、降低 SA 门槛、或给副手单独算一份魂产出。

### 无关噪声（不修）

本轮出现 98 条 `touhou_little_maid` ERROR，全部集中在启动瞬间的 Render thread：

``
Failed to parse value "ysm.particle('minecraft:note', ...)"
``

是某个女仆模型包的动画脚本调用了 Yes Steve Model 的 `ysm.particle`，本实例没装 YSM。第三方模型包问题，与本模组无关。

## 0.6.3（2026-12-15）— 首次施法必 NPE + 引导法术换目标

0.6.2 实机一轮（22:44:53–22:51:52，约 7 分钟、116 刀全命中、82 杀、零崩溃）。上一版两个修复都验证生效，同时暴露一个从 M2 起就存在的首次施法缺陷。

### 0.6.2 的验证结果

- **双持掉线已彻底解决**：真正双持的女仆（id 597）98 刀 **全部 `双持=true`，零掉线**。日志里 18 条 `双持=false` 全来自另一只女仆（id 3070），那是后放下的单持女仆，副手本来就空——不是 bug。其中一条 `cooked_beef` 也属于 3070：单持时 `enableEating` 放开、工作餐正常占用副手，符合设计。
- **持续型法术真的吟唱了**：虹吸射线 15 次起手、2 次完整结算，其余以「目标丢失」中断（上一版是静默消失、0 次完成）。long 溢出那条路已经堵住，`排程作废` 0 次。
- A3 双持刀光继续正常：`dual_combo_a1/a2/a3` 各 17/16/16 次，单持 `combo_a1/a2/a3` 各 21/21/20 次。

### 1. 每只女仆的第一次施法必 NPE（真 bug，M2 起就存在）

日志里每只女仆恰好一条：

``
铁魔法施法中断（起手异常 java.lang.NullPointerException:
  Cannot invoke "SyncedSpellData.setIsCasting(boolean, String, int, String)"
  because "this.syncedSpellData" is null）
``

`MagicData.syncedSpellData` 是懒加载，只有 `getSyncedData()` 会建它；而 `initiateCast()` 是**直接访问字段**：

``java
this.syncedSpellData.setIsCasting(true, spell.getSpellId(), spellLevel, castingEquipmentSlot);
``

我们 `new MagicData(...)` 之后从没碰过 `getSyncedData()`，所以第一次 `initiateCast` 必炸。炸完走 abort → `clear` → `resetMagic` → `resetCastingState()` 里调了 `getSyncedData()`，顺手把它建好了，于是第二次起一切正常——这就是「每只女仆只炸一次」的原因。铁魔法自己的 `AbstractSpellCastingMob` 每 tick 调 `isCasting()`（内部走 `getSyncedData()`），所以它碰不到。

改动：`CastState` 构造时立刻 `magicData.getSyncedData()` 强制初始化。

顺带修正构造参数：`new MagicData(false)` → `new MagicData(true)`。女仆是 Mob，铁魔法自己的 mob 施法者就是传 `true`；该参数影响 `getPlayerRecasts()` 是否返回一次性对象。

### 2. 引导法术目标一死就断唱，咒力白花

12 次「目标丢失」全是虹吸射线。典型窗口：

``
42.513 铁魔法起手：ray_of_siphoning 吟唱=100tick 目标=57
42.568 击杀=史莱姆（拔刀剑记账）
42.570 脱战：目标不再合法
42.611 铁魔法施法中断（目标丢失）
``

起手才 1 tick，目标就被别的伤害打死了。100 tick 的引导法术在这个整合包的战斗节奏下几乎不可能活着放完——而咒力在起手时就已经扣了。

改动：CONTINUOUS 在目标丢失时先尝试**换目标继续引导**，而不是立刻断唱。判定沿用战斗层同一套 `BladeTargeting.findNearest`（半径 16 格，虹吸射线射程 12 格留余量），再让法术自己用官方钩子 `shouldAIStopCasting` 否决一次；换到就重设 aim 与 cast data 并打一行 `铁魔法引导换目标`，换不到才 abort。瞬发/长吟唱法术的行为不变。

### 3. 记录：本轮魂经济偏紧（未改）

SA 释放 5 次、因魂不足跳过 23 次（上一轮 12 / 3）。本轮击杀 82 < 上轮 132，且引导法术吃咒力。这是数值节奏问题不是缺陷，等实测反馈再决定是否调 SA 冷却或魂产出。

`acupuncture` 预检失败 22 次，仍是老问题（该法术对女仆的前置条件恒不满足），已有 100 tick 冷藏，不刷屏。

### 验证

- 编译 `BUILD SUCCESSFUL`，无新增警告。
- 装机 SHA256 校验一致，实例 mods 目录唯一 0.6.3。
- 铁魔法路径仍只能真机验证（dev 带铁魔法必崩，`m_20291_` 映射缺陷）。

## 0.6.2（2026-12-15）— 双持掉线根因落定 + 持续型法术永远放不完

0.6.1 实机一轮（22:25:41–22:31:40，约 6 分钟、67 刀全命中、132 杀、零崩溃、本模组零异常）。0.6.1 加的诊断行直接把上一版「待定位」的问题钉死了，同时暴露一个更严重的老 bug。

### 1. 双持掉线根因：TLM 工作餐把副手刀顶掉了

12 条 `双持判定=false` 诊断**全部**是同一行：

``
副手物品=cooked_beef 空=false 是拔刀剑=false 有状态=false 开关=true 模组加载=true
``

不是刀被我们的代码摘走，也不是 `canUseAsOffhandDualBlade` 的标签门槛，是**熟牛肉占了副手槽**。

来源是 TLM 的 `MaidWorkMealTask`（工作餐）：

``java
InteractionHand eanHand = InteractionHand.OFF_HAND;   // 默认就是副手
...
maid.setItemInHand(eanHand, foodStack);               // 直接覆盖副手
maid.memoryHandItemStack(handStack);                  // 原物存进 hideInv slot 0
``

它的启用条件是 `maid.getTask().enableEating(maid)`，而 `IMaidTask` 的默认实现返回 `true`，我们一直没覆盖。于是女仆每次工作餐都会把第二把刀顶进隐藏槽，双持判定随之掉线。

改动：
- `TaskBladeSpell#enableEating` 覆盖为「双持时返回 false」。这是 TLM 官方给的钩子，不 mixin、不改第三方代码。**代价：双持期间不吃工作餐，工作餐好感度暂停**；单持不受影响，野餐垫的家餐走的是另一个任务，也不受影响。
- 新增 `BladeDriver#recoverOffhandBlade`：收拾历史残留（老版本运行期间刀已被藏进 hideInv、食物还留在副手的存档）。做法与 TLM 自己的 `backCurrentHandItemStack` 一致——副手现物回背包、hideInv slot 0 回副手。守得很紧：开关开 + 主手是刀 + 副手不是刀 + 女仆没在吃东西 + hideInv 里确实是刀，且每 40 tick 最多一次；背包塞不下就维持现状，绝不吞玩家物品。

### 2. 持续型法术永远放不完（long 溢出，静默抹掉吟唱状态）

本轮铁魔法 **起手 51 / 完成 43**，差 8。差的 8 次全是 `ray_of_siphoning`（虹吸射线），一次都没完成，而且**连一条中断 WARN 都没有**。其余 43 次全是 0 tick 瞬发法术。

根因在 `IronsCaster.state()` 的脏数据检查：

``java
if (s.castingFinishTick - maid.tickCount > STALE_TICK_WINDOW
        || s.booksRefreshedAt - maid.tickCount > STALE_TICK_WINDOW) { ... 整表作废 ... }
``

`booksRefreshedAt` 用 `Long.MIN_VALUE` 当「书源脏了」的哨兵，而 `Long.MIN_VALUE - tickCount` 会 **long 溢出成一个巨大的正数**，恒 `> 400`。于是：

1. 女仆战斗中捡东西 / 换装备 / 工作餐换副手 → `LivingEquipmentChangeEvent` 或 `MaidPickupEvent`；
2. `MaidSpellBookWatcher` → `invalidateBooks()` → `booksRefreshedAt = Long.MIN_VALUE`；
3. 下一 tick `state()` 判定「实体重载」，把 `s.casting` 连状态一起抹掉，**不打任何日志**。

瞬发法术在起手的同一 tick 就结算完了，碰不到这条路；只有多 tick 的 CONTINUOUS 会被抹。所以现象是「虹吸射线永远放不完」，实际上是**任何多 tick 法术都放不完**。

项目里其它四处同类减法（`SpellSupport.state`、`BladeDriver` 的 SA 冷却、`books()`、`diagnose()`）都有 `!= Long.MIN_VALUE` 守卫，**只有 `IronsCaster.state()` 这一处漏了**。

改动：两个比较都先排除哨兵值（`castingFinishTick != 0L`、`booksRefreshedAt != Long.MIN_VALUE`），并在真的作废一个正在吟唱的法术时打一行 DEBUG 日志，不再静默。

### 3. 虹吸射线全程扫空（cast data 给错了类型）

`RayOfSiphoningSpell.onServerCastTick` / `onCast` 只认 `CastingMobAimingData`：

``java
if (playerMagicData.getAdditionalCastData() instanceof CastingMobAimingData aimData && entity instanceof Mob mob) {
    aimData.updateAim(mob.getTarget(), 0.15F);
}
``

我们统一塞的是 `TargetEntityCastData`，所以瞄准分支一次都没进，`onCast` 只能退回 `entity.getLookAngle()`——女仆一边追一边打，射线基本全程扫空。铁魔法自己的 `AbstractSpellCastingMob` 对这个法术就是专门 `new CastingMobAimingData()`。

改动：新增 `castDataFor(spell, target)`，用 `spell.getEmptyCastData()` 的类型判断（不硬编码法术 id），是 `CastingMobAimingData` 就建一份并 `updateAim(target, 1.0F)` 落到目标身上，之后每 tick 由法术自己插值跟随；否则仍用 `TargetEntityCastData`。

### 4. 0.6.1 的 A3 修复已验证生效

本轮连段分布里 `double_edged_reforged:dual_combo_a1/a2/a3` 分别 11/8/9 次，`dual_combo_a3` 正常进入我们的 dual 帧表分支；`slashblade:combo_a1/a2/a3` 9/8/10 次走单持分支。SA 释放 12 次、降档 0 次、跳过 3 次（魂不足）。两把刀账目独立：耐久全程 `0/104` 与 `0/40`，杀敌数每次只 +1。

### 验证

- 编译：`BUILD SUCCESSFUL`，仅 `ResourceLocation(String,String)` 既有 deprecation 警告。
- dev 冷启动（无铁魔法/无双刃重铸）：`Done (5.453s)`，任务注册正常，无 `NoClassDefFoundError`。
- 双持与法术路径仍只能真机验证：dev 带双刃重铸必崩（`f_256913_`）、带铁魔法必崩（`m_20291_`），均为第三方 dev-only 映射缺陷。

## 0.6.1（2026-12-15）— 双持 A3 刀光修复 + 双持掉线诊断

0.6.0 实机一轮（2 分 44 秒、33 刀、30 杀，零崩溃）暴露三个问题。

### 1. 双持时主手 A3 完全没有刀光

「双刃重铸」的 `DualComboRedirectHandler` 在 `BladeMotionEvent` 里把 `slashblade:combo_a3` 重定向成 `double_edged_reforged:dual_combo_a3`。日志里主手连段实测就是 `dual_combo_a3`，而我们的 `isComboA3` 只认裸刀的 id，于是走了「未知状态」分支，一次刀光都没发。

更关键的是它的时间轴：

``java
.addTickAction(TimeLineTickAction.getBuilder()
    .put(getTicksFromFrames(3.0), e -> AttackManager.doSlash(e, -70.0F, false, false, 0.66F))
    .put(getTicksFromFrames(8.0), e -> 在 OFFHAND 上下文里 doSlash(e, 105.0F, ...))
    .build())
``

`TimeLineTickAction.accept` 是 `timeLine.get((int) adjustElapsed)` —— **只在刚好等于预定 tick 时触发**。我们原来「未知状态只在 elapsed≥1 调一次 tickAction」的做法，等于把 frame 3 / frame 8 全漏掉。

改动：
- `isComboA3` 同时认 `slashblade:combo_a3` 与 `double_edged_reforged:dual_combo_a3`；
- dual 版按它自己的时间轴复刻：frame 3 主手 `doSlash(-70°, 0.66)`，frame 8 在 `withOffhand` 上下文里 `doSlash(105°, 0.66)`，保证第二段按副手刀结算；
- 其它未知连段/SA 状态改为**每 tick** 调 `tickAction`（对齐玩家 `ItemSlashBlade.inventoryTick` 的行为），不再一次性调用。

### 2. 双持判定间歇掉线（待定位）

33 刀里 14 刀落在 `双持=false`，集中在 5 个窗口（19.4–20.5、24.4–25.3、38.5、39.2、45.2、48.2、53.5），其中两个窗口紧跟在副手 SA 之后。`isDualWielding` 只依赖「主副手都是带 BLADESTATE 的拔刀剑」，所以只能是副手槽当刻不满足。

本轮无法从日志判断是谁动的（我们的代码里只有 `restoreBladeDurability` 会在「刀碎」时写副手槽）。新增诊断：`双持=false` 时打印副手物品、是否为空、是否拔刀剑、是否有 BLADESTATE、开关与模组加载状态。

### 3. 杀敌数日志口径误导（不是 bug）

`KillCounter` 在 `LOWEST` 优先级、比我们晚跑，所以「SlashBlade 已记」的那次击杀，我们打印到的 `杀敌数` 还是 +1 之前的值，看上去会跳号。日志改为标注是「本模组+1」还是「SlashBlade 稍后记」，并带上刀耐久上限用于区分是哪把刀。

另外更正 0.6.0 的一处说法：`ItemSlashBlade.isInMainhand` 被双刃重铸 mixin 强制返回 false，副手刀**不会**因为补了 `inventoryTick` 就跑 `ComboState.tickAction`；补它的真实收益是让 `SlashBladeEvent.UpdateEvent` 为副手刀触发，从而让双刃重铸的 `pushExtraBladeContext` 生效。

## 0.6.0（2026-12-15）— 按「拔刀之招 2.2.1」的思路重写副手驱动

拆完 `车万女仆_拔刀之招双持统一版[TLM_DangDang]2.2.1` 后，补上 0.5.0 欠的两处硬伤。

### 1. 副手伤害终于归属副手刀（`HandAttributes`）

拔刀剑把攻击力挂在物品的 `MAINHAND` 属性修饰符上，原版只给「装备在对应槽位」的物品应用。女仆的副手刀在 OFFHAND 槽，它的修饰符永远不会进实体属性表，于是副手那一刀算出来的是**主手刀的攻击力** —— 两把刀面板差越大错得越明显，也直接违背「各算各的」。

双刃重铸本来处理了这件事，但 `DualWieldContext.withAttackAttributes` 第一行是：

``java
if (entity instanceof Player && slot != EquipmentSlot.MAINHAND) { ... } else { action.run(); }
``

女仆走 else，什么都没换。2.2.1 用 mixin 拦这个私有静态方法给女仆补；这里不跟它：新增 `combat/HandAttributes`，在副手挥刀的作用域里摘主手修饰符、挂副手修饰符、`finally` 还原。

- 不用 mixin，不依赖第三方私有实现，双刃重铸换版本不会把注入点改崩；
- 深度计数防重入（刀光/SA 结算里可能再触发一次挥刀）；
- 主副手任一为空、或两边都没有修饰符时直接执行，不做多余改动。

### 2. 副手刀补上 `inventoryTick`

原版只给玩家背包和主手推 `Item#inventoryTick`，副手槽不推。于是副手刀的 `BladeState` 里依赖 tick 的部分——封印倒计时、自动修复、部分刀的特效——在副手上是停的。

`BladeDriver.tickCombo` 每 tick 先调一次 `stack.getItem().inventoryTick(stack, level, maid, 0, true)`，只在「装了双刃重铸 + 双持开关开 + 副手是刀」时执行；异常只记一次日志，不会刷屏。

### 3. SA 四档兜底

0.5.0 只试 `Jackpot → Success`，有些刀只实现了 `Super` 或 `Fail`，会被误判成「这刀没有 SA」。改为 `Jackpot → Success → Super → Fail` 逐档试，降档时 debug 日志会写明用了哪一档。

### 没跟它改的部分

- **出刀节奏**：它主手 4 tick 节拍器 + 副手独立 4 tick 节拍器，实际是双刀同时输出；我们的原始需求是「左右手交替出刀」，保持交替六段不变。
- **副手伤害通道**：它走 `doSlash` 刀光实体，我们走 `doMeleeAttack` 真近战 + 双刃重铸的 0.75 副手倍率。
- **追击**：它反射放大 `EntityMaid.RESTRICT_RADIUS` 到 64 让原生 `SetWalkTarget` 追得远，我们已经在 M1 用「直接下导航 + 全距离粘性」解决。
- **渲染**：它自绘 `GeoLayerMaidDualBladeRenderer` 接管双手刀并关掉 TLM 的持物动画控制器；我们暂不动渲染，先用实测确认副手刀在模型上是否可见。

### 验证

`BUILD SUCCESSFUL in 20s`；dev 无该模组冷启动 `Done (5.613s)`，`HandAttributes` 未被加载（只在副手挥刀时调用），单刀路径不受影响。双持真机行为仍需实测。

## 0.5.0（2026-12-15）— M3：双刃重铸同源双持

装了「双刃重铸」（`double_edged_reforged`）时，女仆左右手各持一把拔刀剑，交替出刀；每把刀各自结算魂、耐久、连段与 SA。没装时行为与 0.4.3 完全一致。

### 为什么能直接复用双刃重铸，而不是自己抄一遍

拆源码确认三件事：

- `LivingEntityMixin` 把 `getMainHandItem()` 重定向到「当前激活的刀上下文」，注入点在方法头，对**任意 LivingEntity** 生效，不限于玩家；
- `DualWieldContext.withBlade(entity, stack, state, slot, action)` 是公开 API，内部只有 `entity instanceof Player` 时才额外换攻击属性，生物走「只切上下文」分支；
- `AttackManagerMixin` 给 `doSlash` 乘副手倍率（`offhandDamageMultiplier`，默认 0.75）、给刀光打槽位标签，也是按 LivingEntity 写的。

所以把整段挥刀包进 `withBlade(..., OFFHAND, ...)`，`AttackManager.doMeleeAttack` 内部读到的 `getMainHandItem()` 就是副手刀，SlashBlade 那套魂/耐久/连段/SA 自动归属副手刀，不需要我们复制任何战斗逻辑。

### 改动

- 新增 `compat/dual/DualWieldCompat`：`isLoaded()` 用 `ModList.get().isLoaded("double_edged_reforged")` 判定，真实现放在私有嵌套类 `Impl` 里，未装该模组时不会被类加载，玩家不会因为缺依赖崩溃。暴露 `isLoaded/isDualWielding/offhandRatio/withOffhand/activeBlade`。
- `Config` 新增 `[combat] dualWield`（默认 `true`）：装了双刃重铸且主副手都是拔刀剑时的总开关。
- `BladeDriver` 重写为双持版：
  - 状态拆成 `int[] combos = new int[2]` + `SwingPlan[] plans` + `lastSwingHand`，按手独立记账；
  - 新增 `raw(maid, slot)`，一律走 `getItemBySlot` —— 双持上下文里 `getMainHandItem()` 会返回副手刀，不能用来做自己的记账（这是本阶段最容易踩的坑）；
  - `pickSwingSlot`：按两手累计出刀数的奇偶轮换（奇数出副手、偶数出主手），副手不是刀时回落主手；
  - `swing(...)` 显式传 blade/state/slot，副手用 `offhandRatio()` 作为 comboRatio 传入，耐久还原按槽位写回，`syncHands` 同时同步双手；
  - `tickCombo` / `tryArts` / `advanceCombo` 全部按手分派，副手的连段在上下文里 tick；
  - 修复自造 bug：`advanceCombo` 里 `startPlan` 曾传 tick 0，导致 elapsed 巨大、下一 tick 立即触发刀光；改为按 `maid.tickCount` 起算。
- `MaidSoulHandler` 改用 `BladeDriver.bladeForKill(maid)`：优先取当前激活刀上下文，其次按上一次出刀的手兜底。刀光/SA 延迟结算时仍能记到正确的那把刀上。

### 副手刀从哪来

玩家手动把第二把拔刀剑放进女仆 GUI 的副手槽（`MaidMainContainer` slot 1，坐标 121,77）。不自动复制玩家副手的刀——那会让女仆凭空多出一把。

### 验证边界

- dev 环境**无法**加载双刃重铸 2.3.1：它在 `LegendRelicLibCompat.<clinit>` 里引用 SRG 字段 `f_256913_`，dev 命名映射下不存在，必崩 `NoSuchFieldError`。属第三方模组 dev-only 缺陷（与铁魔法 `irons_lib` 的 `m_20291_` 同类），只能真机验证。
- dev 无该模组时的冷启动已通过：`Done (5.634s)`，`DualWieldCompat.LOADED=false`，单刀路径不受影响。

## 0.4.3（2026-12-15）— 修杀敌数双计

0.4.2 实机一轮（4 分 46 秒、127 次击杀）暴露：女仆每杀一只怪，刀上的「杀敌数」涨 2。日志里 `杀敌数=601` 起，127 条击杀相邻差值全是 2，末值 853。

### 根因

SlashBlade 的 `KillCounter#onLivingDeathEvent` 判定条件是：

``java
Entity trueSource = event.getSource().getEntity();   // 注意是 getEntity()，不是 getAttackingPlayer()
if (trueSource instanceof LivingEntity le) {
    ItemStack stack = le.getMainHandItem();
    if (stack.getCapability(BLADESTATE).isPresent()) state.setKillCount(state.getKillCount() + 1);
}
``

女仆正好满足「LivingEntity + 主手带 BLADESTATE」，所以它本来就会记一次；`MaidSoulHandler` 又补了一次。0.1/0.2 时代写那句注释时只看了 `onXPDropping`（那个确实只认 `getAttackingPlayer()`，女仆击杀拿不到 XP，所以**魂必须我们补**），把「杀敌数」也当成同一回事了。

### 改动

- `MaidSoulHandler` 新增 `slashBladeCountsKill(DamageSource)`，逐字复刻 `KillCounter` 的判定：`source.getEntity() instanceof LivingEntity` 且主手非空、带 `CapabilitySlashBlade.BLADESTATE` → SlashBlade 已记，跳过我们的 +1。
- 只有它统计不到的路径（刀光/SA 的 `source` 不是持刀生物本体）才由我们补，结果恒定为「一次击杀 +1」。
- 魂的补记逻辑不动（`onXPDropping` 需要 `getAttackingPlayer()`，女仆击杀永远为 null）。

## 0.4.2（2026-12-15）— 书源对齐「万法皆通」

0.4.1 只扫主手/副手/TLM 饰品栏，而这三处都不是玩家实际放书的地方。拆完「万法皆通」后按它的三通道重写。

### 女仆的书到底能放哪

| 通道 | 容器 | 槽位由谁提供 |
| --- | --- | --- |
| 双手 + 背包 | `EntityMaid#getAvailableInv(true)` | TLM 原生，格数由背包等级 `getAvailableMaxContainerIndex()` 决定 |
| Curios 饰品槽 | `CuriosApi.getCuriosInventory(maid)` | **TLM 数据包** `data/touhou_little_maid/curios/entities/curios.json` 把 `spellbook`/`scroll` 等槽授给 `touhou_little_maid:maid`；铁魔法只提供槽定义与物品标签 |
| TLM 自己的饰品栏 | `getMaidBauble()` | 只收 `BaubleManager.bind` 注册过的 `IMaidBauble`，铁魔法书放不进去 |

远古法典 = `irons_spellbooks:netherite_spell_book`，在 `data/curios/tags/items/spellbook.json` 里，所以走第二条通道。

**卷轴不需要单独支持**：`ISpellContainer.isSpellContainer` 查的是 capability `irons_spellbooks:spell_container`，而 `Scroll` 本身就是单格容器（`getSpellSlotFromStack` = `ISpellContainer.getOrCreate(stack).getSpellAtIndex(0)`），扔进背包就会被当成「只有一条法术的书」收走。

### 改动

- `IronsCaster.books()` 改为扫 `getAvailableInv(true)` + TLM 饰品栏 + Curios 槽，不再单独扫主副手（已含在第一条里，避免重复）。
- 新增 `compat/curios/CuriosCompat`（门面，零 `top.theillusivec4.*` 引用）+ `CuriosBooks`（真实现，`findCurios(ISpellContainer::isSpellContainer)`）。没装 Curios 时整条静默跳过。
- 新增 `spell/MaidSpellBookWatcher`：`LivingEquipmentChangeEvent`、`MaidBackpackChangeEvent.PutOn/TakeOff`、`MaidBaubleChangeEvent.PutOn/TakeOff`、`MaidPickupEvent.ItemResultPost` 触发缓存标脏；Curios 侧由 `CurioChangeEvent` 触发。换书立刻生效，不用等重扫。
- **定时重扫保留为兜底**（40 tick）：TLM 没有「背包内容变化」事件，玩家用 GUI 直接往背包塞书不发任何事件，只能靠它。
- `build.gradle` 加 `compileOnly fg.deobf('curios:curios-forge:5.14.1+1.20.1')`；`mods.toml` 加可选依赖 `curios [5.14.1,)`。

### 与「万法皆通」的两点差异（有意为之）

- 它维护一份「已收集法术书」账本，靠事件增删；我们只把缓存标脏后重扫。女仆数量级不大，重扫比维护一份可能失真的账本更稳。
- 它不消耗卷轴（`Scroll.removeScrollAfterCast` 要 `ServerPlayer`），我们也不消耗。女仆这边由「咒力」限流，不会因此变成无限法术。

### 验证

- `BUILD SUCCESSFUL`。
- **不装 Curios、不装铁魔法**的 dev 服务端冷启动 `Done (6.655s)`，无 `NoClassDefFoundError`，任务注册正常 —— 两个软依赖门面的缺席路径成立。
- 产物 87,553 B，SHA256 `5854A9A06977C9FE7E20C95AFA2B026A67C53C9FB151B496DD14FA4EFF86CA33`，已装入测试实例（0.4.1 移入 `mods-disabled`）。
- 带铁魔法的 dev 服务端仍被 `irons_lib 2.4.0` 的 dev-only refmap 缺陷挡着，三通道实际读取只能在实际客户端验证。

## 0.4.1（2026-12-15）— M2 全量体检

对法术层（内置四法术 + 铁魔法链路）逐类审计后修掉的问题。**没有新增玩法，全部是正确性/健壮性修复。**

### 铁魔法链路：对齐官方非玩家施法路径

拿 `javap` 把铁魔法自己的 `AbstractSpellCastingMob`（它给「巫师」类怪物用的施法基类）拆出来对照，发现我们手搓的流程漏了三处、错了一处：

| 项 | 0.4.0 | 0.4.1 | 后果 |
| --- | --- | --- | --- |
| 施法来源 | `CastSource.SPELLBOOK` | `CastSource.MOB` | SPELLBOOK 会让部分法术走「玩家手持书」分支（玩家冷却、创造模式判定、玩家 UI 同步），女仆没有这些 |
| 收尾钩子 | 只手动 `resetCastingState` | 调 `spell.onServerCastComplete(...)` | 召唤/收束类法术把真正的逻辑放在这个钩子里，漏掉等于法术只放了一半 |
| 收尾结算 | 所有类型都补一次 `onCast` | 只有 `LONG`/`INSTANT` 补 | `CONTINUOUS` 的伤害已在吟唱中按段落打完，再补一次就是多打一下 |
| 槽位常量 | 硬编码 `"mainhand"` | `SpellSelectionManager.MAINHAND` | 跟随上游改动，避免字面量漂移 |

### 铁魔法链路：状态与异常

- **吟唱期间不再被平A打断**：`BladeDriver.performAttack` 开头加 `IronsCompat.isCasting` 早退。此前 TLM 原生近战（或别的模组调 `doHurtTarget`）会在吟唱中途触发一次挥刀，把 `lockSwing` 排好的窗口冲掉。
- **目标死亡/卸载即断唱**：此前会继续吟唱并对空气结算，还白占一个挥刀窗口。
- **起手异常退款**：`initiateCast`/`onServerPreCast` 抛异常时，已扣的咒力原路退回（`SpellSupport.refund`），状态清干净。
- **换存档脏数据窗口**：`IronsCaster` 补上和 `BladeDriver`/`SpellSupport` 一致的 400 tick 判定。此前换世界后 `tickCount` 归零，旧的冷却/吟唱时间戳会让女仆永远不放法术。
- **`forget` 释放强引用**：`MagicData` 里的 `TargetEntityCastData` 强引用目标实体，卸载时显式复位，避免拖住已卸载的怪。
- **待命诊断日志**：书里有法术却一个都放不出来时，每 200 tick 报一次「书上法术 N / 冷却中 N / 咒力不足 N」。此前这种情况日志里一个字都没有，只能看到女仆拿着书干站着。

### 内置四法术

- **初始咒力落盘**：`spellChargeStart` 此前只写内存不写 NBT，女仆在第一次涨/掉咒力之前被卸载，下次加载又回到初始值。现在首次读取即写入 `persistentData`。

### 已知行为（不是 bug，需要知道）

- **法术书要放副手**。TLM 女仆 GUI 的两个手持槽是主手（刀）和副手；饰品槽只收 `IMaidBauble`（`BaubleItemHandler.isItemValid` → `BaubleManager.getBauble(stack) != null`），铁魔法法术书放不进去。代码仍然扫饰品槽，是为了将来有人做适配器。
- **装了铁魔法后，内置四法术整体让位**，包括「无目标时也能自救」的止血。铁魔法链路要求有目标才起手，所以脱战自愈需要靠书里的治疗法术 + 有目标。要不要保留止血作为兜底，等实测后再定。
- 女仆没有铁魔法的手部吟唱动画（需要 mixin `SyncedSpellData.doSync`，本版未做）。

### 验证

- `BUILD SUCCESSFUL`，只剩已知的 `ResourceLocation(String,String)` deprecation 警告。
- 无铁魔法 dev 服务端冷启动 `Done (6.644s)`，日志可见 `maid task registered: tlm_bladespell:blade_spell`，无 FATAL；唯一 ERROR 是 TLM 的 patchouli 战利品表（dev 未装帕秋莉，与本模组无关）。
- 带铁魔法的 dev 服务端仍受 `irons_lib 2.4.0` 的 dev-only refmap 缺陷阻塞，铁魔法链路只能在实际客户端验证。
- 产物 81,841 B，SHA256 `2C03AC28A1FBA08931B604F48238C1FD85E92108ED5358802DF0B699E0749D83`，已装入测试实例（0.4.0 移入 `mods-disabled`）。

## 0.4.0（2026-12-14）— M2 改接铁魔法

按「像万法皆通那样用铁魔法」的要求，把法术层从自研四法术切到**铁魔法（Iron's Spells 'n Spellbooks 1.20.1-3.16.4）真法术**。剑仍是主循环，铁魔法只负责「放什么」。

- **软依赖门面**：`compat/irons/IronsCompat` 里没有任何 `io.redspace.*` 引用，靠 `ModList.isLoaded("irons_spellbooks")` 缓存判定，`tick/forget` 全程 try/catch。没装铁魔法时整条链路静默跳过，行为回到 0.3.0。
- **施法者**：`IronsCaster` 给每个女仆挂一份 `MagicData(false)`（静态 UUID 表，随 `MaidLifecycleHandler` 清理），走 `initiateCast → 每 tick handleCastDuration + onServerCastTick → 结束时 onCast` 的官方生命周期；`CastSource.SPELLBOOK`。
- **法术来源**：扫女仆主手/副手/Curios 槽里的法术书（`ISpellContainer`），按法术等级排序取可用的；结果缓存 40 tick。
- **瞄准**：3.16 的 `Utils.preCastTargetHelper` 是纯射线检测，所以施法前直接把女仆视角 `lookAt` 到目标眼睛，不写 mixin。
- **资源**：**不用铁魔法法力池**，继续用「咒力」（命中/击杀/时间积累），`[spell] ironsChargeScale=0.5` 把铁魔法法术的法力消耗折算成咒力，`ironsCooldownScale=1.0` 缩放冷却。这样不必给女仆注入 MAX_MANA 等玩家属性。
- **配置**：新增 `[spell] useIronsSpellbooks / ironsChargeScale / ironsCooldownScale`，原有四法术参数保留（关掉铁魔法时仍可用）。
- **元数据**：`mods.toml` 加可选依赖 `irons_spellbooks [1.20.1-3.16.0,)`；`build.gradle` 加 `compileOnly fg.deobf('irons_spellbooks:irons_spellbooks:1.20.1-3.16.4')`。

验证：

- 无铁魔法的 dev 服务端 `Done (6.637s)`，模组正常装载，链路不报错。
- **带铁魔法的 dev 服务端跑不起来**：`irons_lib 2.4.0` 的 `SoulFireEntityMixin` 用 SRG 名 `m_20291_` 做 `@Shadow`，而它自己的 refmap 里没有这条映射，dev 的 official 映射下定位不到 `getSharedFlag`。这是第三方库的 dev-only 缺陷（生产环境方法名本来就是 SRG，不受影响），已在本地副本手工补映射也未通过，因此铁魔法链路只能在实际客户端验证。

已知限制：女仆没有铁魔法的手部吟唱动画（需要 mixin `SyncedSpellData.doSync`，本版没做）。

## 0.3.0（2026-12-14）— M2：法术辅助层

剑仍然是唯一的主输出，法术只做四个战术插槽。设计上有两条硬约束：

- **咒力只能靠剑攒**：平A 命中 +4 / 击杀 +18 / 每 40 tick 自然回 1，上限 100；
- **施法占用挥刀窗口**：每次施法都会把下一刀往后推（止血 12 tick，其余 8~10 tick），
  所以法术的密度天然低于平A，不可能反客为主。

### 新增

- `spell/SpellSupport`：咒力、施法决策、四种法术的效果/粒子/音效、主人动作栏提示
- `spell/SpellType`：四个插槽的枚举，顺序即优先级（越靠前越"救命"）
- `spell/MaidSpellTicker`：挂在实体 tick 上的每 tick 钩子，和 `MaidComboTicker` 同一套做法
- `BladeDriver#lockSwing`：占住下一段挥刀窗口，只延长不缩短
- 配置段 `[spell]`：总开关、咒力上限/初始值、命中与击杀回咒、自然回复间隔、
  四个法术各自的开关/消耗/冷却、剑气伤害、主人提示

### 四个插槽

| 法术 | 触发条件 | 效果 | 默认消耗 / 冷却 |
| --- | --- | --- | --- |
| 止血 | 自己或 12 格内主人血量 ≤ 40% | 治疗 8 + 生命恢复 II 5s + 解火 | 35 / 15s |
| 战意 | 有目标且身上没有力量 buff | 自己与主人的力量 I、速度 I 各 10s | 30 / 30s |
| 缚锁 | 5 格内 ≥3 个敌人，或目标在刀外且 8 格内 ≥2 个 | 8 格内敌人缓慢 IV + 虚弱 I 各 4s | 40 / 12s |
| 剑气 | 目标残血（≤50%）且在刀外 14 格内、有视线 | 8 点魔法伤害（无视护甲） | 45 / 10s |

### 设计取舍

- **不做成行为树里的 Behavior**：女仆的大脑活动会在脱战、坐下、骑乘时切换，
  work 活动不一定每 tick 都被 tick，而止血需要在"没有目标"时也能放。
  改成实体 tick 钩子后，M1 已验证的索敌/追击行为树一行没动。
- **减伤窗口**：决策每 4 tick 做一次，避免缚锁每 tick 数周围的怪；咒力不足时直接跳过，不做任何世界查询。
- **剑气要清无敌帧**：`target.invulnerableTime = 0` 后才结算，否则会被上一刀的 i-frame 吃掉。
  伤害走 `indirectMagic`，击杀仍能被 `MaidSoulHandler` 归因到女仆，照常补魂/补杀敌数/回咒。
- **`MaidSoulHandler` 的顶部早退**：原先「魂与杀敌数都关掉就直接返回」会连带关掉击杀回咒，
  已改为三个开关全关才返回。

### 验证

- `gradle build` 通过，产物 `tlm_bladespell-1.20.1-0.3.0.jar`（71,069 B）
- dev 服务端两次冷启动均到 `Done (6.3s / 6.6s)`；第二次用已存在的配置文件启动，
  没有任何 `Incorrect key spell.*` 纠正告警，说明 `[spell]` 段与默认值可稳定往返
- 生成的 `config/tlm_bladespell-common.toml` 四个段齐全
- 施法效果本身（粒子/音效/伤害数值）仍需客户端实战确认

## 0.2.13（2026-12-14）— 全量体检与优化

0.2.12 实测已通过：追击寻路成功、三连 A1/A2/A3 各 7 次、SA 正常扣魂、
女仆击杀补魂、强制索敌生效、无异常堆栈。本版在此基础上做体检修复与优化。

### 修复（隐患）

- **战斗状态内存泄漏 / 换世界后不出刀**：`BladeDriver` 的 5 张静态表按 UUID 存状态，
  但 `forget()` 从未被调用。女仆死亡、区块卸载、退出存档后条目永久堆积；
  更严重的是排程用的是 `level.getGameTime()`，换存档后同 UUID 女仆会带着上一个世界的
  大数值，导致 `gameTime >= nextAttackTick` 永远不成立。
  现在合并为单张 `CombatState` 表，计时改用实体自身的 `tickCount`，
  新增 `MaidLifecycleHandler` 在 `EntityLeaveLevelEvent` 清理，并加脏数据窗口保护
- **刀被女仆用过后永久不坏**：旧版给刀挂 `Unbreakable` 后不摘除，标记会随 NBT 存档，
  玩家把刀拿回去就得到一把永不磨损的刀。现在 `Unbreakable` 只在伤害结算期间存在，
  `finally` 里立即摘掉，且只摘本模组挂的那一份，不动玩家自己做的不可破坏
- **`MaidAttackInterceptor` 空指针**：`maid.getTask()` 为 null 时会直接 `getUid()` NPE，
  已补空值判断（其余 handler 早已有此保护）
- **任务图标缓存被污染**：`icon()` 直接返回缓存的 `ItemStack` 实例，调用方改 NBT 会污染缓存，
  改为返回副本
- **诊断日志打两遍**：`MaidDebugHandler` 没过滤客户端，服务端/渲染线程各输出一次，
  现在只在服务端输出
- **无关死亡刷屏**：`MaidSoulHandler` 对世界里每一次非女仆击杀都打一行「死亡事件跳过」，
  已移除

### 新增

- **女仆击杀累加杀敌数**：重锋 `KillCounter` 只统计玩家击杀，女仆打的怪不计入，
  tooltip 杀敌数不涨、靠杀敌数解锁的内容也拿不到。新增 `maidKillCount`（默认开）
- 配置项 `searchRange`（默认 32）、`homeSearchRange`（默认 10）、`chaseSpeed`（默认 0.65）
- `pack.mcmeta`（pack_format 15）

### 优化

- **攻击距离每 tick 只算一次**：`attackReach()` 每次都会新建一个属性 Multimap，
  而追击/出刀行为每 tick 会调用多次；改为按 `tickCount` 缓存
- **一刀只发一次装备同步包**：原先耐久还原、SA、收尾各发一次，合并为结算末尾一次
- **去掉重复索敌**：`BladeAttackBehavior` 里的兜底扫描与 `MaidTargetBehavior` 重复，已移除
- 耐久保护关闭时才做攻击前快照，避免无谓的 `ItemStack.copy()`
- `debug` 默认改为 `false`（已有配置文件保留原值，不影响当前测试实例）

### 文档 / 元数据

- `mods.toml`：显示名改为中英双语；描述如实说明「法术辅助与双刃重铸双持尚未实现」
- `DEPENDENCIES.md`：删除 GeckoLib 必需项（TLM 1.5.3 已内置），依赖 jar 从 4 个减为 3 个
- `README.md`：同步到 0.2.13 的代码结构与实现要点（此前停留在 0.2.10）

### 验证

- `gradle build` 通过，产物 `tlm_bladespell-1.20.1-0.2.13.jar`（57,060 B）
- dev 服务端冷启动到 `Done (12.701s)`，日志出现
  `[tlm_bladespell] maid task registered: tlm_bladespell:blade_spell`，无模组加载错误
- 生成的 `config/tlm_bladespell-common.toml` 三段齐全，`maidKillCount` / `searchRange` /
  `homeSearchRange` / `chaseSpeed` 均正确落盘
- 已装入测试实例并校验 SHA256 一致；实例配置已迁移到新分段，`debug` 保留为 `true`
- 战斗表现（三连 / SA / 魂 / 耐久 / 强制索敌）仍需客户端实测确认

## 0.2.12（2026-12-14）

### 修复（依据 0.2.11 实测日志定位）

0.2.11 日志证明强制索敌本身是通的：玩家动手后出现
`强制索敌：女仆=901 目标=161`，随后 `击杀=铁傀儡 加魂=5`。
真正卡住的是**女仆不去追击**，以及**目标被反复清空/切换**：

``text
直接索敌：目标=807 距离=18.8 → 27.5 → 25.4 → 26.4
直接索敌：目标=865 距离=23.9 → 24.2 → 19.8 → 27.8 → 30.9
诊断：target=none memTarget=none
``

距离始终 18~31 格，女仆贴着主人不动，所以永远进不了 4.5 格出刀判定。

- **新增 `MaidChaseBehavior`（追击）**：原版
  `SetWalkTargetFromAttackTargetIfTargetOutOfReach` 要求 `WALK_TARGET` 为空，
  而 TLM 的 `MaidFollowOwnerTask` 在核心活动里以更高优先级（3）不断把
  `WALK_TARGET` 设成主人，这条行为几乎抢不到；它内部还写死 `closerThan(target, 3.0)`，
  与拔刀剑 4.5 格不一致。改为在 work 活动里每 tick 清掉指向主人的 `WALK_TARGET`
  并直接下导航指令，每 5 tick 或路径结束时重算路径
- **新增 `MaidStopAttackBehavior`（脱战）**：不再使用原版
  `StopAttackingIfTargetInvalid`（它内部会再判一次 `mob.canAttack`，
  可能把刚强制索敌选上的中立目标立刻清掉）。脱战判定与索敌、追击、出刀
  共用 `BladeTargeting.isValid`，并输出 `脱战` 日志说明原因
- **目标粘性改为全距离**：只要当前目标仍合法且在搜索范围内就一直咬着它，
  不再因为旁边出现更近的怪而每 20 tick 换目标（此前在几只远距离史莱姆之间
  反复横跳，路径永远走不完）
- 新增 `追击` 日志，输出距离与寻路是否成功

## 0.2.11（2026-12-14）

### 修复

- **0.2.10 的强制索敌仍可能被 `StopAttackingIfTargetInvalid` 立刻清掉**：
  停止攻击的判定还在用 `maid.canAttack(target)`。如果 TLM 的攻击名单/数据把某个
  中立生物判成不可攻击，0.2.10 虽然能把它选成目标，但同一 tick 的停止条件会把它清空，
  表现就是「日志有强制索敌，但女仆还是不动」。
  现在停止条件改用 `BladeTargeting.isValid`，与索敌、出刀行为使用同一套判定
- **新增中立生物兜底**：`BladeTargeting` 先走 `maid.canAttack`；若它拒绝了一个中立生物，
  再按 TLM 原版 `DefaultMonsterType` 的三条规则兜底：玩家攻击了它、它攻击了玩家、
  它攻击了女仆。玩家、村民、已驯服宠物、`MaidNoAttack` 仍然被排除
- 诊断日志新增 `valid=`，用于区分 `maid.canAttack=false` 但强制索敌兜底为 true 的中立目标

## 0.2.10（2026-12-14）

### 修复

- **TLM 强制索敌丢失**：`TaskBladeSpell` 删掉了只认 `Enemy` 的 `canAttack` 覆盖，
  改为继承 TLM `IAttackTask` 的默认判定。现在中立生物也会按车万女仆原版规则处理：
  玩家攻击了它、它攻击了玩家、或它攻击了女仆时，女仆会把目标切过去。
  玩家、已驯服生物、`MaidNoAttack`、攻击名单仍然受保护
- **强制索敌优先级**：新增 `BladeTargeting`，每 tick 检查主人正在打的目标 /
  正在打主人或女仆的目标，优先于「附近最近的怪」；旁边有更近的史莱姆时，
  也不会把玩家刚动手的目标抢掉
- **攻击距离双保险**：`attackReach` 同时计算「属性当前值」和「2.0 + 主手刀
  `ENTITY_REACH` modifier」，取较大值。某些情况下女仆的 `AttributeMap`
  只保留 2.0 基座、拔刀剑的 +2.5 没并进去，旧逻辑会只按 2.0 算，导致
  「拔刀剑额外距离失效」；现在即使 modifier 没进属性，也至少按 4.5 格判定
- 索敌日志新增 `强制索敌`，与普通 `直接索敌` 区分

## 0.2.9（2026-12-14）

### 修复

- **攻击距离仍偏短**：0.2.8 错用了玩家的 `ENTITY_REACH - 1.0` 换算。
  车万女仆的基座是 `ENTITY_REACH = 2.0`，而且 `EntityMaid#m_142593_`
  直接拿 `ENTITY_REACH` 当攻击距离，不减 1。正常拔刀剑应为
  `2.0 + 2.5 = 4.5` 格；0.2.8 只算出 3.5，导致目标在 3.6 格时仍然不出刀
- 现在日志里的 `攻击距离` 应显示 `4.50` 左右（断刀约 `3.25`）

## 0.2.8（2026-12-14）

### 修复

- **拔刀剑额外距离失效**：`isInAttackRange` 不再写死 3 格。优先读取女仆的
  `ForgeMod.ENTITY_REACH`；女仆通常没有这个属性，则按玩家公式
  `3.0 + 主手刀 modifier - 1.0` 补回（正常刀 +2.5，断刀 +1.25），
  再叠加目标碰撞箱半径。日志里的「判定距离」会打印实际值
- **索敌来回换目标**：`MaidTargetBehavior` 改成粘性目标。
  当前目标存活且在 12 格内时不再每 20 tick 重选；只有目标失效，
  或新目标比当前目标近 6 格以上才切换，避免史莱姆分裂时女仆在几只之间折返

## 0.2.7（2026-12-14）

### 修复

- **攻击距离**：`BladeAttackBehavior` 与 `BladeDriver` 增加 3 格（含双方碰撞箱）命中距离检查。
  目标在 20 格外时只走路接近，不再隔空扣血
- **连段**：不再依赖玩家 `progressCombo`/`L_CLICK`，改成女仆专用的
  `A1 → A2 → A3` 固定三连；A3 的两次刀光分别在第 2、6 tick 手动触发，
  下一刀至少等 10 tick，避免第二段被吞
- **SA**：新增 `MaidComboTicker`，由服务端每 tick 推进女仆的 ComboState。
  次元斩·绝在第 1 tick 只生成 **一次** `EntityJudgementCut`；
  不能直接每 tick 调 `ComboState.tickAction`，因为 `TimeLineTickAction` 不会移除已执行项，
  会导致每 tick 重复召次元斩、瞬间刷出大量击杀和魂
- **魂异常**：0.2.6 日志中的 96,014 魂来自 22:20:52 玩家完成的「精炼」，
  重锋按 `(精炼增量) × min(5000, 附魔等级×10)` 加魂，同时最大耐久 40→104；
  女仆每次史莱姆击杀只加 1。该数值不是 `MaidSoulHandler` 刷出来的

## 0.2.6（2026-12-14）

### 修复

- **索敌只认 `Monster`，漏掉史莱姆/岩浆怪/恶魂**：0.2.5 日志里女仆旁边 3~10 格的史莱姆全部是
  `entity.minecraft.slime monster=false can=false`。`Slime` 在 1.20.1 里继承 `Mob`、实现 `Enemy`，
  但不是 `Monster`，所以之前的 `getEntitiesOfClass(Monster.class, ...)` 一个都扫不到。
  现在 `MaidTargetBehavior`、`TaskBladeSpell.isValidTarget`、`BladeAttackBehavior` 兜底统一改成
  `Mob` + `instanceof Enemy`，史莱姆、岩浆怪、恶魂、幻翼等都会被识别为敌人
- 诊断日志字段由 `monster=` 改为 `enemy=`，便于确认过滤条件
- **`setTarget` 不写 brain memory**：`Mob#setTarget` 只改实体字段，不会写 `MemoryModuleType.ATTACK_TARGET`，
  而 `BladeAttackBehavior` 的启动前置条件是 `ATTACK_TARGET` memory 存在。现在索敌时同时
  `maid.setTarget` + `maid.getBrain().setMemory(ATTACK_TARGET, ...)`，否则即使找到目标行为也不会启动

## 0.2.5（2026-12-14）

### 修复

- **女仆不索敌的真正原因**：0.2.4 日志显示 `work=true`、`visibleMem=true`、`blade=true`，但 `target=none`、`memTarget=none`。
  说明 TLM 的 `StartAttacking` 在真实存档里没有把目标写进 memory。新增 `MaidTargetBehavior`（优先级 4，不依赖任何 memory），
  每 20 tick 直接扫描 24 格内 `Monster` 并 `maid.setTarget`，再交给 `BladeAttackBehavior` 攻击
- 回到 0.2.1 的 `BladeAttackBehavior` 攻击节奏，不再依赖 `MaidMeleeAttack` 的 `NEAREST_VISIBLE` 前置条件
- 诊断日志增加 `near=[...]`，会打印女仆 24 格内前 6 个活体、距离、是否 Monster、`canAttack` 结果

## 0.2.4（2026-12-14）

### 修复

- 回退 0.2.2/0.2.3 的自写索敌，改用 TLM 原生 `StartAttacking` + `MaidMeleeAttack`；
  由 `MaidAttackInterceptor` 把原生 `doHurtTarget` 转给 `BladeDriver`
- 增加 `MaidDebugHandler`，每 100 tick 打印 `work/target/memTarget/visibleMem/blade`

## 0.2.2（2026-12-14）

### 修复

- **capability 与 item tag 分叉**：实测存档里 `ForgeCaps.Parent` 是 `proudSoul=13/killCount=278/Damage=34/combo_c`，
  而 `tag.bladeState` 还是 `11/196/0/combo_a1`。说明战斗状态已经写进 capability，但没回写物品 NBT，
  tooltip/耐久条一直读旧快照。现在每次改魂/耐久/连段后都执行 `tag.put("bladeState", state.serializeNBT())` 再同步装备包
- **耐久只“还原到攻击前”不够**：如果刀已经被旧版本打掉一截，还原只会把伤害保留在那一截。
  现在 `maidBladeDurability=false` 时攻击前先把 `Damage` 压到 0，并给刀打上临时 `Unbreakable` 标记；
  攻击后再清一次，从 `hurtAndBreak` 源头阻止任何原生/其它模组路径继续扣耐久
- **女仆可能根本没有索敌**：TLM 的 `StartAttacking` 依赖攻击名单，名单为空时女仆会一直站着。
  现在 `TaskBladeSpell` 自己扫描 24 格内敌对生物（家模式 10 格），绕过空名单；`BladeAttackBehavior` 也保留兜底索敌
- **调试日志被配置重置**：`debug` 默认值改为 true，并删除旧 config 让它重新生成；启动后应能看到 `[剑咒] performAttack 进入`、`[剑咒] 拦截原生近战`、`[剑咒] 补魂` 逐条输出

## 0.2.1（2026-12-14）

### 修复

- **耐久写错位置**：SlashBlade 的真实耐久在 `bladeState.Damage`，不是 `ItemStack` 的 damage 字段。
  现在攻击前记录 `Damage/isBroken`，攻击后写回 capability，并广播 `ClientboundSetEquipmentPacket`，
  同时解决客户端耐久条不同步的问题
- **补魂事件没挂上**：`MaidSoulHandler` 改为在 `BladeSpellMod` 构造里手动注册；
  击杀者解析扩展到 `getDirectEntity()`、`Projectile#getOwner()`、`IShootable#getShooter()`，
  覆盖连段刀光/SA 的 `EntitySlashEffect` 击杀
- **连段不推进**：`progressCombo` 读取返回值，返回 `none` 时兜底强制 `combo_a1` 并触发 `clickAction`
- **SA 不放**：女仆没有玩家蓄力过程，改为直接 `SlashArts#doArts(Jackpot/Success)` +
  `updateComboSeq`，由 `JUDGEMENT_CUT_SLASH_JUST` 的 tickAction 执行
- **原生近战兜底**：新增 `MaidAttackInterceptor`，在 `MaidHurtTarget.Pre` 取消原生伤害，
  转交 `BladeDriver`，避免出现平砍、掉耐久、无连段、无 SA

## 0.2.0（未发布）

### 变更

- 许可证改为 **GPL-3.0-or-later**，补充 `LICENSE` 全文与 `mods.toml` 声明

### 修复

- **女仆击杀不涨 ProudSoul**：新增 `MaidSoulHandler`，监听 `LivingDeathEvent`，
  击杀者为剑咒女仆时按目标最大生命 /20 加魂，单次上限可配
- **刀在女仆手里掉耐久**：新增 `maidBladeDurability`（默认 false），
  攻击后还原这一刀消耗的耐久；刀被打碎时按攻击前 NBT 重新装回
- **旁观看不到挥刀**：新增 `SwingPacket` 网络包与 `ClientSwing` 客户端处理，
  重置 `swinging / swingTime / swingingArm`，触发 TLM 的 `swing_hand` 动画

### 配置新增

- `maidSoulGain`（默认 true）
- `maxSoulPerKill`（默认 10）
- `maidBladeDurability`（默认 false）
- `syncSwing`（默认 true）

### 已知问题

- 上述三条逻辑只做了编译与服务端加载验证，尚未进客户端实战
- 与拔刀之招 / True POWER 功能重叠，暂无冲突提示
- 双持（M3）与法术插槽（M2）未实现

## 0.1.0（骨架版）

### 新增

- 女仆任务「剑咒战斗」（`tlm_bladespell:blade_spell`）
- 主手拔刀剑判定：没有刀不会接敌
- 4 tick 节奏的贴脸平 A，走 `AttackManager.doMeleeAttack(..., true, true)`
- 连招推进 `progressCombo`，刀光由 ComboState 自动生成
- 剑技释放：`doChargeAction` 打 Jackpot/Success 区间，按 `ProudSoul` 扣费
- TLM 事件桥：`MaidHurtTarget.Pre/Post` + 饰品 `onMeleeAttack`
- 配置：`attackInterval`、`enableSlashArts`、`artsEvery`、`artsCooldown`、`debug`

### 已知问题

- 未做客户端挥刀动画同步，旁观可能看不到手臂动作
- 女仆击杀不涨 ProudSoul，SA 存魂耗尽后无法继续释放
- 刀在女仆手里会掉耐久，可能爆刀
- 与拔刀之招 / True POWER 功能重叠，暂无冲突提示
- 仅验证编译与服务端加载，未做客户端实战测试
- 双持（M3）与法术插槽（M2）未实现

