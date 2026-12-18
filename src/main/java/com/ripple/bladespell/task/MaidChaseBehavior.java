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
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;

import java.util.Map;

/**
 * 追击：直接把导航开向攻击目标。
 *
 * 为什么不用原版 SetWalkTargetFromAttackTargetIfTargetOutOfReach：
 * 1. 它要求 WALK_TARGET 处于 absent，而 TLM 的 MaidFollowOwnerTask 在核心活动里
 *    以更高优先级（3）不断把 WALK_TARGET 设成主人，导致这条行为几乎抢不到；
 * 2. 它内部写死 closerThan(target, 3.0)，和拔刀剑 4.5 格的实际攻击距离不一致。
 *
 * 结果就是日志里「目标一直在 18~31 格，女仆贴着主人不动」。
 * 这里改成在 work 活动里每 tick 直接下导航指令，并清掉指向主人的 WALK_TARGET。
 */
public class MaidChaseBehavior extends Behavior<EntityMaid> {

    public MaidChaseBehavior() {
        super(Map.of(), 1, 1);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        LivingEntity target = maid.getTarget();
        if (target == null || !BladeTargeting.isValid(maid, target)) {
            return false;
        }
        if (!BladeDriver.isBlade(maid.getMainHandItem())) {
            return false;
        }
        return !BladeDriver.isInAttackRange(maid, target);
    }

    @Override
    protected void start(ServerLevel level, EntityMaid maid, long gameTime) {
        LivingEntity target = maid.getTarget();
        if (target == null) {
            return;
        }

        // 主人方向的行走记忆会让 MoveToTargetSink 把路径改回主人，这里先清掉。
        maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        maid.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));
        maid.getLookControl().setLookAt(target, 30.0F, 30.0F);

        // 每 5 tick 或路径已结束时重新寻路，避免每 tick 重算路径。
        if (maid.getNavigation().isDone() || maid.tickCount % 5 == 0) {
            boolean ok = maid.getNavigation().moveTo(target, Config.CHASE_SPEED.get());
            if (Config.DEBUG.get() && maid.tickCount % 20 == 0) {
                BladeSpellMod.LOGGER.info("[剑咒] 追击：女仆={} 目标={} 距离={} 寻路={}",
                        maid.getId(), target.getId(),
                        String.format("%.1f", Math.sqrt(maid.distanceToSqr(target))), ok);
            }
        }
    }
}