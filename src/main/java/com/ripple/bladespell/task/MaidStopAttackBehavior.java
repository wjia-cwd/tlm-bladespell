/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.task;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.combat.BladeDriver;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

/**
 * 脱战：只按剑咒自己的规则清目标。
 *
 * 原版 StopAttackingIfTargetInvalid 内部还会额外判一次 mob.canAttack(target)，
 * 中立生物刚被强制索敌选上时可能立刻被它清掉，表现为「日志有索敌但女仆不动」。
 * 这里完全接管，判定与索敌、追击、出刀共用 BladeTargeting.isValid。
 */
public class MaidStopAttackBehavior extends Behavior<EntityMaid> {

    public MaidStopAttackBehavior() {
        super(Map.of(), 1, 1);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        LivingEntity target = maid.getTarget();
        if (target == null) {
            return false;
        }
        if (!BladeDriver.isBlade(maid.getMainHandItem())) {
            return true;
        }
        if (!BladeTargeting.isValid(maid, target)) {
            return true;
        }
        return outOfLeash(maid, target);
    }

    @Override
    protected void start(ServerLevel level, EntityMaid maid, long gameTime) {
        LivingEntity target = maid.getTarget();
        if (Config.DEBUG.get() && target != null) {
            BladeSpellMod.LOGGER.info("[剑咒] 脱战：女仆={} 目标={} 原因={}",
                    maid.getId(), target.getId(),
                    !BladeDriver.isBlade(maid.getMainHandItem()) ? "主手不是拔刀剑"
                            : !BladeTargeting.isValid(maid, target) ? "目标不再合法" : "超出活动范围");
        }
        maid.setTarget(null);
        maid.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        maid.getNavigation().stop();
    }

    /**
     * 家园模式下不允许跑出工作范围太远；跟随模式下不额外限制，
     * 避免把刚锁定的远距离目标立刻清掉。
     */
    private boolean outOfLeash(EntityMaid maid, LivingEntity target) {
        if (!maid.isHomeModeEnable()) {
            return false;
        }
        Vec3 home = Vec3.atCenterOf(maid.getRestrictCenter());
        return !target.position().closerThan(home, 32.0D);
    }
}