# 女仆：剑咒 / Maid: Blade & Spell

[![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62b47a)](https://www.minecraft.net/)
[![Forge](https://img.shields.io/badge/Forge-47.4.16%2B-f16436)](https://files.minecraftforge.net/)
[![License](https://img.shields.io/badge/License-GPL--3.0--or--later-blue)](LICENSE)
[![Modrinth](https://img.shields.io/badge/Modrinth-maid--blade--spell-00af5c)](https://modrinth.com/mod/maid-blade-spell)

**以刀为主，法术为辅 / Blades first, magic second.**

女仆：剑咒是《车万女仆（Touhou Little Maid）》的 Forge 1.20.1 扩展模组：让女仆使用拔刀剑进行追击、连段与剑技（SA）战斗，并配套一个独立悬浮施法的法杖 Pod。模组不会把女仆变成站桩法师——近战始终是核心循环，法术只作为战术辅助。

Maid: Blade & Spell is a Forge 1.20.1 addon for Touhou Little Maid that turns maids into agile SlashBlade fighters, supported by an independent floating Staff Pod. Instead of making maids stationary casters, melee combat remains the core loop and magic is used as tactical support.

- Modrinth：<https://modrinth.com/mod/maid-blade-spell>
- 问题反馈 / Issues：<https://github.com/wjia-cwd/tlm-bladespell/issues>
- 更新日志 / Changelog：[CHANGELOG.md](CHANGELOG.md)

---

## 中文说明

### 拔刀剑战斗
给女仆一把拔刀剑并切换为 **剑咒** 任务，女仆会追击目标、进行连段攻击、释放剑技（SA），并在击杀时补充耀魂与杀敌数。默认启用刀耐久保护，避免女仆把刀用坏。

提供五种连招预设：`native`、`basic`、`arts`、`phantom`、`dash`，分别覆盖原生连段、基础连段、剑技、幻影剑与突进连段。可用 `/tlm_bladespell combo set <预设>` 为单只女仆切换预设。

### 双持与刀身动画
安装 **双刃重铸** 且女仆主副手都持有拔刀剑时，会自动切换为双持：双刀分别记录自己的连段状态、耀魂、耐久与 SA 轮转。模组使用 VMD 采样驱动主手与副手刀的攻击动画，包含双刀连段、单持动作与 SA/次元斩等状态。

### 法杖 Pod
安装 **铁魔法（Iron's Spells 'n Spellbooks）** 后，把法杖放入女仆专属 Curios 法杖槽（`bladespell_staff`）。法杖会悬浮在女仆肩后，通过独立于近战的施法进程自动施法，女仆可以一边挥刀一边让法杖施法。法杖属性会同步给女仆，投射物起点绑定到法杖尖端。

未安装铁魔法时，Pod 会自动使用其他类型的武器：安装了 **TaCZ（永恒枪械工坊）** 时使用专属槽中的枪械；两者都未安装时使用专属槽中的弓或弩，并识别力量、冲击、火矢、无限、多重射击、穿透、快速装填等原版附魔。

### 六件饰品
四件女仆专属饰品可放入车万女仆原生饰品栏：免死护符、常驻减伤与自愈御守、四刀追加刀光并增加魂获取的勾玉，以及提供法术强度、冷却缩减和法杖 Pod 提速的勾玉。

另有两件玩家与女仆通用的勾玉，玩家通过 Curios 的「剑咒饰品」槽位佩戴，女仆放入原生饰品栏：
- **刃咏勾玉**：根据拔刀剑攻击力、精炼、杀敌数与耀魂，提升法术强度、吟唱速度与冷却缩减。
- **咒刃勾玉**：根据额外法术强度、吟唱速度与冷却缩减的合计，提升拔刀剑伤害倍率，上限 +60%。

六件饰品均包含独立贴图、物品模型与工作台配方。

### 为什么选择这个模组？
原版《车万女仆》已经可以带着女仆战斗，但拔刀剑的连段、SA、渲染与武器成长体系都是围绕玩家设计的。本模组让女仆拥有真正可用的拔刀剑战斗循环、可读的攻击动画与武器耐久保护，并加入一个视觉上独立、不打断近战的悬浮法杖施法者。它定位明确，适合作为整合包中的战斗扩展，而不是大改游戏系统。

### 前置需求
- Minecraft **1.20.1**
- **Forge 47.4.16+**
- 必装：**车万女仆（Touhou Little Maid）1.5.3–1.5.x**
- 必装：**拔刀剑：重锋（SlashBlade: Resharped）1.9.65–1.9.x**
- 可选：**Curios 5.14.1+**（法杖槽与玩家勾玉需要）
- 可选：**铁魔法（Iron's Spells 'n Spellbooks）3.15.0+**（3.16.x 还需 Iron's Lib 2.4.0+）
- 可选：**双刃重铸（Double-Edged Reforged）2.3.1+**（双持）
- 可选：**TaCZ 1.1.8-hotfix+**（枪械 Pod 分支）
- 上述模组自身需要的其他前置请一并安装。

### 安装方法
1. 安装 Minecraft 1.20.1 与 Forge 47.4.16 或更高版本。
2. 安装车万女仆、拔刀剑：重锋，以及你需要的可选模组。
3. 将 `tlm_bladespell-1.20.1-2.6.1.jar` 放入 `mods` 文件夹。
4. 启动游戏，把女仆的任务切换为 **剑咒**。
5. 使用法杖 Pod 时，将铁魔法法杖放入女仆的 Curios「法杖」专属槽。

### 配置与命令
模组会生成 `config/tlm_bladespell-common.toml`，包含战斗、索敌、法术、Pod、渲染与调试日志配置。可在游戏内使用 `/tlm_bladespell combo list` 查看连招预设，或用 `/tlm_bladespell combo set <预设>` 切换。

---

## English

### SlashBlade combat for maids
Give a maid a SlashBlade and assign the **Blade & Spell** task. She will chase targets, perform combo attacks, use special arts (SA), and gain Proud Soul and kill counts on kills. Blade durability is protected by default so maids do not break their weapons.

Five combo presets are available: `native`, `basic`, `arts`, `phantom`, and `dash`, covering native combos, basic combos, SA-focused combat, phantom sword projectiles, and dash combos. Switch presets per maid with `/tlm_bladespell combo set <preset>`.

### Dual-wielding and blade animation
When **Double-Edged Reforged** is installed and a maid holds SlashBlades in both hands, she automatically switches to dual-wielding. Both blades have independent combo states, Proud Soul, durability handling, and SA rotation. A custom VMD-based rendering layer drives attack animations for both the main-hand and off-hand blades, including dual combos, single-hand motions, and SA-related states.

### Floating Staff Pod
When **Iron's Spells 'n Spellbooks** is installed, place a staff in the maid's dedicated Curios Staff slot (`bladespell_staff`). The staff hovers behind the maid's shoulder and casts spells through an independent casting process, so the maid can keep attacking with her blade while the staff casts. Staff attributes are copied to the maid, and projectiles originate from the staff tip.

When Iron's Spellbooks is not installed, the Pod automatically uses another available weapon type: **TaCZ** firearms from the dedicated slot if TaCZ is installed, otherwise bows or crossbows from the dedicated slot, including support for vanilla enchantments such as Power, Punch, Flame, Infinity, Multishot, Piercing, and Quick Charge.

### Six baubles
Four maid-exclusive baubles can be placed in Touhou Little Maid's native bauble slots: a death-prevention charm, a permanent damage-reduction and regeneration amulet, a magatama that adds sword waves and extra Proud Soul gain, and a magatama that improves spell power, cooldown reduction, and Staff Pod speed.

Two additional magatama can be worn by both players and maids. Players equip them through the Curios **Blade & Spell Bauble** slot, while maids use their native bauble slots:
- **Bladechant Magatama** — converts SlashBlade attack power, refinement, kill count, and Proud Soul into spell power, cast speed, and cooldown reduction.
- **Spellblade Magatama** — converts bonus spell power, cast speed, and cooldown reduction into a SlashBlade damage multiplier, up to +60%.

All six baubles include custom textures, item models, and crafting recipes.

### Why play with it?
Touhou Little Maid already lets you bring helpers into combat, but SlashBlade's combo system, SA, rendering, and weapon progression were designed around players. This mod gives maids a blade-first combat loop with readable animations, protects their weapons, and adds a visually distinct floating caster that supports them without interrupting melee. It is designed to fit into modpacks as a focused combat extension rather than an overhaul.

### Requirements
- Minecraft **1.20.1**
- **Forge 47.4.16+**
- Required: **Touhou Little Maid 1.5.3–1.5.x**
- Required: **SlashBlade: Resharped 1.9.65–1.9.x**
- Optional: **Curios 5.14.1+** (needed for the staff slot and player baubles)
- Optional: **Iron's Spells 'n Spellbooks 3.15.0+** (for 3.16.x also install Iron's Lib 2.4.0+)
- Optional: **Double-Edged Reforged 2.3.1+** (dual-wielding)
- Optional: **TaCZ 1.1.8-hotfix+** (firearm Pod fallback)
- Install any additional dependencies required by the mods above.

### Installation
1. Install Minecraft 1.20.1 with Forge 47.4.16 or newer.
2. Install Touhou Little Maid and SlashBlade: Resharped, plus any optional mods you want to use.
3. Place `tlm_bladespell-1.20.1-2.6.1.jar` into the `mods` folder.
4. Launch the game and assign the **Blade & Spell** task to a maid.
5. For the Staff Pod, place a staff in the maid's Curios Staff slot.

### Configuration and commands
The mod generates `config/tlm_bladespell-common.toml`, with settings for combat, targeting, spells, Pod behavior, rendering, and debug logging. Use `/tlm_bladespell combo list` to view combo presets and `/tlm_bladespell combo set <preset>` to switch them in-game.

---

## 从源码构建 / Building from source

- 需要 **JDK 17**；仓库自带 Gradle Wrapper，可运行 `./gradlew build`（Windows：`gradlew.bat build`）。
- 依赖 jar 不随仓库分发：请把 [DEPENDENCIES.md](DEPENDENCIES.md) 列出的 jar 放入工程根目录的 `libs/`（`build.gradle` 通过 `flatDir` 引用，`libs/` 已被 `.gitignore` 忽略）。
- 构建产物：`build/libs/tlm_bladespell-1.20.1-<version>.jar`。

## 许可证 / License

本项目以 **GPL-3.0-or-later** 发布，完整文本见 [LICENSE](LICENSE)。Copyright (C) 2026 Ripple。

Licensed under **GPL-3.0-or-later**. See [LICENSE](LICENSE) for the full text.