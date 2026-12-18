/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.irons;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.inventory.handler.BaubleItemHandler;
import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.compat.curios.CuriosCompat;
import com.ripple.bladespell.item.bauble.SpellSongMagatamaBauble;
import com.ripple.bladespell.network.PodSyncPacket;
import com.ripple.bladespell.spell.SpellSupport;
import com.ripple.bladespell.task.BladeTargeting;
import com.ripple.bladespell.task.TaskBladeSpell;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.items.wrapper.CombinedInvWrapper;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 铁魔法的独立「法杖 Pod」施法进程。
 *
 * <h2>和旧版 IronsCaster 的区别</h2>
 * 旧版施法挂在近战排程上：要等挥刀窗口、会 lockSwing、停寻路、挥主手，
 * 施法期间整只女仆的近战都让路。现在铁魔法独立成一个类似尼尔 Pod 的进程：
 * <ul>
 *   <li>不要求 {@code BladeDriver.canAttackNow}，不 {@code lockSwing}，不 {@code maid.swing}，
 *       不停寻路；剑照砍、法术照放；</li>
 *   <li>专属 Curios 法杖槽（{@code bladespell_staff}）里的铁魔法法杖决定：施法资格、
 *       法杖属性加成（{@link StaffAttributes}）、渲染（{@link PodSyncPacket}）、投射物起点
 *       （{@link StaffPodPose}/{@link StaffProjectileRedirector}）；</li>
 *   <li>独立节奏 {@code podCastInterval}（默认 24 tick）、独立索敌距离 {@code podRange}（默认 16 格）；</li>
 *   <li>法术来源：优先法杖 {@code ISpellContainer} 里灌注的法术，冷却/不可用/没灌注时
 *       退回老书源扫描（双手+背包、TLM 饰品栏、Curios 法术书/卷轴）；</li>
 *   <li>仍吃本模组「咒力」资源（{@link SpellSupport}）：剑打出来的咒力供 Pod 消耗，
 *       法术冷却也照旧按 {@code ironsCooldownScale} 缩放。</li>
 * </ul>
 */
public final class StaffPodCaster {

    private static final Map<UUID, PodState> STATES = new ConcurrentHashMap<>();

    /** 施法中客户端朝向同步间隔（tick）。 */
    private static final int SYNC_CAST_INTERVAL = 5;

    /** 无目标时重新找目标的间隔（tick），比施法间隔短，避免怪走进来还要等一秒多。 */
    private static final int IDLE_SEARCH_INTERVAL = 8;

    private static final class PodState {
        /**
         * 必须传 {@code true}（女仆是 Mob），并且建完立刻碰一次 {@code getSyncedData()}。
         * {@code initiateCast()} 直接访问懒加载的 {@code syncedSpellData} 字段，
         * 不先初始化，每只女仆的第一次施法必 NPE。
         */
        final MagicData magicData = new MagicData(true);
        final Map<String, Long> readyAt = new ConcurrentHashMap<>();

        AbstractSpell casting;
        int castingLevel;
        long castingFinishTick;
        /** 当前正在引导的目标；Pod 可独立于女仆的近战目标。 */
        LivingEntity castTarget;

        List<SpellData> books = List.of();
        long booksRefreshedAt = Long.MIN_VALUE;
        long lastDiagTick = Long.MIN_VALUE;

        long nextCastTick = Long.MIN_VALUE;
        long lastSyncTick = Long.MIN_VALUE;
        int lastSentState = -1;
        ItemStack lastSentStaff = ItemStack.EMPTY;
        float aimYaw;
        float aimPitch;

        PodState() {
            magicData.getSyncedData();
        }
    }

    private StaffPodCaster() {
    }

    private static PodState state(EntityMaid maid) {
        PodState s = STATES.computeIfAbsent(maid.getUUID(), k -> new PodState());
        // 实体重载后 tickCount 归零：旧冷却/排程会变成永远等不到，必须整表作废。
        boolean staleCast = s.castingFinishTick != 0L
                && s.castingFinishTick - maid.tickCount > IronCastRuntime.STALE_TICK_WINDOW;
        boolean staleBooks = s.booksRefreshedAt != Long.MIN_VALUE
                && s.booksRefreshedAt - maid.tickCount > IronCastRuntime.STALE_TICK_WINDOW;
        boolean staleSchedule = s.nextCastTick != Long.MIN_VALUE
                && s.nextCastTick - maid.tickCount > IronCastRuntime.STALE_TICK_WINDOW;
        boolean staleSync = s.lastSyncTick != Long.MIN_VALUE
                && s.lastSyncTick - maid.tickCount > IronCastRuntime.STALE_TICK_WINDOW;
        if (staleCast || staleBooks || staleSchedule || staleSync) {
            if (Config.DEBUG.get() && s.casting != null) {
                BladeSpellMod.LOGGER.info("[剑咒] Pod 排程作废（实体重载）：法术={} 女仆={}",
                        IronCastRuntime.safeSpellId(s.casting), maid.getId());
            }
            s.casting = null;
            s.castingLevel = 0;
            s.castingFinishTick = 0L;
            s.castTarget = null;
            s.booksRefreshedAt = Long.MIN_VALUE;
            s.lastDiagTick = Long.MIN_VALUE;
            s.nextCastTick = Long.MIN_VALUE;
            s.lastSyncTick = Long.MIN_VALUE;
            s.lastSentState = -1;
            s.lastSentStaff = ItemStack.EMPTY;
            s.readyAt.clear();
            IronCastRuntime.resetMagic(s.magicData);
        }
        return s;
    }

    public static void forget(EntityMaid maid) {
        if (maid == null) {
            return;
        }
        PodState s = STATES.remove(maid.getUUID());
        if (s != null) {
            // MagicData 里的 TargetEntityCastData 强引用目标实体，不清会拖住已卸载的怪
            IronCastRuntime.resetMagic(s.magicData);
            s.books = List.of();
            s.castTarget = null;
        }
        StaffAttributes.forget(maid);
    }

    /** 是否正在吟唱。只用于诊断/同步，不再用来阻塞近战。 */
    static boolean isCasting(EntityMaid maid) {
        PodState s = STATES.get(maid.getUUID());
        return s != null && s.casting != null;
    }

    /** 书源或 Curios 变化时让缓存和客户端同步立刻失效，下一 tick 重扫/重发。 */
    static void invalidateBooks(EntityMaid maid) {
        PodState s = STATES.get(maid.getUUID());
        if (s != null) {
            s.books = List.of();
            s.booksRefreshedAt = Long.MIN_VALUE;
            s.lastSentState = -1;
            s.lastSentStaff = ItemStack.EMPTY;
        }
    }

    // ---------------------------------------------------------------- 主循环

    /**
     * @return true 表示本 tick Pod 正在施法（或刚开始施法）；false 表示待机/无资格。
     *         该返回值不再用于阻塞近战，仅作诊断兼容。
     */
    static boolean tick(EntityMaid maid) {
        if (!Config.POD_ENABLE.get()) {
            PodState old = STATES.get(maid.getUUID());
            if (old != null) {
                if (old.casting != null) {
                    abort(maid, old, "Pod 已关闭");
                }
                syncPod(maid, old, PodSyncPacket.STATE_HIDDEN, ItemStack.EMPTY, true);
            }
            StaffAttributes.forget(maid);
            return false;
        }

        PodState s = state(maid);
        StaffAttributes.sync(maid);
        ItemStack staff = StaffAttributes.staffStack(maid);
        boolean hasStaff = !staff.isEmpty();

        if (Config.POD_REQUIRE_STAFF.get() && !hasStaff) {
            if (s.casting != null) {
                abort(maid, s, "法杖已取下");
            }
            syncPod(maid, s, PodSyncPacket.STATE_HIDDEN, ItemStack.EMPTY, false);
            return false;
        }

        if (s.casting != null) {
            if (maid.tickCount - s.castingFinishTick > IronCastRuntime.STUCK_TIMEOUT) {
                abort(maid, s, "吟唱超时");
                syncPod(maid, s, hasStaff ? PodSyncPacket.STATE_IDLE : PodSyncPacket.STATE_HIDDEN,
                        staff, false);
                return false;
            }
            LivingEntity live = activeTarget(maid, s);
            if (live == null || !live.isAlive() || live.isRemoved()) {
                // 持续型法术（虹吸射线等）引导期间目标被刀砍死是常态：先换目标，换不到再断。
                if (s.casting.getCastType() == CastType.CONTINUOUS && retarget(maid, s)) {
                    // 换到了，本 tick 继续走吟唱
                } else {
                    abort(maid, s, "目标丢失");
                    syncPod(maid, s, hasStaff ? PodSyncPacket.STATE_IDLE : PodSyncPacket.STATE_HIDDEN,
                            staff, false);
                    return false;
                }
            }
            try {
                continueCasting(maid, s);
            } catch (Throwable t) {
                abort(maid, s, t.toString());
                syncPod(maid, s, hasStaff ? PodSyncPacket.STATE_IDLE : PodSyncPacket.STATE_HIDDEN,
                        staff, false);
                return false;
            }
            boolean stillCasting = s.casting != null;
            syncPod(maid, s,
                    stillCasting && hasStaff ? PodSyncPacket.STATE_CASTING
                            : (hasStaff ? PodSyncPacket.STATE_IDLE : PodSyncPacket.STATE_HIDDEN),
                    staff, false);
            return stillCasting;
        }

        syncPod(maid, s, hasStaff ? PodSyncPacket.STATE_IDLE : PodSyncPacket.STATE_HIDDEN,
                staff, false);

        if (s.nextCastTick == Long.MIN_VALUE) {
            s.nextCastTick = maid.tickCount;
        }
        if (maid.tickCount < s.nextCastTick) {
            return false;
        }

        LivingEntity target = resolveTarget(maid);
        if (target == null) {
            s.nextCastTick = (long) maid.tickCount + IDLE_SEARCH_INTERVAL;
            return false;
        }

        SpellData chosen = pick(maid, s, staff);
        if (chosen == null) {
            s.nextCastTick = (long) maid.tickCount + Math.max(IDLE_SEARCH_INTERVAL,
                    castInterval(maid));
            diagnose(maid, s, staff);
            return false;
        }

        s.nextCastTick = (long) maid.tickCount + castInterval(maid);
        try {
            boolean started = startCasting(maid, s, chosen, target, staff);
            if (started) {
                syncPod(maid, s,
                        s.casting != null && hasStaff ? PodSyncPacket.STATE_CASTING
                                : (hasStaff ? PodSyncPacket.STATE_IDLE : PodSyncPacket.STATE_HIDDEN),
                        staff, true);
            }
            return started;
        } catch (Throwable t) {
            // 起手途中炸了：状态可能只初始化了一半，清干净
            abort(maid, s, "起手异常 " + t);
            syncPod(maid, s, hasStaff ? PodSyncPacket.STATE_IDLE : PodSyncPacket.STATE_HIDDEN,
                    staff, true);
            return false;
        }
    }

    private static LivingEntity activeTarget(EntityMaid maid, PodState s) {
        if (s.castTarget != null && s.castTarget.isAlive() && !s.castTarget.isRemoved()
                && s.castTarget != maid) {
            return s.castTarget;
        }
        LivingEntity fallback = maid.getTarget();
        if (fallback != null && fallback.isAlive() && !fallback.isRemoved() && fallback != maid) {
            s.castTarget = fallback;
            return fallback;
        }
        return null;
    }

    /** 优先女仆已有近战目标（须合法且在 Pod 射程内），否则独立找 16 格内最近目标。 */
    private static LivingEntity resolveTarget(EntityMaid maid) {
        double range = Config.POD_RANGE.get();
        double rangeSqr = range * range;
        LivingEntity current = maid.getTarget();
        if (current != null && current.isAlive() && !current.isRemoved() && current != maid
                && BladeTargeting.isValid(maid, current)
                && maid.distanceToSqr(current) <= rangeSqr) {
            return current;
        }
        Mob nearest = BladeTargeting.findNearest(maid, range);
        if (nearest == null) {
            return null;
        }
        // 女仆没有近战目标时顺手把目标告诉大脑，让她自己也能追上；有别的目标时不抢。
        if (maid.getTarget() == null) {
            maid.setTarget(nearest);
            maid.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, nearest);
        }
        return nearest;
    }

    /**
     * 引导途中换目标。判定沿用战斗层同一套 {@code BladeTargeting}，
     * 再让法术自己用 {@code shouldAIStopCasting} 否决一次（虹吸射线靠它判目标是否超出射程）。
     */
    private static boolean retarget(EntityMaid maid, PodState s) {
        double range = Config.POD_RANGE.get();
        Mob next = BladeTargeting.findNearest(maid, range);
        if (next == null) {
            return false;
        }
        try {
            if (s.casting.shouldAIStopCasting(s.castingLevel, maid, next)) {
                return false;
            }
        } catch (Throwable ignored) {
            // 第三方法术的这个钩子炸了就当我们自己能打
        }
        s.castTarget = next;
        if (maid.getTarget() == null) {
            maid.setTarget(next);
            // EntityMaid.getTarget() 被 TLM 覆写成只读大脑 ATTACK_TARGET 记忆，两处都要写
            maid.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, next);
        }
        IronCastRuntime.aimAt(maid, next);
        s.magicData.setAdditionalCastData(IronCastRuntime.castDataFor(s.casting, next));
        updateAim(maid, s, next);
        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] Pod 引导换目标：法术={} 新目标={} 女仆={}",
                    IronCastRuntime.safeSpellId(s.casting), next.getId(), maid.getId());
        }
        return true;
    }

    private static void continueCasting(EntityMaid maid, PodState s) {
        AbstractSpell spell = s.casting;
        LivingEntity target = activeTarget(maid, s);
        if (target != null) {
            IronCastRuntime.aimAt(maid, target);
        }
        updateAim(maid, s, target);

        s.magicData.handleCastDuration();
        int remaining = s.magicData.getCastDurationRemaining();
        if (remaining > 0) {
            spell.onServerCastTick(maid.level(), s.castingLevel, maid, s.magicData);
            // 持续型法术的伤害按段落结算：铁魔法自己也是每 10 tick 走一次 onCast
            if (spell.getCastType() == CastType.CONTINUOUS && (remaining + 1) % 10 == 0) {
                IronCastRuntime.cast(maid, spell, s.castingLevel, s.magicData, target);
            }
            return;
        }
        finish(maid, s);
    }

    private static void finish(EntityMaid maid, PodState s) {
        AbstractSpell spell = s.casting;
        int level = s.castingLevel;
        LivingEntity target = activeTarget(maid, s);
        String spellId = IronCastRuntime.safeSpellId(spell);
        try {
            // 和 AbstractSpellCastingMob 一致：只有 LONG / INSTANT 在收尾时结算一次，
            // CONTINUOUS 的伤害已经在吟唱过程中按段落打完了，再补一次就是多打一下
            CastType type = spell.getCastType();
            if (type == CastType.LONG || type == CastType.INSTANT) {
                IronCastRuntime.cast(maid, spell, level, s.magicData, target);
            }
            // 收尾钩子：召唤/收束类法术把真正的逻辑放在这里
            spell.onServerCastComplete(maid.level(), level, maid, s.magicData, false);
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] Pod 铁魔法完成：法术={} 等级={} 女仆={}",
                        spellId, level, maid.getId());
            }
        } catch (Throwable t) {
            BladeSpellMod.LOGGER.warn("[剑咒] Pod 铁魔法结算异常：{} {}", spellId, t.toString());
        } finally {
            clear(maid, s, spell, spellId);
        }
    }

    /** 异常/超时兜底：把状态清干净并给这个法术记一次冷却。 */
    private static void abort(EntityMaid maid, PodState s, String reason) {
        AbstractSpell spell = s.casting;
        String spellId = IronCastRuntime.safeSpellId(spell);
        BladeSpellMod.LOGGER.warn("[剑咒] Pod 施法中断（{}）：法术={} 女仆={}", reason, spellId, maid.getId());
        clear(maid, s, spell, spellId);
    }

    private static void clear(EntityMaid maid, PodState s, AbstractSpell spell, String spellId) {
        if (spellId != null && !spellId.isEmpty()) {
            long cooldown = 200L;
            try {
                cooldown = Math.max(20, (int) (spell.getSpellCooldown()
                        * Config.IRONS_COOLDOWN_SCALE.get()
                        * cooldownReductionFactor(maid)));
            } catch (Throwable ignored) {
                // 冷却读不到就用兜底值
            }
            s.readyAt.put(spellId, (long) maid.tickCount + cooldown);
        }
        s.casting = null;
        s.castingLevel = 0;
        s.castingFinishTick = 0L;
        s.castTarget = null;
        IronCastRuntime.resetMagic(s.magicData);
        s.nextCastTick = (long) maid.tickCount + castInterval(maid);
    }

    /** Pod 两次施法尝试的间隔：基础值 × 咒咏勾玉 0.8。 */
    private static int castInterval(EntityMaid maid) {
        double ticks = Config.POD_CAST_INTERVAL.get();
        if (SpellSongMagatamaBauble.isEquipped(maid)) {
            ticks *= SpellSongMagatamaBauble.CAST_INTERVAL_MULTIPLIER;
        }
        return Math.max(1, (int) Math.round(ticks));
    }

    /**
     * 铁魔法冷却缩减属性倍率：与铁魔法 {@code Utils.applyCooldownReduction} 同一公式
     * （属性基点 1.0，+0.10 即基础冷却 ×0.9）。法杖属性与咒咏勾玉都走实体属性。
     */
    private static double cooldownReductionFactor(EntityMaid maid) {
        if (maid == null || !IronsCompat.isLoaded()) {
            return 1.0D;
        }
        Attribute attribute = ForgeRegistries.ATTRIBUTES.getValue(
                new ResourceLocation(IronsCompat.MOD_ID, "cooldown_reduction"));
        if (attribute == null || maid.getAttribute(attribute) == null) {
            return 1.0D;
        }
        double value = maid.getAttributeValue(attribute);
        double soft = value <= 1.5D ? value : -0.25D / (value - 1.0D) + 2.0D;
        return Math.max(0.1D, 2.0D - soft);
    }

    // ---------------------------------------------------------------- 起手

    private static boolean startCasting(EntityMaid maid, PodState s, SpellData data,
                                        LivingEntity target, ItemStack staff) {
        AbstractSpell spell = data.getSpell();
        int level = Math.max(1, data.getLevel());

        // 先瞄准再做预检：针灸/指向性法术的 checkPreCastConditions 沿施法者视线做射线
        IronCastRuntime.aimAt(maid, target);

        if (!spell.checkPreCastConditions(maid.level(), level, maid, s.magicData)) {
            s.readyAt.put(spell.getSpellId(),
                    (long) maid.tickCount + IronCastRuntime.PRECAST_FAIL_COOLDOWN);
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] Pod 铁魔法预检失败：{} 女仆={}",
                        spell.getSpellId(), maid.getId());
            }
            return false;
        }

        int cost = IronCastRuntime.chargeCost(spell, level);
        if (!SpellSupport.trySpend(maid, cost)) {
            return false;
        }

        try {
            s.castTarget = target;
            s.magicData.setAdditionalCastData(IronCastRuntime.castDataFor(spell, target));

            int castTime = Math.max(0, spell.getEffectiveCastTime(level, maid));
            s.casting = spell;
            s.castingLevel = level;
            s.castingFinishTick = (long) maid.tickCount + castTime;

            s.magicData.initiateCast(spell, level, castTime, CastSource.MOB, SpellSelectionManager.MAINHAND);
            spell.onServerPreCast(maid.level(), level, maid, s.magicData);
            updateAim(maid, s, target);

            // Pod 独立进程：不 lockSwing、不停寻路、不挥主手、不占用近战攻击间隔
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] Pod 铁魔法起手：法术={} 等级={} 吟唱={}tick 咒力={}/{} "
                                + "目标={} 法杖={} 女仆={}",
                        spell.getSpellId(), level, castTime, SpellSupport.chargeOf(maid),
                        SpellSupport.maxCharge(), target.getId(),
                        staff.isEmpty() ? "无" : staff.getHoverName().getString(), maid.getId());
            }

            // 瞬发法术当场结算
            if (castTime <= 0) {
                finish(maid, s);
            }
            return true;
        } catch (Throwable t) {
            // 已经扣掉的咒力要还回去，否则一次异常就白扣一发
            SpellSupport.refund(maid, cost);
            throw t;
        }
    }

    private static void updateAim(EntityMaid maid, PodState s, LivingEntity target) {
        Vec3 aimPoint = StaffPodPose.aimPoint(maid, target);
        float[] angles = StaffPodPose.aimAngles(maid, aimPoint);
        s.aimYaw = angles[0];
        s.aimPitch = angles[1];
    }

    // ---------------------------------------------------------------- 选法术

    private static SpellData pick(EntityMaid maid, PodState s, ItemStack staff) {
        // 1) 优先法杖里灌注的法术
        if (Config.POD_USE_IMBUED_SPELL.get() && !staff.isEmpty()) {
            SpellData fromStaff = pickUsable(maid, s, spellsFrom(staff));
            if (fromStaff != null) {
                return fromStaff;
            }
        }
        // 2) 法杖没灌注/在冷却/咒力不够时退回法术书与卷轴
        return pickUsable(maid, s, books(maid, s, staff));
    }

    private static SpellData pickUsable(EntityMaid maid, PodState s, List<SpellData> available) {
        if (available.isEmpty()) {
            return null;
        }
        List<SpellData> usable = new ArrayList<>(available.size());
        for (SpellData data : available) {
            AbstractSpell spell = data.getSpell();
            if (spell == null) {
                continue;
            }
            if (maid.tickCount < s.readyAt.getOrDefault(spell.getSpellId(), 0L)) {
                continue;
            }
            if (SpellSupport.chargeOf(maid) < IronCastRuntime.chargeCost(spell, Math.max(1, data.getLevel()))) {
                continue;
            }
            usable.add(data);
        }
        if (usable.isEmpty()) {
            return null;
        }
        // 和「万法皆通」一样在可用法术里随机
        return usable.get(maid.getRandom().nextInt(usable.size()));
    }

    private static List<SpellData> spellsFrom(ItemStack stack) {
        List<SpellData> out = new ArrayList<>(2);
        IronCastRuntime.addFromContainer(out, stack);
        return out;
    }

    /** 书里有法术却一个都放不出来时，节流报一次原因。 */
    private static void diagnose(EntityMaid maid, PodState s, ItemStack staff) {
        if (!Config.DEBUG.get()) {
            return;
        }
        if (s.lastDiagTick != Long.MIN_VALUE
                && maid.tickCount - s.lastDiagTick < IronCastRuntime.DIAG_INTERVAL) {
            return;
        }
        s.lastDiagTick = maid.tickCount;
        List<SpellData> staffSpells = Config.POD_USE_IMBUED_SPELL.get() && !staff.isEmpty()
                ? spellsFrom(staff) : List.of();
        List<SpellData> bookSpells = books(maid, s, staff);
        if (staffSpells.isEmpty() && bookSpells.isEmpty()) {
            return;
        }
        int cooling = 0;
        int expensive = 0;
        int charge = SpellSupport.chargeOf(maid);
        for (List<SpellData> list : List.of(staffSpells, bookSpells)) {
            for (SpellData data : list) {
                AbstractSpell spell = data.getSpell();
                if (spell == null) {
                    continue;
                }
                if (maid.tickCount < s.readyAt.getOrDefault(spell.getSpellId(), 0L)) {
                    cooling++;
                } else if (charge < IronCastRuntime.chargeCost(spell, Math.max(1, data.getLevel()))) {
                    expensive++;
                }
            }
        }
        BladeSpellMod.LOGGER.info("[剑咒] Pod 待命：女仆={} 法杖={} 灌注法术={} 书上法术={} 冷却中={} "
                        + "咒力不足={} 当前咒力={}/{}",
                maid.getId(), staff.isEmpty() ? "无" : staff.getHoverName().getString(),
                staffSpells.size(), bookSpells.size(), cooling, expensive, charge, SpellSupport.maxCharge());
    }

    private static List<SpellData> books(EntityMaid maid, PodState s, ItemStack staff) {
        if (s.booksRefreshedAt != Long.MIN_VALUE
                && maid.tickCount - s.booksRefreshedAt < IronCastRuntime.BOOK_CACHE_TICKS) {
            return s.books;
        }
        List<SpellData> out = new ArrayList<>();

        // 1) 双手 + 背包：和「万法皆通」SpellBookManager.initSpellBooks 同一个入口。
        try {
            CombinedInvWrapper inv = maid.getAvailableInv(true);
            for (int i = 0; i < inv.getSlots(); i++) {
                IronCastRuntime.addFromContainer(out, inv.getStackInSlot(i));
            }
        } catch (RuntimeException ignored) {
            // 实体初始化早期背包可能还没挂上，下一轮再扫
        }

        // 2) TLM 自己的饰品栏：不在 getAvailableInv 里，单独扫。
        try {
            BaubleItemHandler baubles = maid.getMaidBauble();
            for (int i = 0; i < baubles.getSlots(); i++) {
                IronCastRuntime.addFromContainer(out, baubles.getStackInSlot(i));
            }
        } catch (RuntimeException ignored) {
            // 同上
        }

        // 3) Curios 饰品槽：TLM 的数据包把 spellbook / scroll 槽授给了女仆。
        //    排除正在专属法杖槽里的法杖，避免把灌注法术当法术书重复加入。
        for (ItemStack stack : CuriosCompat.collect(maid, candidate ->
                ISpellContainer.isSpellContainer(candidate)
                        && (staff.isEmpty() || !ItemStack.matches(candidate, staff)))) {
            IronCastRuntime.addFromContainer(out, stack);
        }

        s.books = out;
        s.booksRefreshedAt = maid.tickCount;
        return out;
    }

    // ---------------------------------------------------------------- 客户端同步

    private static void syncPod(EntityMaid maid, PodState s, int state, ItemStack staff, boolean force) {
        ItemStack safeStaff = staff == null ? ItemStack.EMPTY : staff;
        boolean stateChanged = state != s.lastSentState || !ItemStack.matches(safeStaff, s.lastSentStaff);
        long now = maid.tickCount;
        boolean castUpdate = state == PodSyncPacket.STATE_CASTING
                && (s.lastSyncTick == Long.MIN_VALUE || now - s.lastSyncTick >= SYNC_CAST_INTERVAL);
        if (!force && !stateChanged && !castUpdate) {
            return;
        }
        s.lastSentState = state;
        s.lastSentStaff = safeStaff.isEmpty() ? ItemStack.EMPTY : safeStaff.copy();
        s.lastSyncTick = now;
        PodSyncPacket.send(maid, safeStaff, state, s.aimYaw, s.aimPitch);
    }

    /** 玩家开始追踪女仆时补发一次 Pod 状态（不用等女仆 tick 触发状态变化）。 */
    static void syncToPlayer(ServerPlayer player, EntityMaid maid) {
        if (player == null || maid == null || !TaskBladeSpell.isBladeSpellTask(maid)) {
            return;
        }
        if (!Config.POD_ENABLE.get() || !Config.USE_IRONS.get()) {
            PodSyncPacket.sendTo(player, maid.getId(), ItemStack.EMPTY,
                    PodSyncPacket.STATE_HIDDEN, 0.0F, 0.0F);
            return;
        }
        ItemStack staff = Config.POD_ENABLE.get() ? StaffAttributes.staffStack(maid) : ItemStack.EMPTY;
        if (staff.isEmpty()) {
            PodSyncPacket.sendTo(player, maid.getId(), ItemStack.EMPTY,
                    PodSyncPacket.STATE_HIDDEN, 0.0F, 0.0F);
            return;
        }
        PodState s = STATES.get(maid.getUUID());
        boolean casting = s != null && s.casting != null;
        float yaw = 0.0F;
        float pitch = 0.0F;
        if (casting) {
            yaw = s.aimYaw;
            pitch = s.aimPitch;
        } else {
            LivingEntity target = maid.getTarget();
            if (target != null && target.isAlive()) {
                float[] angles = StaffPodPose.aimAngles(maid, StaffPodPose.aimPoint(maid, target));
                yaw = angles[0];
                pitch = angles[1];
            }
        }
        PodSyncPacket.sendTo(player, maid.getId(), staff,
                casting ? PodSyncPacket.STATE_CASTING : PodSyncPacket.STATE_IDLE, yaw, pitch);
    }
}