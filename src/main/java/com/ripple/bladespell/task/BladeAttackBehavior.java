/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.task;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.combat.BladeDriver;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;

import java.util.Map;

/**
 * 每 attackInterval tick 打一刀。行为只负责节奏，具体结算在 BladeDriver。
 * 索敌交给 MaidTargetBehavior，这里不再重复扫一遍附近实体。
 */
public class BladeAttackBehavior extends Behavior<EntityMaid> {

    public BladeAttackBehavior() {
        super(Map.<MemoryModuleType<?>, MemoryStatus>of(
                MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_PRESENT));
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        return canStrike(maid);
    }

    @Override
    protected boolean canStillUse(ServerLevel level, EntityMaid maid, long gameTime) {
        return canStrike(maid);
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid maid, long gameTime) {
        if (BladeDriver.canAttackNow(maid) && canStrike(maid)) {
            BladeDriver.performAttack(maid);
        }
    }

    private boolean canStrike(EntityMaid maid) {
        LivingEntity target = maid.getTarget();
        return target != null
                && BladeTargeting.isValid(maid, target)
                && BladeDriver.isBlade(maid.getMainHandItem())
                && BladeDriver.isInAttackRange(maid, target);
    }
}