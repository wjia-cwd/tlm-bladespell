/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {

    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.IntValue ATTACK_INTERVAL;
    public static final ForgeConfigSpec.BooleanValue ENABLE_ARTS;
    public static final ForgeConfigSpec.IntValue ARTS_EVERY;
    public static final ForgeConfigSpec.IntValue ARTS_COOLDOWN;
    public static final ForgeConfigSpec.BooleanValue MAID_SOUL_GAIN;
    public static final ForgeConfigSpec.IntValue SOUL_PER_KILL;
    public static final ForgeConfigSpec.BooleanValue SOUL_HEALTH_BONUS;
    public static final ForgeConfigSpec.IntValue MAX_SOUL_PER_KILL;
    public static final ForgeConfigSpec.BooleanValue MAID_KILL_COUNT;
    public static final ForgeConfigSpec.BooleanValue MAID_BLADE_DURABILITY;
    public static final ForgeConfigSpec.BooleanValue SYNC_SWING;
    public static final ForgeConfigSpec.BooleanValue DUAL_WIELD;
    public static final ForgeConfigSpec.ConfigValue<String> COMBO_PRESET;
    public static final ForgeConfigSpec.BooleanValue NATIVE_AIR_COMBO;
    public static final ForgeConfigSpec.BooleanValue NATIVE_RAPID_SLASH;
    public static final ForgeConfigSpec.BooleanValue NATIVE_VOID_SLASH;
    public static final ForgeConfigSpec.IntValue NATIVE_VOID_SLASH_COOLDOWN;
    public static final ForgeConfigSpec.BooleanValue NATIVE_JUDGEMENT_CUT;

    public static final ForgeConfigSpec.IntValue SEARCH_RANGE;
    public static final ForgeConfigSpec.IntValue HOME_SEARCH_RANGE;
    public static final ForgeConfigSpec.DoubleValue CHASE_SPEED;

    public static final ForgeConfigSpec.BooleanValue ENABLE_SPELLS;
    public static final ForgeConfigSpec.BooleanValue NOTIFY_OWNER;
    public static final ForgeConfigSpec.BooleanValue USE_IRONS;
    public static final ForgeConfigSpec.DoubleValue IRONS_CHARGE_SCALE;
    public static final ForgeConfigSpec.DoubleValue IRONS_COOLDOWN_SCALE;
    public static final ForgeConfigSpec.IntValue SPELL_CHARGE_MAX;
    public static final ForgeConfigSpec.IntValue SPELL_CHARGE_START;
    public static final ForgeConfigSpec.IntValue CHARGE_ON_HIT;
    public static final ForgeConfigSpec.IntValue CHARGE_ON_KILL;
    public static final ForgeConfigSpec.IntValue CHARGE_REGEN_TICKS;

    public static final ForgeConfigSpec.BooleanValue POD_ENABLE;
    public static final ForgeConfigSpec.BooleanValue POD_REQUIRE_STAFF;
    public static final ForgeConfigSpec.IntValue POD_CAST_INTERVAL;
    public static final ForgeConfigSpec.DoubleValue POD_RANGE;
    public static final ForgeConfigSpec.BooleanValue POD_USE_IMBUED_SPELL;
    public static final ForgeConfigSpec.BooleanValue POD_BIND_PROJECTILE_ORIGIN;
    public static final ForgeConfigSpec.DoubleValue POD_SCALE;
    public static final ForgeConfigSpec.BooleanValue POD_RANGED_DURABILITY;

    public static final ForgeConfigSpec.BooleanValue FIRST_AID_ENABLE;
    public static final ForgeConfigSpec.IntValue FIRST_AID_COST;
    public static final ForgeConfigSpec.IntValue FIRST_AID_COOLDOWN;

    public static final ForgeConfigSpec.BooleanValue WAR_CRY_ENABLE;
    public static final ForgeConfigSpec.IntValue WAR_CRY_COST;
    public static final ForgeConfigSpec.IntValue WAR_CRY_COOLDOWN;

    public static final ForgeConfigSpec.BooleanValue BIND_ENABLE;
    public static final ForgeConfigSpec.IntValue BIND_COST;
    public static final ForgeConfigSpec.IntValue BIND_COOLDOWN;

    public static final ForgeConfigSpec.BooleanValue SOUL_EDGE_ENABLE;
    public static final ForgeConfigSpec.IntValue SOUL_EDGE_COST;
    public static final ForgeConfigSpec.IntValue SOUL_EDGE_COOLDOWN;
    public static final ForgeConfigSpec.DoubleValue SOUL_EDGE_DAMAGE;

    public static final ForgeConfigSpec.BooleanValue DEBUG;
    public static final ForgeConfigSpec.BooleanValue BLADE_ANIMATION;
    public static final ForgeConfigSpec.BooleanValue WRIST_MOTION;
    public static final ForgeConfigSpec.DoubleValue WRIST_SCALE;
    public static final ForgeConfigSpec.BooleanValue STABILIZE_ARM;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.push("combat");
        ATTACK_INTERVAL = builder
                .comment("两次挥刀之间的最小间隔（tick）。默认 4，和拔刀之招手感一致")
                .defineInRange("attackInterval", 4, 1, 20);
        ENABLE_ARTS = builder
                .comment("是否释放刀上配置的剑技（SA）")
                .define("enableSlashArts", true);
        ARTS_EVERY = builder
                .comment("每 N 次挥刀尝试一次剑技")
                .defineInRange("artsEvery", 4, 1, 10);
        ARTS_COOLDOWN = builder
                .comment("两次剑技之间的冷却（tick）")
                .defineInRange("artsCooldown", 40, 0, 400);
        MAID_SOUL_GAIN = builder
                .comment("女仆击杀时给刀加耀魂。关掉后 SA 只能用刀上原有的魂")
                .define("maidSoulGain", true);
        SOUL_PER_KILL = builder
                .comment("每次击杀固定给多少耀魂。这是 SA 能不能常放的关键：",
                        "SA 一次要 20 魂，而拔刀剑原生只按目标最大生命 /20 给魂，",
                        "僵尸、史莱姆这类 20 血以下的怪一律只给 1 魂，等于 20 杀才够一发。",
                        "双持时两把刀各记各的账，每把只吃自己那只手的击杀，攒得更慢。")
                .defineInRange("soulPerKill", 10, 0, 100);
        SOUL_HEALTH_BONUS = builder
                .comment("是否按目标最大生命额外加魂（每 20 点最大生命 +1）。血厚的怪更值钱")
                .define("soulHealthBonus", true);
        MAX_SOUL_PER_KILL = builder
                .comment("单次击杀的加魂上限（基础值 + 生命加成之后封顶）")
                .defineInRange("maxSoulPerKill", 40, 1, 200);
        MAID_KILL_COUNT = builder
                .comment("女仆击杀是否累加刀上的杀敌数。重锋原版只统计玩家击杀，这里补齐")
                .define("maidKillCount", true);
        MAID_BLADE_DURABILITY = builder
                .comment("女仆用刀是否消耗耐久。默认 false：攻击后把耐久还原，避免女仆不会修刀导致爆刀")
                .define("maidBladeDurability", false);
        SYNC_SWING = builder
                .comment("把女仆挥刀动作同步给周围玩家。关掉后只有服务端结算，旁观看不到动作")
                .define("syncSwing", true);
        DUAL_WIELD = builder
                .comment("装了「双刃重铸」且女仆主副手都是拔刀剑时，是否启用双持（各算各的魂/耐久/连段）。",
                        "native 连招由主手统一驱动 dual_* 双刀状态，dash 等交替步骤才左右手分拍出刀")
                .define("dualWield", true);
        COMBO_PRESET = builder
                .comment("女仆默认连招预设：auto（自动，等同 native）/ native（拔刀剑原生 ComboState 状态树，",
                        "特殊分支由下面 native* 开关控制）/ basic（原生树但只走地面基础分支）/",
                        "arts（原生树 + 每刀尝试 SA）/ phantom（原生树 + A3 收尾齐射幻影剑）/",
                        "dash（突进三连 a1→a2→piercing_just）。",
                        "可用命令 /tlm_bladespell combo list 查看，/tlm_bladespell combo set <预设> 为最近的女仆单独覆盖。",
                        "旧名字 dual / breaker 兼容映射到 native；写未知值等同于 auto。")
                .define("maidComboPreset", "auto");
        NATIVE_AIR_COMBO = builder
                .comment("原生连招：空中分支。开启后空中起手 aerial_rave、高处下劈 aerial_cleave、",
                        "对高于自己的目标用 upperslash 上挑；关闭后空中只走下劈 aerial_cleave。")
                .define("nativeAirCombo", true);
        NATIVE_RAPID_SLASH = builder
                .comment("原生连招：快速斩分支。地面起手时目标距离超过 2.5 格（仍在攻击距离内）先用 rapid_slash 切入。")
                .define("nativeRapidSlash", true);
        NATIVE_VOID_SLASH = builder
                .comment("原生连招：虚空斩分支。地面起手且冷却结束时优先进入 void_slash。")
                .define("nativeVoidSlash", true);
        NATIVE_VOID_SLASH_COOLDOWN = builder
                .comment("虚空斩分支的冷却（tick）。默认 1000（约 50 秒）")
                .defineInRange("nativeVoidSlashCooldown", 1000, 20, 12000);
        NATIVE_JUDGEMENT_CUT = builder
                .comment("是否允许 SA 触发次元斩系状态（judgement_cut 家族）。",
                        "SA 的释放时机仍按 artsEvery / artsCooldown 判断，不照搬真正的力量的 CHARGE 表。")
                .define("nativeJudgementCut", true);
        builder.pop();

        builder.push("targeting");
        SEARCH_RANGE = builder
                .comment("跟随模式下的索敌半径（格）。越大越容易主动出击，也越吃性能")
                .defineInRange("searchRange", 32, 4, 64);
        HOME_SEARCH_RANGE = builder
                .comment("家园（工作范围）模式下的索敌半径（格）")
                .defineInRange("homeSearchRange", 10, 4, 64);
        CHASE_SPEED = builder
                .comment("追击移动速度倍率。和车万女仆跟随主人的速度保持同一量级")
                .defineInRange("chaseSpeed", 0.65D, 0.1D, 2.0D);
        builder.pop();

        builder.push("spell");
        ENABLE_SPELLS = builder
                .comment("法术辅助总开关。关掉后女仆只挥刀，不施法")
                .define("enableSpells", true);
        NOTIFY_OWNER = builder
                .comment("施法时给主人一条动作栏提示。多女仆同场会比较多，可关")
                .define("notifyOwner", true);
        USE_IRONS = builder
                .comment("装了铁魔法（Iron's Spells 'n Spellsbooks）时是否启用铁魔法施法层（法杖 Pod）")
                .define("useIronsSpellbooks", true);
        IRONS_CHARGE_SCALE = builder
                .comment("铁魔法法术的咒力消耗系数：按法术自身法力消耗 × 该系数折算")
                .defineInRange("ironsChargeScale", 0.5D, 0.1D, 3.0D);
        IRONS_COOLDOWN_SCALE = builder
                .comment("铁魔法法术的冷却系数：按法术自身冷却 × 该系数折算")
                .defineInRange("ironsCooldownScale", 1.0D, 0.2D, 5.0D);
        SPELL_CHARGE_MAX = builder
                .comment("咒力上限。法术的唯一资源，只能靠挥刀命中与击杀积累")
                .defineInRange("spellChargeMax", 100, 20, 400);
        SPELL_CHARGE_START = builder
                .comment("女仆第一次被征召时的初始咒力（之后按存档里的值续）")
                .defineInRange("spellChargeStart", 40, 0, 400);
        CHARGE_ON_HIT = builder
                .comment("平A命中回多少咒力")
                .defineInRange("chargeOnHit", 4, 0, 50);
        CHARGE_ON_KILL = builder
                .comment("击杀回多少咒力")
                .defineInRange("chargeOnKill", 18, 0, 100);
        CHARGE_REGEN_TICKS = builder
                .comment("每多少 tick 自然回 1 点咒力（只在未满时生效）")
                .defineInRange("chargeRegenTicks", 40, 1, 1200);

        FIRST_AID_ENABLE = builder
                .comment("止血：自己或主人血量低于 40% 时抬血、解火")
                .define("firstAid", true);
        FIRST_AID_COST = builder
                .comment("止血的咒力消耗")
                .defineInRange("firstAidCost", 35, 0, 400);
        FIRST_AID_COOLDOWN = builder
                .comment("止血冷却（tick）")
                .defineInRange("firstAidCooldown", 300, 0, 6000);

        WAR_CRY_ENABLE = builder
                .comment("战意：进战后给自己（和附近主人）挂力量与速度")
                .define("warCry", true);
        WAR_CRY_COST = builder
                .comment("战意的咒力消耗")
                .defineInRange("warCryCost", 30, 0, 400);
        WAR_CRY_COOLDOWN = builder
                .comment("战意冷却（tick）")
                .defineInRange("warCryCooldown", 600, 0, 6000);

        BIND_ENABLE = builder
                .comment("缚锁：被围或目标拉远时，减速周围敌人")
                .define("bind", true);
        BIND_COST = builder
                .comment("缚锁的咒力消耗")
                .defineInRange("bindCost", 40, 0, 400);
        BIND_COOLDOWN = builder
                .comment("缚锁冷却（tick）")
                .defineInRange("bindCooldown", 240, 0, 6000);

        SOUL_EDGE_ENABLE = builder
                .comment("剑气：目标残血且在刀范围外时补一刀远程伤害")
                .define("soulEdge", true);
        SOUL_EDGE_COST = builder
                .comment("剑气的咒力消耗")
                .defineInRange("soulEdgeCost", 45, 0, 400);
        SOUL_EDGE_COOLDOWN = builder
                .comment("剑气冷却（tick）")
                .defineInRange("soulEdgeCooldown", 200, 0, 6000);
        SOUL_EDGE_DAMAGE = builder
                .comment("剑气伤害（魔法伤害，无视护甲）")
                .defineInRange("soulEdgeDamage", 8.0D, 1.0D, 40.0D);
        builder.pop();

        builder.push("pod");
        POD_ENABLE = builder
                .comment("是否启用「Pod」无人机进程（独立于挥刀的攻击/施法层）：",
                        "装铁魔法且 useIronsSpellbooks=true 时是法杖 Pod；",
                        "没装铁魔法、装了永恒枪械工坊（TaCZ）时是枪械 Pod；",
                        "两者都没装时是弓/弩 Pod。关闭后无铁魔法环境退回内置四法术")
                .define("enableStaffPod", true);
        POD_REQUIRE_STAFF = builder
                .comment("是否要求女仆专属 Curios 槽（bladespell_staff）里放着对应的 Pod 武器才攻击/施法。",
                        "true：没放武器时 Pod 不工作（专属槽为默认玩法）；",
                        "false：兼容旧玩法，没武器时回退主手对应武器；铁魔法环境下没法杖仍扫描法术书/卷轴，且法杖属性不生效")
                .define("podRequireStaffSlot", true);
        POD_CAST_INTERVAL = builder
                .comment("Pod 两次攻击/施法尝试之间的最小间隔（tick）。独立于近战攻击间隔；",
                        "弓弩 Pod 也按这个间隔作为两箭之间的最短周期")
                .defineInRange("podCastInterval", 24, 4, 200);
        POD_RANGE = builder
                .comment("Pod 独立索敌/攻击距离（格）。超出此距离的目标会被忽略")
                .defineInRange("podRange", 16.0D, 4.0D, 48.0D);
        POD_USE_IMBUED_SPELL = builder
                .comment("是否优先使用法杖 ISpellContainer 里灌注的法术；冷却或不可用时再退回法术书/卷轴")
                .define("podUseImbuedStaffSpell", true);
        POD_BIND_PROJECTILE_ORIGIN = builder
                .comment("是否把铁魔法新生成的投射物起点改到法杖尖端并朝目标重新定向")
                .define("podBindProjectileOrigin", true);
        POD_SCALE = builder
                .comment("Pod 悬停武器的渲染缩放（同时等比影响投射物起点离悬浮中心的距离）")
                .defineInRange("podScale", 0.6D, 0.2D, 1.5D);
        POD_RANGED_DURABILITY = builder
                .comment("弓/弩 Pod 每次射击是否消耗弓弩耐久（默认 false：避免女仆无法修弓导致武器爆掉；",
                        "开启后按原版耐久与耐久附魔（Unbreaking）结算）")
                .define("podRangedDurability", false);
        builder.pop();

        builder.push("render");
        BLADE_ANIMATION = builder
                .comment("是否由本模组接管剑咒女仆的刀身渲染：单持按拔刀剑 motionLoc VMD、",
                        "双持按双刃重铸 dual_* VMD 走挥砍轨迹，并在腰间与手中之间平滑出鞘/收鞘。",
                        "关掉后退回车万女仆原生渲染（主手只有 5 tick 拔刀一闪，副手永远静态挂腰）")
                .define("bladeAnimation", true);
        WRIST_MOTION = builder
                .comment("是否把 VMD 采样出的手臂增量叠加到刀身上。关掉后刀只跟手臂通用挥手，没有挥砍轨迹")
                .define("wristMotion", true);
        WRIST_SCALE = builder
                .comment("手臂增量的幅度系数（0~1）。",
                        "VMD 录的是整条手臂的位移，而女仆手臂只播通用挥手、并不跟着 VMD 走，",
                        "全量增量会让刀飞出手的轨迹、看着像脱手。默认收窄到 0.5，只保留手腕级动作")
                .defineInRange("wristScale", 0.5D, 0.0D, 1.0D);
        STABILIZE_ARM = builder
                .comment("刀身接管期间停用对应手的 TLM 持物姿势控制器、并强制播通用挥手 swing_hand。",
                        "TLM 每帧重播 hold_mainhand 会把手臂钉在抬刀帧来回跳，是待机抽搐的根因；",
                        "单持且副手拿普通物品时副手的 hold_offhand 保留给 TLM 原生持物层。",
                        "关掉后可能出现手臂抖动或刀不跟手")
                .define("stabilizeArmPose", true);
        builder.pop();

        builder.push("debug");
        DEBUG = builder
                .comment("输出逐刀/逐次施法调试日志（多女仆时会刷屏，排查完请关闭）")
                .define("debug", false);
        builder.pop();

        SPEC = builder.build();
    }

    private Config() {
    }
}