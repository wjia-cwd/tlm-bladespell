/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.spell;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.compat.pod.PodCompat;
import com.ripple.bladespell.task.TaskBladeSpell;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 法术层的每 tick 钩子。
 *
 * 为什么和 {@code MaidComboTicker} 分成两个类：两者的触发条件不同（法术在没目标时也要跑），
 * 生命周期也不同（连段只在挥刀期间有意义）。合成一个类会让"没目标时提前 return"的条件互相污染。
 */
public final class MaidSpellTicker {

    private MaidSpellTicker() {
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof EntityMaid maid)) {
            return;
        }
        if (maid.level().isClientSide) {
            return;
        }
        if (!TaskBladeSpell.isBladeSpellTask(maid)) {
            // 切走任务时把仍在跑的 Pod 收起：否则客户端悬浮武器和法杖属性会一直残留
            PodCompat.deactivate(maid);
            return;
        }
        SpellSupport.tick(maid);
    }
}