/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.combat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.task.BladeTargeting;
import com.ripple.bladespell.task.TaskBladeSpell;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 排查用：每 100 tick 打一次女仆的战斗状态。
 * 只在 debug=true 且任务为剑咒时输出，发布前可删。
 */
public final class MaidDebugHandler {

    private MaidDebugHandler() {
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!Config.DEBUG.get()) {
            return;
        }
        if (!(event.getEntity() instanceof EntityMaid maid)) {
            return;
        }
        // 只在服务端诊断：客户端也会收到 LivingTickEvent，不拦就会每条日志打两遍
        if (maid.level().isClientSide) {
            return;
        }
        if (!TaskBladeSpell.isBladeSpellTask(maid)) {
            return;
        }
        if (maid.tickCount % 100 != 0) {
            return;
        }
        Brain<EntityMaid> brain = maid.getBrain();
        LivingEntity target = maid.getTarget();
        String memTarget = brain.getMemory(MemoryModuleType.ATTACK_TARGET)
                .map(e -> Integer.toString(e.getId()))
                .orElse("none");
        boolean visible = brain.getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES).isPresent();
        StringBuilder near = new StringBuilder();
        int count = 0;
        for (LivingEntity e : maid.level().getEntitiesOfClass(LivingEntity.class,
                maid.getBoundingBox().inflate(24.0D), e -> e != maid && e.isAlive())) {
            if (count++ >= 6) {
                break;
            }
            near.append(e.getType()).append('#').append(e.getId())
                    .append(" d=").append(String.format("%.1f", Math.sqrt(maid.distanceToSqr(e))))
                    .append(" enemy=").append(e instanceof Enemy)
                    .append(" can=").append(maid.canAttack(e))
                    .append(" valid=").append(BladeTargeting.isValid(maid, e)).append("; ");
        }
        BladeSpellMod.LOGGER.info("[剑咒] 诊断：id={} work={} target={} memTarget={} visibleMem={} blade={} near=[{}]",
                maid.getId(), brain.isActive(Activity.WORK),
                target == null ? "none" : target.getId(), memTarget, visible,
                BladeDriver.isBlade(maid.getMainHandItem()), near);
    }
}