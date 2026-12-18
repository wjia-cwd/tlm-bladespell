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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;

import java.util.Map;

/**
 * 不依赖 TLM 的 StartAttacking / NEAREST_VISIBLE 记忆，直接扫附近可攻击目标并写 ATTACK_TARGET。
 * 目标合法性统一走 maid.canAttack，保留 TLM 的「玩家攻击 / 玩家被攻击 / 女仆被攻击」强制索敌。
 */
public class MaidTargetBehavior extends Behavior<EntityMaid> {

    public MaidTargetBehavior() {
        super(Map.of(), 1, 1);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        if (!BladeDriver.isBlade(maid.getMainHandItem())) {
            return false;
        }
        double range = BladeTargeting.searchRange(maid);
        LivingEntity current = maid.getTarget();
        LivingEntity forced = BladeTargeting.findForcedTarget(maid, range);

        // 玩家正在打的目标 / 正在打玩家或女仆的目标，优先级高于当前目标。
        // 这一段每 tick 都检查，避免玩家已经动手、女仆还要等 20 tick 才反应。
        if (forced instanceof Mob forcedMob && forced != current) {
            maid.setTarget(forcedMob);
            maid.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, forcedMob);
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] 强制索敌：女仆={} 目标={} 距离={} 攻击距离={}",
                        maid.getId(), forcedMob.getId(),
                        String.format("%.1f", Math.sqrt(maid.distanceToSqr(forcedMob))),
                        String.format("%.2f", BladeDriver.attackReach(maid)));
            }
            return true;
        }

        if (maid.tickCount % 20 != 0) {
            return false;
        }
        boolean currentValid = current != null
                && BladeTargeting.isValid(maid, current)
                && maid.distanceToSqr(current) <= range * range;

        // 只要当前目标还合法且在搜索范围内，就一直咬着它，不因为旁边出现更近的怪而改目标。
        // 之前「每 20 tick 选最近」会让女仆在 18~31 格的几只史莱姆之间反复换目标，
        // 路径永远走不完，看起来就是站着不动、不攻击。
        if (currentValid) {
            maid.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, current);
            return false;
        }

        Mob nearest = BladeTargeting.findNearest(maid, range);
        if (nearest == null) {
            return false;
        }

        maid.setTarget(nearest);
        maid.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, nearest);
        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 直接索敌：女仆={} 目标={} 距离={} 攻击距离={}",
                    maid.getId(), nearest.getId(),
                    String.format("%.1f", Math.sqrt(maid.distanceToSqr(nearest))),
                    String.format("%.2f", BladeDriver.attackReach(maid)));
        }
        return true;
    }

    @Override
    protected void start(ServerLevel level, EntityMaid maid, long gameTime) {
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid maid, long gameTime) {
    }

    @Override
    protected boolean canStillUse(ServerLevel level, EntityMaid maid, long gameTime) {
        return false;
    }
}