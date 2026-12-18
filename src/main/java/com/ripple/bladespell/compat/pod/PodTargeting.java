/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.pod;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.task.BladeTargeting;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;

/**
 * 非铁魔法 Pod（枪械 / 弓弩）共享的索敌规则，和法杖 Pod 的 {@code StaffPodCaster#resolveTarget} 保持一致：
 * 优先女仆已有近战目标（须合法且在 Pod 射程内），否则独立找最近目标，并在女仆无目标时顺手设为目标。
 */
public final class PodTargeting {

    private PodTargeting() {
    }

    public static LivingEntity resolveTarget(EntityMaid maid) {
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
        if (maid.getTarget() == null) {
            maid.setTarget(nearest);
            maid.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, nearest);
        }
        return nearest;
    }

    public static boolean validTarget(EntityMaid maid, LivingEntity target) {
        if (target == null || !target.isAlive() || target.isRemoved() || target == maid) {
            return false;
        }
        double range = Config.POD_RANGE.get();
        return BladeTargeting.isValid(maid, target)
                && maid.distanceToSqr(target) <= range * range;
    }
}