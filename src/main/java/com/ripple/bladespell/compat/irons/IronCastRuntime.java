/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.irons;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.spell.SpellSupport;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.ICastData;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.api.spells.SpellSlot;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import io.redspace.ironsspellbooks.spells.CastingMobAimingData;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * 铁魔法施法的共享运行时：只处理「怎么把法术放出来」这一层，
 * 不含任何近战排程，也不依赖 {@code BladeDriver}。
 *
 * <p>照抄铁魔法非玩家施法路径 {@code AbstractSpellCastingMob}：
 * <pre>
 * checkPreCastConditions
 * → initiateCast(spell, level, effectiveCastTime, CastSource.MOB, SpellSelectionManager.MAINHAND)
 * → onServerPreCast
 * → 每 tick handleCastDuration + onServerCastTick（CONTINUOUS 每 10 tick 补一次 onCast）
 * → 吟唱结束：LONG/INSTANT 走一次 onCast，然后一律 onServerCastComplete
 * </pre>
 * 用 {@code CastSource.MOB} 而不是 SPELLBOOK：SPELLBOOK 会让部分法术走「玩家手持法术书」
 * 的分支（玩家冷却、玩家 UI 同步、创造模式判定），女仆没有这些东西。
 */
final class IronCastRuntime {

    /** 法术书缓存的兜底重扫间隔。换书/换背包/换饰品都有事件即时标脏。 */
    static final int BOOK_CACHE_TICKS = 40;

    /** 预检失败的法术先冷藏这么久，避免每 tick 重试同一个放不出来的法术。 */
    static final int PRECAST_FAIL_COOLDOWN = 100;

    /** 吟唱超过这个 tick 数就强制中断（正常吟唱最长几秒，超过说明状态坏了）。 */
    static final int STUCK_TIMEOUT = 200;

    /** 换世界/重载后 tickCount 归零，旧时间戳会变成「永远等不到」。 */
    static final int STALE_TICK_WINDOW = 400;

    /** 诊断日志节流：书里有法术却放不出来时，每这么久报一次原因。 */
    static final int DIAG_INTERVAL = 200;

    /** 引导法术换目标的搜索半径。虹吸射线射程 12 格，留一点余量。 */
    static final double CONTINUOUS_RETARGET_RANGE = 16.0D;

    private IronCastRuntime() {
    }

    static void aimAt(EntityMaid maid, LivingEntity target) {
        if (target == null) {
            return;
        }
        maid.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
        maid.getLookControl().setLookAt(target, 30.0F, 30.0F);
    }

    /**
     * 选对 cast data。持续型射线法术（虹吸射线等）的 {@code onServerCastTick} / {@code onCast}
     * 只认 {@code CastingMobAimingData}：给错了它就拿不到瞄准点，只能沿实体当前朝向发射。
     */
    static ICastData castDataFor(AbstractSpell spell, LivingEntity target) {
        try {
            if (spell.getEmptyCastData() instanceof CastingMobAimingData) {
                CastingMobAimingData aim = new CastingMobAimingData();
                // strength=1 直接把瞄准点落到目标身上，之后每 tick 由法术自己插值跟随
                aim.updateAim(target, 1.0F);
                return aim;
            }
        } catch (Throwable ignored) {
            // 第三方法术的 getEmptyCastData 炸了就退回通用目标数据
        }
        return new TargetEntityCastData(target);
    }

    /** 咒力消耗按铁魔法自己的法力消耗折算，书里越贵的法术越吃咒力。 */
    static int chargeCost(AbstractSpell spell, int level) {
        double scale = Config.IRONS_CHARGE_SCALE.get();
        int scaled = (int) Math.round(spell.getManaCost(level) * scale);
        return Math.max(6, Math.min(SpellSupport.maxCharge(), scaled));
    }

    static String safeSpellId(AbstractSpell spell) {
        if (spell == null) {
            return "";
        }
        try {
            return spell.getSpellId();
        } catch (Throwable t) {
            return "";
        }
    }

    static void resetMagic(io.redspace.ironsspellbooks.api.magic.MagicData data) {
        try {
            data.resetCastingState();
            data.resetAdditionalCastData();
        } catch (Throwable ignored) {
            // 状态复位失败也不能让 tick 抛出去
        }
    }

    static void addFromContainer(List<SpellData> out, ItemStack stack) {
        if (stack == null || stack.isEmpty() || !ISpellContainer.isSpellContainer(stack)) {
            return;
        }
        ISpellContainer container = ISpellContainer.get(stack);
        if (container == null || container.isEmpty()) {
            return;
        }
        for (SpellSlot slot : container.getActiveSpells()) {
            if (slot == null) {
                continue;
            }
            SpellData data = slot.spellData();
            if (data != null && data.getSpell() != null) {
                out.add(data);
            }
        }
    }

    /**
     * 调用一次 {@code onCast}，并把这次调用期间新生成的投射物捕获到法杖尖端。
     * 没有法杖（旧玩法兼容）时退回女仆眼睛位置，不做尖端偏移。
     */
    static void cast(EntityMaid maid, AbstractSpell spell, int level,
                     io.redspace.ironsspellbooks.api.magic.MagicData data,
                     LivingEntity target) {
        Vec3 aimPoint = StaffPodPose.aimPoint(maid, target);
        Vec3 origin = StaffAttributes.staffStack(maid).isEmpty()
                ? maid.getEyePosition()
                : StaffPodPose.tip(maid, aimPoint);
        StaffProjectileRedirector.begin(maid, origin, aimPoint);
        try {
            spell.onCast(maid.level(), level, maid, CastSource.MOB, data);
        } finally {
            StaffProjectileRedirector.end();
        }
    }
}