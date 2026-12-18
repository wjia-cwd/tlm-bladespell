/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.combat;

import com.github.tartaricacid.touhoulittlemaid.api.event.MaidHurtTarget;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.compat.SiblingMods;
import com.ripple.bladespell.compat.dual.DualWieldCompat;
import com.ripple.bladespell.network.SwingPacket;
import com.ripple.bladespell.spell.SpellSupport;
import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.CapabilitySlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.entity.EntityAbstractSummonedSword;
import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import com.mojang.datafixers.util.Pair;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.SlashArtsRegistry;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.slasharts.JudgementCut;
import mods.flammpfeil.slashblade.slasharts.SlashArts;
import mods.flammpfeil.slashblade.util.AttackManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 女仆拔刀剑战斗内核。
 *
 * 责任边界：
 * 1. 判断主手是不是拔刀剑；
 * 2. 补回 TLM 的近战事件（MaidHurtTarget.Pre/Post、饰品 onMeleeAttack），
 *    因为 AttackManager.doMeleeAttack 走的是 target.hurt，不经过 EntityMaid#doHurtTarget；
 * 3. 调拔刀剑的真伤害与连招推进；
 * 4. 按节奏释放剑技（SA）。
 *
 * 计时统一用 {@code maid.tickCount}（实体自身单调递增），不用 level gameTime：
 * 不同维度 gameTime 不同，换世界后旧值会让女仆永远等不到下一刀。
 *
 * 双持（M3）：装了「双刃重铸」且主副手都是拔刀剑时启用。
 * 副手单独出刀（STEPS/DASH）时整段包进 {@code DualWieldContext.withBlade(..., OFFHAND, ...)}；
 * NATIVE 模式下主手统一驱动双刃重铸的 {@code dual_*} 状态，副手的 SA 与 HitEvent(SE)
 * 由本类在每刀结算时显式在副手上下文里补发，避免副手刀变成只渲染不生效的挂件。
 *
 * 重要：作用域内 {@code maid.getMainHandItem()} 会返回副手刀，
 * 所以本类自己的记账一律走 {@link #raw(EntityMaid, EquipmentSlot)}（getItemBySlot，不被重定向）。
 */
public final class BladeDriver {

    /** 每个女仆一份战斗状态，卸载/死亡时由 MaidLifecycleHandler 清掉，避免跨世界残留。 */
    private static final Map<UUID, CombatState> STATES = new ConcurrentHashMap<>();

    /** 普通平A间隔；A3 的第二次刀光在 frame 6，至少给 10 tick 才不会被下一刀打断。 */
    private static final int COMBO_A3_TICKS = 10;
    /** 破势连段（combo_c）收尾动作较长，给 12 tick 让 tickAction 把两段刀光播完。 */
    private static final int COMBO_C_TICKS = 12;
    /** 突进收尾（piercing_just）前 3 tick 自带前冲与范围攻击，同样给足 12 tick。 */
    private static final int DASH_FINISHER_TICKS = 12;
    private static final int ARTS_ANIMATION_TICKS = 15;
    /** 幻影剑连段收尾一次齐射的剑数。 */
    private static final int PHANTOM_SWORD_COUNT = 3;

    /** nextAttackTick 最多领先当前 tickCount 这么多；超过说明是换世界/重载后的脏数据。 */
    private static final int STALE_TICK_WINDOW = 400;

    /** 耐久保护遍历的槽位。静态复用，别每 tick 每只女仆 new 一个数组。 */
    private static final EquipmentSlot[] PROTECTED_DURABILITY_SLOTS = {
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };

    private static final String TAG_UNBREAKABLE = "Unbreakable";
    private static final String TAG_MAID_MARK = "tlm_bladespell:maid_unbreakable";
    /** SA 档位尝试顺序固定，避免每次尝试都分配一个新数组。 */
    private static final SlashArts.ArtsType[] ARTS_TIERS = {
            SlashArts.ArtsType.Jackpot, SlashArts.ArtsType.Success,
            SlashArts.ArtsType.Super, SlashArts.ArtsType.Fail};

    /** 一只手一份连段计划：主副各一套，互不覆盖。 */
    private static final class SwingPlan {
        ResourceLocation combo;
        long startTick;
        boolean firstAction;
        boolean secondAction;

        void reset(ResourceLocation comboId, long tick) {
            this.combo = comboId;
            this.startTick = tick;
            this.firstAction = false;
            this.secondAction = false;
        }
    }

    private static final class CombatState {
        long nextAttackTick;

        /**
         * SA 冷却与出刀计数都必须**按手分开**。
         *
         * 原来是一个全局 attackCount，判 {@code attackCount % artsEvery == 0}。
         * 双持是严格主副交替，artsEvery 默认 4（偶数），于是取模为 0 的那一刀
         * 永远落在同一只手上 —— 实测 7 次 SA 尝试全是副手，主手魂都 89 了一次没放。
         */
        final long[] lastArtsTick = new long[]{Long.MIN_VALUE, Long.MIN_VALUE};
        final int[] attackCount = new int[2];

        /** NATIVE 双持轮转 SA：下一次该哪只手放（0 主手 / 1 副手），成功一次就换边。 */
        int nextArtsHand;
        /** 轮到的手当前连段相位 doArts 返回 none 时，下一刀立即重试，避免卡在 artsEvery 的同一相位。 */
        boolean artsRetryNext;
        /** 连续 doArts none 次数；达到阈值后才允许另一只手救场，避免把轮转变成单边刷 SA。 */
        int artsFailStreak;

        /** 0 = 主手，1 = 副手；各自独立的连段进度 */
        final int[] combos = new int[2];
        final SwingPlan[] plans = new SwingPlan[]{new SwingPlan(), new SwingPlan()};

        /** 当前生效的连招预设 ID；变化时清零两手连段进度 */
        ResourceLocation comboEntryId;

        /** 上一次真正出刀用的是哪只手，击杀结算找不到上下文时用它兜底 */
        int lastSwingHand;

        /** 攻击距离每 tick 只算一次：getAttributeModifiers 每次都会新建 Multimap。 */
        long reachTick = Long.MIN_VALUE;
        double reach;

        /** 原生连招「虚空斩」分支的下次可用 tick（maid.tickCount 计时）。 */
        long nextVoidSlashTick;
    }

    /** 原生状态树推进计划（在伤害结算前预判，结算后落地，避免事件取消时已经出刀）。 */
    private enum NativeAction {
        /** 当前状态在等帧门控 / 自身循环，本轮不出刀，稍后重试。 */
        WAIT,
        /** 当前状态已到尽头或本身就是 none，重新起手一个新连段。 */
        RESTART,
        /** 当前状态可以沿拔刀剑状态图推进到下一状态。 */
        PROGRESS
    }

    private record NativePlan(NativeAction action, ResourceLocation nextState) {
        static NativePlan waitPlan() {
            return new NativePlan(NativeAction.WAIT, null);
        }

        static NativePlan restart(ResourceLocation nextState) {
            return new NativePlan(NativeAction.RESTART, nextState);
        }

        static NativePlan progress() {
            return new NativePlan(NativeAction.PROGRESS, null);
        }
    }

    /** 防止「原生 MaidHurtTarget.Pre -> performAttack -> 再发 Pre」递归 */
    private static final ThreadLocal<Boolean> IN_DRIVER = ThreadLocal.withInitial(() -> false);

    private static ItemStack iconCache;

    /** 副手刀 inventoryTick 异常只记一次，避免每 tick 刷屏。 */
    private static final java.util.concurrent.atomic.AtomicBoolean OFFHAND_TICK_WARNED =
            new java.util.concurrent.atomic.AtomicBoolean();

    private BladeDriver() {
    }

    private static CombatState state(EntityMaid maid) {
        CombatState s = STATES.computeIfAbsent(maid.getUUID(), k -> new CombatState());
        // 实体重载后 tickCount 归零，旧的排程会变成「永远等不到」。
        if (s.nextAttackTick - maid.tickCount > STALE_TICK_WINDOW) {
            s.nextAttackTick = 0L;
            s.lastArtsTick[0] = Long.MIN_VALUE;
            s.lastArtsTick[1] = Long.MIN_VALUE;
            s.plans[0].reset(null, 0L);
            s.plans[1].reset(null, 0L);
            s.combos[0] = 0;
            s.combos[1] = 0;
            s.nextArtsHand = 0;
            s.artsRetryNext = false;
            s.artsFailStreak = 0;
            s.comboEntryId = null;
            s.reachTick = Long.MIN_VALUE;
            s.nextVoidSlashTick = 0L;
        }
        return s;
    }

    // ---------------------------------------------------------------- 手部工具

    /**
     * 原始槽位读取。必须用它代替 {@code maid.getMainHandItem()}：
     * 后者在双持上下文里会被「双刃重铸」重定向成副手刀。
     */
    private static ItemStack raw(EntityMaid maid, EquipmentSlot slot) {
        return maid.getItemBySlot(slot);
    }

    private static int handIndex(EquipmentSlot slot) {
        return slot == EquipmentSlot.OFFHAND ? 1 : 0;
    }

    private static EquipmentSlot slotOf(int hand) {
        return hand == 1 ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
    }

    private static InteractionHand interactionOf(EquipmentSlot slot) {
        return slot == EquipmentSlot.OFFHAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    // ---------------------------------------------------------------- 查询

    public static boolean isBlade(ItemStack stack) {
        return stack != null
                && !stack.isEmpty()
                && stack.getItem() instanceof ItemSlashBlade
                && stack.getCapability(CapabilitySlashBlade.BLADESTATE).isPresent();
    }

    public static ItemStack icon() {
        if (iconCache == null) {
            try {
                for (Item item : ForgeRegistries.ITEMS.getValues()) {
                    if (item instanceof ItemSlashBlade) {
                        iconCache = new ItemStack(item);
                        break;
                    }
                }
            } catch (Throwable ignored) {
                // 注册表尚未就绪：本次退回普通剑图标，等注册完成后再取真刀
            }
        }
        // 返回副本：调用方（任务图标/渲染）可能改 NBT，不能让它污染缓存
        return iconCache == null ? new ItemStack(Items.IRON_SWORD) : iconCache.copy();
    }

    public static boolean canAttackNow(EntityMaid maid) {
        return maid.tickCount >= state(maid).nextAttackTick;
    }

    /**
     * 占住接下来的挥刀窗口。法术层用它把下一刀往后推，保证「法术永远不比平A密」。
     * 只延长不缩短：已经排更晚的一刀不会被法术提前。
     */
    public static void lockSwing(EntityMaid maid, int ticks) {
        CombatState s = state(maid);
        long until = maid.tickCount + Math.max(1, ticks);
        if (until > s.nextAttackTick) {
            s.nextAttackTick = until;
        }
    }

    public static void forget(EntityMaid maid) {
        STATES.remove(maid.getUUID());
    }

    /** 这一刀该记在谁的账上：优先取当前双持上下文，其次取上一次出刀的手。 */
    public static ItemStack bladeForKill(EntityMaid maid) {
        ItemStack active = DualWieldCompat.activeBlade(maid);
        if (active != null && !active.isEmpty()) {
            return active;
        }
        if (state(maid).lastSwingHand == 1) {
            ItemStack off = raw(maid, EquipmentSlot.OFFHAND);
            if (isBlade(off)) {
                return off;
            }
        }
        return raw(maid, EquipmentSlot.MAINHAND);
    }

    /** 是否处于双持状态（主副手都是拔刀剑，且装了双刃重铸并开启配置）。 */
    public static boolean isDualWielding(EntityMaid maid) {
        return Config.DUAL_WIELD.get() && DualWieldCompat.isDualWielding(maid);
    }

    /**
     * 女仆的刀不能隔空砍。真正命中前必须过这个距离检查；
     * 否则目标在 20 格外也会被 doMeleeAttack 直接扣血。
     */
    public static boolean isInAttackRange(EntityMaid maid, LivingEntity target) {
        if (target == null || !target.isAlive()) {
            return false;
        }
        double reach = attackReach(maid) + target.getBbWidth() * 0.5D;
        return maid.distanceToSqr(target) <= reach * reach;
    }

    /**
     * 女仆的攻击距离：TLM 基座 ENTITY_REACH = 2.0，拔刀剑在主手再加 +2.5（断刀 +1.25）。
     * 同时算「属性当前值」和「2.0 + 刀 modifier」取较大值：
     * 某些情况下女仆的 AttributeMap 只保留 2.0 基座，刀的 modifier 没并进去，
     * 只读属性就会把拔刀剑的额外距离吃掉。
     */
    public static double attackReach(EntityMaid maid) {
        CombatState s = state(maid);
        if (s.reachTick == maid.tickCount) {
            return s.reach;
        }
        AttributeInstance attribute = maid.getAttribute(ForgeMod.ENTITY_REACH.get());
        double attributeReach = attribute == null ? 2.0D : Math.max(2.0D, attribute.getValue());

        double bladeBonus = 0.0D;
        for (var entry : raw(maid, EquipmentSlot.MAINHAND).getAttributeModifiers(EquipmentSlot.MAINHAND).entries()) {
            if (entry.getKey() == ForgeMod.ENTITY_REACH.get()) {
                AttributeModifier modifier = entry.getValue();
                bladeBonus += modifier.getAmount();
            }
        }
        s.reach = Math.max(attributeReach, 2.0D + bladeBonus);
        s.reachTick = maid.tickCount;
        return s.reach;
    }

    private static void deferAttack(EntityMaid maid) {
        state(maid).nextAttackTick = maid.tickCount + Math.max(1, Config.ATTACK_INTERVAL.get());
    }

    // ---------------------------------------------------------------- 主循环

    public static boolean isInsideDriver() {
        return IN_DRIVER.get();
    }

    public static void performAttack(EntityMaid maid) {
        if (IN_DRIVER.get()) {
            return;
        }
        IN_DRIVER.set(true);
        try {
            performAttackInternal(maid);
        } finally {
            IN_DRIVER.set(false);
        }
    }

    private static void performAttackInternal(EntityMaid maid) {
        // 2.3.0 起铁魔法由独立的法杖 Pod 进程施放，不再占用挥刀窗口，近战无需让路。
        LivingEntity target = maid.getTarget();
        boolean dual = isDualWielding(maid);
        CombatState s = state(maid);
        ComboTable.Entry comboEntry = syncComboPreset(maid);
        EquipmentSlot slot = pickSwingSlot(maid, dual, s, comboEntry);
        ItemStack blade = raw(maid, slot);

        if (target == null || !target.isAlive() || !isBlade(blade)) {
            deferAttack(maid);
            return;
        }

        ISlashBladeState state = blade.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().orElse(null);
        if (state == null) {
            deferAttack(maid);
            return;
        }

        if (!isInAttackRange(maid, target)) {
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] 距离过远，等待接近：女仆={} 目标={} 距离={} 判定距离={}",
                        maid.getId(), target.getId(), String.format("%.1f", Math.sqrt(maid.distanceToSqr(target))),
                        String.format("%.2f", attackReach(maid) + target.getBbWidth() * 0.5D));
            }
            deferAttack(maid);
            return;
        }

        maid.getLookControl().setLookAt(target, 30.0F, 30.0F);

        // 原生状态树：先预判能不能推进（帧门控没到就等一会，不空挥也不打伤害），
        // 真正推进放到 swing() 的伤害结算之后落地。
        NativePlan nativePlan = null;
        if (comboEntry.mode() == ComboTable.Mode.NATIVE) {
            final NativePlan[] holder = new NativePlan[1];
            Runnable planTask = () -> holder[0] = planNativeCombo(maid, state, comboEntry, target);
            if (slot == EquipmentSlot.OFFHAND) {
                DualWieldCompat.withOffhand(maid, blade, state, planTask);
            } else {
                planTask.run();
            }
            nativePlan = holder[0];
            if (nativePlan == null || nativePlan.action() == NativeAction.WAIT) {
                // 帧门控没到：安静等 2 tick 再试，不打日志（长状态如 void_slash 会造成刷屏）。
                s.nextAttackTick = maid.tickCount + 2;
                return;
            }
        }

        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] performAttack 进入：女仆={} 目标={} 手={} 刀={} 双持={}",
                    maid.getId(), target.getId(),
                    slot == EquipmentSlot.OFFHAND ? "副手" : "主手", blade.getItem(), dual);
            // 双持判定掉线时，把副手槽当刻的真实状态打出来：
            // 是空了、还是物品不是拔刀剑、还是没有 BLADESTATE，一眼能分清是「被谁摘走了」还是「判定条件不满足」。
            if (!dual) {
                ItemStack off = raw(maid, EquipmentSlot.OFFHAND);
                BladeSpellMod.LOGGER.info("[剑咒] 双持判定=false：副手物品={} 空={} 是拔刀剑={} 有状态={} 开关={} 模组加载={}",
                        off.isEmpty() ? "空" : off.getItem(),
                        off.isEmpty(), isBlade(off),
                        off.getCapability(CapabilitySlashBlade.BLADESTATE).isPresent(),
                        Config.DUAL_WIELD.get(), DualWieldCompat.isLoaded());
            }
        }

        // TLM 近战前置事件：取消则不进入伤害结算
        if (MinecraftForge.EVENT_BUS.post(new MaidHurtTarget.Pre(maid, target))) {
            deferAttack(maid);
            return;
        }

        final NativePlan finalPlan = nativePlan;
        Runnable swing = () -> swing(maid, target, blade, state, slot, comboEntry, finalPlan);
        if (slot == EquipmentSlot.OFFHAND) {
            // 副手刀：整段结算都在「副手刀是主手」的上下文里跑，
            // 拔刀剑内部的 getMainHandItem() 全部命中副手刀。
            DualWieldCompat.withOffhand(maid, blade, state, swing);
        } else {
            swing.run();
        }
    }

    /**
     * 选择这一刀用哪只手出刀。
     *
     * <p>原生模式下双持由主手统一驱动：双刃重铸会把主手的 slashblade 状态重定向到
     * {@code double_edged_reforged:dual_*}（这些状态自己的 tickAction 会带出副手刀光），
     * 主手每 4 tick 左右推进一次，才能落在拔刀剑原生 {@code TimeoutNext} 的帧门控与状态超时窗口内；
     * 若仍按主副严格交替，每只手要 8 tick 才轮到一次，短状态（aerial_rave_a1、dual_combo_sky_1 等）
     * 早就超时回 end/none，连段就会不断重新起手。
     *
     * <p>固定步骤模式（dash）保持原有主副交替。
     */
    private static EquipmentSlot pickSwingSlot(EntityMaid maid, boolean dual, CombatState s,
                                               ComboTable.Entry comboEntry) {
        if (!dual) {
            return EquipmentSlot.MAINHAND;
        }
        if (comboEntry.mode() == ComboTable.Mode.NATIVE) {
            if (isBlade(raw(maid, EquipmentSlot.MAINHAND))) {
                return EquipmentSlot.MAINHAND;
            }
            return EquipmentSlot.OFFHAND;
        }
        boolean offhandTurn = ((s.combos[0] + s.combos[1]) & 1) == 1;
        if (offhandTurn && isBlade(raw(maid, EquipmentSlot.OFFHAND))) {
            return EquipmentSlot.OFFHAND;
        }
        return EquipmentSlot.MAINHAND;
    }

    /**
     * 一次完整挥刀。必须在调用方已经决定好手、必要时已经进入双持上下文之后调用。
     * 内部一律用显式传入的 blade/state，不读 {@code maid.getMainHandItem()}。
     */
    private static void swing(EntityMaid maid, LivingEntity target, ItemStack blade,
                              ISlashBladeState state, EquipmentSlot slot,
                              ComboTable.Entry comboEntry, NativePlan nativePlan) {
        int hand = handIndex(slot);
        InteractionHand interaction = interactionOf(slot);
        CombatState s = state(maid);
        s.lastSwingHand = hand;
        // NATIVE 双持时主手统一驱动 dual_* 连段，副手刀不会自己走一次 hurtEnemy/SA 判定；
        // 下面在真实命中后为副手补发 HitEvent(SE)，并按错峰节奏尝试副手 SA。
        boolean unifiedDualNative = isDualWielding(maid) && slot == EquipmentSlot.MAINHAND
                && comboEntry.mode() == ComboTable.Mode.NATIVE;

        maid.swing(interaction);
        if (Config.SYNC_SWING.get()) {
            SwingPacket.send(maid, interaction);
        }

        // 饰品 onMeleeAttack（doMeleeAttack 会绕过 doHurtTarget，必须手动补）
        maid.getMaidBauble().fireEvent((bauble, stack) -> {
            bauble.onMeleeAttack(maid, stack, target);
            return false;
        });

        // 拔刀剑真伤害
        boolean noDurability = !Config.MAID_BLADE_DURABILITY.get();
        ItemStack bladeBefore = null;
        if (noDurability) {
            // 攻击前把耐久压到 0，并临时挂 Unbreakable，保证这一刀不可能把刀打碎。
            // Unbreakable 只在结算期间存在，finally 里立刻摘掉，避免刀被玩家拿回去后永久不坏。
            state.setDamage(0);
            state.setBroken(false);
            writeStateToTag(blade, state);
            bladeBefore = blade.copy();
            applyTempUnbreakable(blade);
        }
        float healthBefore = target.getHealth();
        boolean hit;
        float ratio = slot == EquipmentSlot.OFFHAND ? DualWieldCompat.offhandRatio() : 1.0F;
        try {
            if (slot == EquipmentSlot.OFFHAND) {
                // 双刃重铸的 withAttackAttributes 只对 Player 换属性，女仆被跳过。
                // 不自己换，副手这一刀算的是主手刀的 ATTACK_DAMAGE。
                HandAttributes.withOffhand(maid,
                        () -> AttackManager.doMeleeAttack(maid, target, true, true, ratio));
            } else {
                AttackManager.doMeleeAttack(maid, target, true, true, ratio);
            }
            hit = target.getHealth() < healthBefore || target.hurtTime > 0;
        } catch (RuntimeException e) {
            BladeSpellMod.LOGGER.warn("[剑咒] 挥刀结算异常：{}", e.toString());
            hit = false;
        } finally {
            if (noDurability) {
                stripTempUnbreakable(blade);
            }
        }

        // 女仆不会修刀：默认把这一刀消耗的耐久还原（含刀被打碎后重新装回）
        if (noDurability) {
            restoreBladeDurability(maid, slot, bladeBefore);
        }

        // NATIVE 双持主手统一出刀：真正的 AttackHelper 只对主手刀调用 hurtEnemy，
        // 副手刀不会收到 HitEvent，基于 HitEvent 的 SE 就永远不触发。
        // 命中后把副手刀的 HitEvent 在副手上下文里补发一次（不额外扣血/不重复扣耐久）。
        if (hit && unifiedDualNative && target.isAlive()) {
            ItemStack offBlade = raw(maid, EquipmentSlot.OFFHAND);
            if (isBlade(offBlade)) {
                ISlashBladeState offState = offBlade.getCapability(CapabilitySlashBlade.BLADESTATE)
                        .resolve().orElse(null);
                if (offState != null) {
                    fireOffhandHitEvent(maid, target, offBlade, offState);
                }
            }
        }

        // TLM 近战后置事件
        MinecraftForge.EVENT_BUS.post(new MaidHurtTarget.Post(maid, target, hit));

        // 命中回咒：法术的"电池"只能靠挥刀充电
        if (hit) {
            SpellSupport.onBladeHit(maid);
        }

        ItemStack currentBlade = raw(maid, slot);
        ISlashBladeState currentState = isBlade(currentBlade)
                ? currentBlade.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().orElse(state)
                : state;

        // 连招推进：NATIVE 按拔刀剑原生状态树，STEPS 按固定步骤表；
        // 刀光由各自的 clickAction / tickAction 生成。
        if (comboEntry.mode() == ComboTable.Mode.NATIVE) {
            ResourceLocation applied = null;
            if (nativePlan != null && nativePlan.action() == NativeAction.RESTART) {
                currentState.updateComboSeq(maid, nativePlan.nextState());
                applied = currentState.getComboSeq();
            } else if (nativePlan != null && nativePlan.action() == NativeAction.PROGRESS) {
                currentState.progressCombo(maid);
                applied = currentState.getComboSeq();
            }
            if (!isNone(applied)) {
                s.combos[hand]++;
                if (Config.DEBUG.get()) {
                    BladeSpellMod.LOGGER.info("[剑咒] 女仆连招（{}）[{}] -> {}（原生·{}，第 {} 刀）",
                            hand == 1 ? "副手" : "主手", comboEntry.id().getPath(), applied,
                            nativePlan.action() == NativeAction.RESTART ? "起手" : "推进", s.combos[hand]);
                }
                if (comboEntry.finisher() == ComboTable.Finisher.PHANTOM_SWORDS
                        && ComboTable.isComboA3(applied)) {
                    spawnPhantomSwords(maid, target, currentState, currentBlade);
                }
            }
        } else {
            boolean cycleFinisher = advanceCombo(maid, currentState, hand);
            if (cycleFinisher && comboEntry.finisher() == ComboTable.Finisher.PHANTOM_SWORDS) {
                spawnPhantomSwords(maid, target, currentState, currentBlade);
            }
        }

        // 剑技：双持 NATIVE 走「主副手轮转」，一次 SA 成功后下一次只优先另一只手；
        // 单持或非 NATIVE 双持仍按每只手各数各的刀。
        boolean arts = false;
        ItemStack offhandArtsBlade = null;
        ISlashBladeState offhandArtsState = null;
        if (Config.ENABLE_ARTS.get()) {
            int every = Math.max(1, Config.ARTS_EVERY.get());
            if (unifiedDualNative) {
                s.attackCount[0]++;
                int swingNo = s.attackCount[0];
                boolean opportunity = comboEntry.artsEveryHit() || swingNo % every == 0 || s.artsRetryNext;
                if (opportunity) {
                    int preferred = s.nextArtsHand == 1 ? 1 : 0;
                    ItemStack preferredBlade = preferred == 0 ? currentBlade : raw(maid, EquipmentSlot.OFFHAND);
                    ISlashBladeState preferredState = preferred == 0 ? currentState : bladeStateOf(preferredBlade);
                    boolean preferredUsable = isArtsUsable(preferredState);
                    boolean released = false;
                    boolean preferredTried = false;
                    if (preferredUsable) {
                        preferredTried = true;
                        released = tryHandArts(maid, preferredBlade, preferredState, preferred);
                        if (released) {
                            if (preferred == 1) {
                                offhandArtsBlade = preferredBlade;
                                offhandArtsState = preferredState;
                            }
                            arts = true;
                            s.nextArtsHand = 1 - preferred;
                            s.artsRetryNext = false;
                            s.artsFailStreak = 0;
                        }
                    }
                    if (!released) {
                        boolean retryableNone = false;
                        if (preferredTried && !isArtsCoolingDown(maid, preferred)) {
                            // 有 SA、有魂、不在冷却仍失败 → doArts 四档都是 none（如星幻 XDrive 在当前连段相位不可起手）。
                            // 下一刀立刻重试，否则 artsEvery=4 会一直踩在同一相位。
                            s.artsFailStreak++;
                            if (s.artsFailStreak < 6) {
                                retryableNone = true;
                                s.artsRetryNext = true;
                            } else {
                                s.artsRetryNext = false;
                            }
                        } else if (!preferredUsable) {
                            s.artsRetryNext = false;
                            s.artsFailStreak = 0;
                        } else {
                            // 冷却中：按正常 artsEvery 节奏等待，不消耗轮转权。
                            s.artsRetryNext = false;
                            s.artsFailStreak = 0;
                        }
                        // 轮到的手不可用（没 SA/魂不足）或连续多次 doArts none 才让另一只手救场；
                        // 轮转权仍留给原来那只手，下一次仍优先它，正常时就是严格主副交替。
                        if (!retryableNone && (s.artsFailStreak >= 6 || !preferredUsable)) {
                            int other = 1 - preferred;
                            ItemStack otherBlade = other == 0 ? currentBlade : raw(maid, EquipmentSlot.OFFHAND);
                            ISlashBladeState otherState = other == 0 ? currentState : bladeStateOf(otherBlade);
                            if (isArtsUsable(otherState) && tryHandArts(maid, otherBlade, otherState, other)) {
                                if (other == 1) {
                                    offhandArtsBlade = otherBlade;
                                    offhandArtsState = otherState;
                                }
                                arts = true;
                                s.artsRetryNext = false;
                                s.artsFailStreak = 0;
                            }
                        }
                    }
                }
            } else {
                s.attackCount[hand]++;
                int swingNo = s.attackCount[hand];
                boolean due = comboEntry.artsEveryHit() || swingNo % every == 0;
                if (due) {
                    arts = tryArts(maid, currentState, hand);
                }
            }
        }
        if (offhandArtsBlade != null && offhandArtsState != null) {
            writeStateToTag(offhandArtsBlade, offhandArtsState);
        }

        // 节奏：A3 的第二次刀光在 frame 6，SA 的判定在 tickAction 里；
        // 出手后立刻排下一刀会打断它们，所以按当前动作给足动画时间。
        int delay = Math.max(1, Config.ATTACK_INTERVAL.get());
        ResourceLocation comboSeq = currentState.getComboSeq();
        if (ComboTable.isComboA3(comboSeq)) {
            delay = Math.max(delay, COMBO_A3_TICKS);
        } else if (ComboTable.isComboC(comboSeq)) {
            delay = Math.max(delay, COMBO_C_TICKS);
        } else if (ComboTable.isDashFinisher(comboSeq)) {
            delay = Math.max(delay, DASH_FINISHER_TICKS);
        }
        if (arts) {
            delay = Math.max(delay, ARTS_ANIMATION_TICKS);
        }
        s.nextAttackTick = maid.tickCount + delay;

        // capability 是运行时真值，tag.bladeState 是客户端 tooltip/耐久条读的快照；
        // 统一在最后写回并只发一次装备包，避免一刀发三次。
        if (isBlade(currentBlade)) {
            writeStateToTag(currentBlade, currentState);
            syncHands(maid);
        }

        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 女仆={} 目标={} 手={} 命中={} 连段={} 魂={} 耐久={}/{}",
                    maid.getId(), target.getId(), slot == EquipmentSlot.OFFHAND ? "副手" : "主手",
                    hit, currentState.getComboSeq(), currentState.getProudSoulCount(),
                    currentState.getDamage(), currentState.getMaxDamage());
        }
    }

    private static void restoreBladeDurability(EntityMaid maid, EquipmentSlot slot, ItemStack before) {
        ItemStack current = raw(maid, slot);
        if (current.isEmpty()) {
            // 理论上攻击前已压到 0，不该碎；真碎了就按攻击前快照装回，并清掉破损
            ItemStack restored = before.copy();
            ISlashBladeState restoredState = restored.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().orElse(null);
            if (restoredState != null) {
                restoredState.setDamage(0);
                restoredState.setBroken(false);
                writeStateToTag(restored, restoredState);
            }
            maid.setItemInHand(interactionOf(slot), restored);
            return;
        }
        if (isBlade(current)) {
            // SlashBlade 的真实耐久在 capability 里，ItemStack 的 damage 只是显示；两边都写
            current.setDamageValue(0);
            ISlashBladeState currentState = current.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().orElse(null);
            if (currentState != null) {
                currentState.setDamage(0);
                currentState.setBroken(false);
            }
        }
    }

    /**
     * 结算期间临时挂 Unbreakable，从 ItemStack.hurtAndBreak 源头跳过扣耐久，
     * 这样即使其它模组又调了一次 hurtEnemy 也不会掉。结算结束立刻摘掉。
     */
    private static void applyTempUnbreakable(ItemStack blade) {
        if (blade.isEmpty()) {
            return;
        }
        CompoundTag tag = blade.getOrCreateTag();
        if (!tag.getBoolean(TAG_UNBREAKABLE)) {
            tag.putBoolean(TAG_UNBREAKABLE, true);
            tag.putBoolean(TAG_MAID_MARK, true);
        }
    }

    /** 只摘掉本模组挂的那一份；玩家自己附魔/铁砧做的 Unbreakable 不动。 */
    private static void stripTempUnbreakable(ItemStack blade) {
        if (blade.isEmpty()) {
            return;
        }
        CompoundTag tag = blade.getTag();
        if (tag != null && tag.getBoolean(TAG_MAID_MARK)) {
            tag.remove(TAG_UNBREAKABLE);
            tag.remove(TAG_MAID_MARK);
        }
    }

    /**
     * SlashBlade 的 capability 才是运行时真值，item tag 里的 bladeState 只是登录/网络同步用的快照。
     * 改完魂/耐久/连段后必须把 capability 写回 tag，否则客户端 tooltip 和耐久条会一直显示旧值。
     */
    public static void writeStateToTag(ItemStack blade, ISlashBladeState state) {
        if (blade == null || blade.isEmpty() || state == null) {
            return;
        }
        CompoundTag tag = blade.getOrCreateTag();
        tag.put("bladeState", state.serializeNBT());
    }

    /** 兼容旧调用点：现在两只手一起同步。 */
    public static void syncMainHand(EntityMaid maid) {
        syncHands(maid);
    }

    /** 把女仆两手的物品同步给周围玩家，避免服务端还原了耐久、客户端还显示掉耐久。 */
    public static void syncHands(EntityMaid maid) {
        if (!(maid.level() instanceof ServerLevel server)) {
            return;
        }
        List<Pair<EquipmentSlot, ItemStack>> equipment = new ArrayList<>(2);
        equipment.add(Pair.of(EquipmentSlot.MAINHAND, raw(maid, EquipmentSlot.MAINHAND).copy()));
        ItemStack offhand = raw(maid, EquipmentSlot.OFFHAND);
        if (!offhand.isEmpty()) {
            equipment.add(Pair.of(EquipmentSlot.OFFHAND, offhand.copy()));
        }
        server.getChunkSource().broadcast(maid, new ClientboundSetEquipmentPacket(maid.getId(), equipment));
    }

    /**
     * 原生状态树推进预判（思路对齐 True POWER of Maid 的 SlashBladeAttackUtils#normalSlashBladeAttack）：
     * 1. 当前状态是 none / 查不到：重新起手；
     * 2. {@code current.getNext(maid)} 为 none：当前状态已到尽头，重新起手；
     * 3. {@code next == current}：状态还在帧门控或自循环里，本轮等待；
     * 4. 其余：可以沿状态图推进（结算后调用 {@code state.progressCombo(maid)} 落地）。
     *
     * <p>必须在该手的双持上下文里调用：{@code resolvCurrentComboState} 会检查
     * {@code user.getMainHandItem()} 是不是拔刀剑。
     */
    private static NativePlan planNativeCombo(EntityMaid maid, ISlashBladeState state,
                                              ComboTable.Entry entry, LivingEntity target) {
        ResourceLocation currentLoc = state.resolvCurrentComboState(maid);
        if (isNone(currentLoc)) {
            return NativePlan.restart(pickNativeStart(maid, state, entry, target));
        }
        var registry = ComboStateRegistry.REGISTRY.get();
        ComboState current = registry == null ? null : registry.getValue(currentLoc);
        if (current == null) {
            return NativePlan.restart(pickNativeStart(maid, state, entry, target));
        }
        ResourceLocation nextLoc = current.getNext(maid);
        if (isNone(nextLoc)) {
            return NativePlan.restart(pickNativeStart(maid, state, entry, target));
        }
        if (nextLoc.equals(currentLoc)) {
            return NativePlan.waitPlan();
        }
        return NativePlan.progress();
    }

    /**
     * 新连段起手状态：按 True POWER 的起手规则 + 配置开关选择分支。
     * 优先级：虚空斩（地面且冷却结束）→ 空中分支（空中起手 / 高处下劈 / 对空上挑）→ 快速斩（中距离）→ 地面 combo_a1。
     */
    private static ResourceLocation pickNativeStart(EntityMaid maid, ISlashBladeState state,
                                                    ComboTable.Entry entry, LivingEntity target) {
        boolean special = entry.specialBranches();
        CombatState s = state(maid);
        if (special && Config.NATIVE_VOID_SLASH.get() && maid.onGround()
                && maid.tickCount >= s.nextVoidSlashTick) {
            s.nextVoidSlashTick = maid.tickCount + Math.max(20, Config.NATIVE_VOID_SLASH_COOLDOWN.get());
            return ComboStateRegistry.VOID_SLASH.getId();
        }
        if (!maid.onGround()) {
            if (special && Config.NATIVE_AIR_COMBO.get()) {
                if (target != null && maid.getY() - target.getY() > 3.0D) {
                    return ComboStateRegistry.AERIAL_CLEAVE.getId();
                }
                return ComboStateRegistry.AERIAL_RAVE_A1.getId();
            }
            return ComboStateRegistry.AERIAL_CLEAVE.getId();
        }
        if (special && Config.NATIVE_AIR_COMBO.get() && target != null
                && target.getY() - maid.getY() > 1.5D) {
            return ComboStateRegistry.UPPERSLASH.getId();
        }
        if (special && Config.NATIVE_RAPID_SLASH.get() && target != null && !maid.isPassenger()
                && maid.distanceTo(target) > 2.5D) {
            return ComboStateRegistry.RAPID_SLASH.getId();
        }
        return ComboStateRegistry.COMBO_A1.getId();
    }

    /**
     * 推进固定步骤连段（dash 预设）并返回当前这一刀是否为预设的最后一步。
     */
    private static boolean advanceCombo(EntityMaid maid, ISlashBladeState state, int hand) {
        CombatState s = state(maid);
        ComboTable.Entry entry = syncComboPreset(maid);
        List<ResourceLocation> steps = entry.steps();
        s.combos[hand]++;
        int index = Math.floorMod(s.combos[hand] - 1, steps.size());
        ResourceLocation comboId = steps.get(index);
        state.updateComboSeq(maid, comboId);
        startPlan(maid, s, comboId, hand);
        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 女仆连招（{}）[{}] -> {}（第 {}/{} 刀）",
                    hand == 1 ? "副手" : "主手", entry.id().getPath(), comboId, index + 1, steps.size());
        }
        return index == steps.size() - 1;
    }

    /**
     * 幻影剑连段的收尾：朝目标方向齐射数把拔刀剑的召唤剑实体。
     * 不走玩家输入事件（SummonedSwordArts 只认 ServerPlayer 按键），直接按它生成的实体参数复刻。
     * 每把剑的伤害取刀上「力量」附魔等级（保底 1），与玩家用附魔刀召剑的尺度一致。
     */
    private static void spawnPhantomSwords(EntityMaid maid, LivingEntity target,
                                           ISlashBladeState state, ItemStack blade) {
        if (!(maid.level() instanceof ServerLevel level)) {
            return;
        }
        try {
            Vec3 origin = maid.getEyePosition().subtract(0.0, 0.35, 0.0);
            Vec3 aim = target != null && target.isAlive()
                    ? new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ())
                    : origin.add(maid.getLookAngle().scale(16.0));
            Vec3 toTarget = aim.subtract(origin);
            if (toTarget.lengthSqr() < 1e-4) {
                toTarget = maid.getLookAngle();
            }
            Vec3 dir = toTarget.normalize();
            Vec3 side = dir.cross(new Vec3(0.0, 1.0, 0.0));
            if (side.lengthSqr() < 1e-4) {
                side = new Vec3(1.0, 0.0, 0.0);
            } else {
                side = side.normalize();
            }
            double damage = Math.max(1, EnchantmentHelper.getItemEnchantmentLevel(Enchantments.POWER_ARROWS, blade));
            int color = state.getColorCode();
            for (int i = 0; i < PHANTOM_SWORD_COUNT; i++) {
                EntityAbstractSummonedSword sword =
                        new EntityAbstractSummonedSword(SlashBlade.RegistryEvents.SummonedSword, level);
                double lateral = (i - (PHANTOM_SWORD_COUNT - 1) / 2.0) * 0.9;
                double vertical = (i % 2 == 0) ? 0.25 : -0.1;
                Vec3 spawnPos = origin.add(side.scale(lateral)).add(0.0, vertical, 0.0).add(dir.scale(0.5));
                sword.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
                sword.setShooter(maid);
                sword.setColor(color);
                sword.setRoll(maid.getRandom().nextFloat() * 360.0F);
                sword.setDamage(damage);
                Vec3 shootDir = aim.subtract(spawnPos);
                if (shootDir.lengthSqr() < 1e-4) {
                    shootDir = dir;
                } else {
                    shootDir = shootDir.normalize();
                }
                sword.shoot(shootDir.x, shootDir.y, shootDir.z, 3.0F, 0.0F);
                level.addFreshEntity(sword);
            }
            level.playSound(null, maid.getX(), maid.getY(), maid.getZ(),
                    SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.35F, 1.45F);
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] 幻影剑齐射：女仆={} 目标={} 数量={} 单剑伤害={}",
                        maid.getId(), target == null ? "-" : target.getId(), PHANTOM_SWORD_COUNT, damage);
            }
        } catch (RuntimeException e) {
            BladeSpellMod.LOGGER.warn("[剑咒] 幻影剑齐射异常：{}", e.toString());
        }
    }

    /**
     * 对齐当前生效的连招预设；预设变化（命令切换 / 双持状态变化 / 配置改动）时清零两手进度，
     * 让下一刀从新预设第一步开始，避免半截旧连段跨表。
     */
    private static ComboTable.Entry syncComboPreset(EntityMaid maid) {
        CombatState s = state(maid);
        ComboTable.Entry entry = ComboTable.resolve(maid);
        if (s.comboEntryId == null || !s.comboEntryId.equals(entry.id())) {
            ResourceLocation previous = s.comboEntryId;
            s.comboEntryId = entry.id();
            s.combos[0] = 0;
            s.combos[1] = 0;
            s.nextArtsHand = 0;
            s.artsRetryNext = false;
            s.artsFailStreak = 0;
            if (previous != null && Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] 连招预设切换：女仆={} {} -> {}",
                        maid.getId(), previous, entry.id());
            }
        }
        return entry;
    }

    private static void startPlan(EntityMaid maid, CombatState s, ResourceLocation comboId, int hand) {
        s.plans[hand].reset(comboId, maid.tickCount);
    }

    /**
     * 女仆没有 ItemSlashBlade 的 inventoryTick，C/A3/JudgementCut 这些
     * 依赖 ComboState.tickAction 的动作必须由服务端每 tick 手动推。
     * 双持时两只手各推各的：刀光/次元斩都必须在「对应那只手」的上下文里生成。
     */
    public static void tickCombo(EntityMaid maid) {
        enforceProtectedDurability(maid);
        syncComboPreset(maid);
        recoverOffhandBlade(maid);
        tickOffhandItem(maid);
        tickCombo(maid, EquipmentSlot.MAINHAND);
        if (isDualWielding(maid)) {
            tickCombo(maid, EquipmentSlot.OFFHAND);
        }
    }

    /**
     * 对齐「女仆用刀不消耗耐久」：除了 mixin 在 damageItem 入口拦截，这里每 tick 兜底把两只手
     * 已经带上的旧耐久（旧版本副手掉的血、或外部模组绕过 damageItem 改的 NBT）还原到 0。
     * 只在有变化时才写 NBT 并同步装备包，正常战斗每 tick 只是两次整数比较。
     */
    private static void enforceProtectedDurability(EntityMaid maid) {
        if (Config.MAID_BLADE_DURABILITY.get()) {
            return;
        }
        boolean changed = false;
        for (EquipmentSlot slot : PROTECTED_DURABILITY_SLOTS) {
            ItemStack blade = raw(maid, slot);
            if (!isBlade(blade)) {
                continue;
            }
            ISlashBladeState bladeState = blade.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().orElse(null);
            if (bladeState == null) {
                continue;
            }
            boolean dirty = false;
            if (blade.getDamageValue() != 0) {
                blade.setDamageValue(0);
                dirty = true;
            }
            if (bladeState.getDamage() != 0 || bladeState.isBroken()) {
                bladeState.setDamage(0);
                bladeState.setBroken(false);
                dirty = true;
            }
            if (dirty) {
                writeStateToTag(blade, bladeState);
                changed = true;
            }
        }
        if (changed) {
            syncHands(maid);
        }
    }

    /**
     * 把被 TLM 工作餐顶进 hideInv 的副手刀捞回来。
     *
     * <p>0.6.2 起 {@code TaskBladeSpell#enableEating} 已经在双持时关掉工作餐，正常不会再被顶掉；
     * 这条只负责收拾历史残留：老版本运行期间刀已经被藏进 hideInv、食物还留在副手的存档。
     * 做法与 TLM 自己的 {@code backCurrentHandItemStack} 一致——副手现物回背包，hideInv slot 0 回副手。
     *
     * <p>守得很紧：只在「开关开 + 主手是刀 + 副手不是刀 + 女仆没在吃东西 + hideInv 里确实是刀」
     * 时才动，且每 40 tick 最多一次，避免和 TLM 的进食流程互相抢槽。
     */
    private static void recoverOffhandBlade(EntityMaid maid) {
        if (!Config.DUAL_WIELD.get() || !DualWieldCompat.isLoaded()) {
            return;
        }
        if (maid.tickCount % 40 != 0 || maid.isUsingItem()) {
            return;
        }
        if (!isBlade(raw(maid, EquipmentSlot.MAINHAND)) || isBlade(raw(maid, EquipmentSlot.OFFHAND))) {
            return;
        }
        try {
            ItemStack hidden = maid.getHideInv().getStackInSlot(0);
            if (!isBlade(hidden)) {
                return;
            }
            ItemStack displaced = raw(maid, EquipmentSlot.OFFHAND);
            if (!displaced.isEmpty()) {
                ItemStack left = net.minecraftforge.items.ItemHandlerHelper.insertItemStacked(
                        maid.getAvailableBackpackInv(), displaced.copy(), false);
                if (!left.isEmpty()) {
                    // 背包塞不下就别动，宁可维持现状也不能把玩家的东西弄丢
                    return;
                }
            }
            ItemStack blade = maid.getHideInv().extractItem(0, hidden.getCount(), false);
            maid.setItemSlot(EquipmentSlot.OFFHAND, blade);
            syncHands(maid);
            BladeSpellMod.LOGGER.info("[剑咒] 副手刀归位（从隐藏槽取回）：女仆={} 刀={} 换出={}",
                    maid.getId(), blade.getItem(), displaced.isEmpty() ? "空" : displaced.getItem());
        } catch (RuntimeException e) {
            BladeSpellMod.LOGGER.warn("[剑咒] 副手刀归位失败：{}", e.toString());
        }
    }

    /**
     * 副手槽的物品不会收到 {@code Item#inventoryTick}（原版只给玩家背包/主手推），
     * 于是副手刀的 BladeState 里依赖 tick 的东西——封印倒计时、自动修复、
     * 部分刀的特效——在副手上是停的。这里按「拔刀之招 2.2.1」同样的做法手动补。
     */
    private static void tickOffhandItem(EntityMaid maid) {
        if (!Config.DUAL_WIELD.get() || !DualWieldCompat.isLoaded()) {
            return;
        }
        ItemStack blade = raw(maid, EquipmentSlot.OFFHAND);
        if (!isBlade(blade)) {
            return;
        }
        try {
            blade.getItem().inventoryTick(blade, maid.level(), maid, 0, true);
        } catch (RuntimeException e) {
            if (OFFHAND_TICK_WARNED.compareAndSet(false, true)) {
                BladeSpellMod.LOGGER.warn("[剑咒] 副手刀 inventoryTick 异常（后续同类不再刷屏）：{}", e.toString());
            }
        }
    }

    private static void tickCombo(EntityMaid maid, EquipmentSlot slot) {
        ItemStack blade = raw(maid, slot);
        if (!isBlade(blade)) {
            return;
        }
        ISlashBladeState state = blade.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().orElse(null);
        if (state == null) {
            return;
        }
        ResourceLocation comboId = state.getComboSeq();
        if (isNone(comboId)) {
            return;
        }

        int hand = handIndex(slot);
        Runnable body = () -> tickComboBody(maid, state, comboId, hand);
        if (slot == EquipmentSlot.OFFHAND) {
            DualWieldCompat.withOffhand(maid, blade, state, body);
        } else {
            body.run();
        }
    }

    private static void tickComboBody(EntityMaid maid, ISlashBladeState state, ResourceLocation comboId, int hand) {
        CombatState s = state(maid);
        SwingPlan plan = s.plans[hand];
        if (plan.combo == null || !plan.combo.equals(comboId)) {
            startPlan(maid, s, comboId, hand);
            plan = s.plans[hand];
        }
        long elapsed = maid.tickCount - plan.startTick;

        // A3 的两道刀光：
        //   裸刀 slashblade:combo_a3 在 frame 2 / 6；
        //   双刃重铸的 dual_combo_a3 在 frame 3 / 8，而且第二段是「副手那一刀」，
        //   必须在副手上下文里生成，否则它按主手的刀算伤害、耐久也记错刀。
        // TimeLineTickAction 的键是 getTicksFromFrames 截断后的 tick 数：dual 为 2 / 5。
        // plan.startTick 比出刀晚 1 tick，所以 Plan 的 elapsed 阈值直接取 2 / 5，
        // 触发时刻正好对齐原生的「出手后第 3 / 6 tick」。
        if (ComboTable.isComboA3(comboId)) {
            boolean dualA3 = comboId.equals(ComboTable.DUAL_COMBO_A3);
            int firstTick = 2;
            int secondTick = dualA3 ? 5 : 6;
            if (!plan.firstAction && elapsed >= firstTick) {
                if (dualA3) {
                    AttackManager.doSlash(maid, -70.0F, false, false, 0.66F);
                } else {
                    AttackManager.doSlash(maid, -61.0F, false, false, 0.44F);
                }
                plan.firstAction = true;
            }
            if (!plan.secondAction && elapsed >= secondTick) {
                if (dualA3) {
                    ItemStack off = raw(maid, EquipmentSlot.OFFHAND);
                    ISlashBladeState offState = off.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().orElse(null);
                    if (offState != null) {
                        DualWieldCompat.withOffhand(maid, off, offState,
                                () -> AttackManager.doSlash(maid, 105.0F, false, false, 0.66F));
                    }
                } else {
                    AttackManager.doSlash(maid, 138.0F, false, false, 0.44F);
                }
                plan.secondAction = true;
            }
            return;
        }

        // 次元斩·绝的实体在 frame 1 生成一次即可。
        if (comboId.equals(ComboStateRegistry.JUDGEMENT_CUT_SLASH_JUST.getId())) {
            if (!plan.firstAction && elapsed >= 1) {
                JudgementCut.doJudgementCutJust(maid);
                plan.firstAction = true;
            }
            return;
        }

        // 其它连段/SA 状态：必须每 tick 调一次 tickAction。
        // 拔刀剑的 TimeLineTickAction 是 `timeLine.get(adjustElapsed)` —— 只在「刚好等于」
        // 预定 tick 时触发，少调一 tick 就永久漏掉那一段（双刃重铸的 dual_combo_a3 就是这样漏的）。
        // 玩家侧 ItemSlashBlade.inventoryTick 也是每 tick 调一次，所以这里对齐玩家行为。
        var registry = ComboStateRegistry.REGISTRY.get();
        ComboState combo = registry == null ? null : registry.getValue(comboId);
        if (combo != null) {
            // 同装避让（0.9.1）：拔刀之招的 CommonEvents.onMaidTick→BladeUtil.tickHeld 和
            // True POWER of Maid 的 MaidTickHandler 都会对「任意持刀女仆」每 tick 调一次主手
            // ItemStack.inventoryTick → ComboState.tickAction(living)。TimeLineTickAction 按帧精确匹配，
            // 我们再调一遍就会把刀光/音效/实体放两遍。检测到这两家时主手时间线交给它们，
            // 我们只保留副手（它们不替副手调 tickAction）。
            if (hand != 0 || !SiblingMods.otherTicksMainhandBlade()) {
                combo.tickAction(maid);
            }
        }
    }

    // ---------------------------------------------------------------- 剑技

    public static boolean tryArts(EntityMaid maid, ISlashBladeState state, int hand) {
        SlashArts arts = state.getSlashArts();
        if (arts == null || arts == SlashArtsRegistry.NONE.get()) {
            return false;
        }

        CombatState s = state(maid);
        long now = maid.tickCount;
        int slot = hand == 1 ? 1 : 0;
        long last = s.lastArtsTick[slot];
        if (last != Long.MIN_VALUE && now - last < Config.ARTS_COOLDOWN.get()) {
            return false;
        }

        int cost = Math.max(0, arts.getProudSoulCost());
        if (cost > 0 && state.getProudSoulCount() < cost) {
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] SA 跳过（{}）：魂不足 {}/{}",
                        slot == 1 ? "副手" : "主手", state.getProudSoulCount(), cost);
            }
            return false;
        }

        // 女仆没有"蓄力"这个过程，直接走 Jackpot 的 SA 状态，再逐档退。
        // 单档兜底不够：有些刀只实现了 Success 或 Super，Jackpot 返回 none 会被误判成"这刀没 SA"。
        ResourceLocation result = null;
        SlashArts.ArtsType used = null;
        for (SlashArts.ArtsType tier : ARTS_TIERS) {
            ResourceLocation candidate = arts.doArts(tier, maid);
            if (!isNone(candidate)) {
                if (ComboTable.isJudgementCut(candidate) && !Config.NATIVE_JUDGEMENT_CUT.get()) {
                    continue;
                }
                result = candidate;
                used = tier;
                break;
            }
        }
        if (result == null) {
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] SA 失败：doArts 四档都返回 none，arts={}", arts);
            }
            return false;
        }
        if (used != SlashArts.ArtsType.Jackpot && Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] SA 降档释放：{} 只有 {} 可用", arts, used);
        }

        state.updateComboSeq(maid, result);
        startPlan(maid, s, result, hand);
        if (cost > 0) {
            state.setProudSoulCount(state.getProudSoulCount() - cost);
        }
        s.lastArtsTick[slot] = now;

        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] SA 释放（{}）：{} -> {}，剩余魂={}",
                    hand == 1 ? "副手" : "主手", arts, result, state.getProudSoulCount());
        }
        return true;
    }

    /**
     * 在副手上下文里补发 HitEvent：SE 监听器通过 event.getSlashBladeState() 拿到副手刀状态，
     * 同时通过 DualWieldContext 让监听器内部读到的 getMainHandItem() 也是副手刀。
     * 不调用 ItemSlashBlade#hurtEnemy，因此不会再走一遍伤害/耐久/ComboState.hitEffect。
     */
    private static void fireOffhandHitEvent(EntityMaid maid, LivingEntity target,
                                            ItemStack offBlade, ISlashBladeState offState) {
        Runnable task = () -> {
            boolean canceled = MinecraftForge.EVENT_BUS.post(
                    new SlashBladeEvent.HitEvent(offBlade, offState, target, maid));
            // SE 监听器可能改魂/特殊计数，写回 tag 快照；装备同步在 swing 末尾统一发
            writeStateToTag(offBlade, offState);
            if (Config.DEBUG.get() && !offState.getSpecialEffects().isEmpty()) {
                BladeSpellMod.LOGGER.info("[剑咒] 副手 SE 命中派发：女仆={} 目标={} SE={} 取消={}",
                        maid.getId(), target.getId(), offState.getSpecialEffects(), canceled);
            }
        };
        DualWieldCompat.withOffhand(maid, offBlade, offState,
                () -> HandAttributes.withOffhand(maid, task));
    }

    /**
     * 副手 SA：doArts / updateComboSeq 内部会读 getMainHandItem()，必须整段在副手上下文里跑，
     * 否则 SA 判定和魂消耗都会落到主手刀上。SA 状态写进副手 BladeState，由 tickCombo(OFFHAND) 每 tick 推进。
     */
    private static ISlashBladeState bladeStateOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return stack.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().orElse(null);
    }

    private static boolean isArtsUsable(ISlashBladeState state) {
        if (state == null) {
            return false;
        }
        SlashArts arts = state.getSlashArts();
        if (arts == null || arts == SlashArtsRegistry.NONE.get()) {
            return false;
        }
        int cost = Math.max(0, arts.getProudSoulCost());
        return cost == 0 || state.getProudSoulCount() >= cost;
    }

    private static boolean isArtsCoolingDown(EntityMaid maid, int hand) {
        long last = state(maid).lastArtsTick[hand == 1 ? 1 : 0];
        return last != Long.MIN_VALUE && maid.tickCount - last < Config.ARTS_COOLDOWN.get();
    }

    private static boolean tryHandArts(EntityMaid maid, ItemStack blade, ISlashBladeState state, int hand) {
        if (blade == null || blade.isEmpty() || state == null) {
            return false;
        }
        return hand == 1 ? tryOffhandArts(maid, blade, state) : tryArts(maid, state, 0);
    }

    private static boolean tryOffhandArts(EntityMaid maid, ItemStack offBlade, ISlashBladeState offState) {
        final boolean[] result = {false};
        DualWieldCompat.withOffhand(maid, offBlade, offState,
                () -> result[0] = tryArts(maid, offState, 1));
        return result[0];
    }

    private static boolean isNone(ResourceLocation id) {
        return id == null || ComboStateRegistry.NONE.getId().equals(id);
    }
}