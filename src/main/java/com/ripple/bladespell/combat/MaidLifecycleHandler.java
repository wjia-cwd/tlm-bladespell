/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.combat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.compat.pod.PodCompat;
import com.ripple.bladespell.spell.SpellSupport;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 女仆离开世界（死亡、被移除、区块卸载、退出存档）时清掉战斗状态。
 *
 * BladeDriver / SpellSupport 的状态按 UUID 存在静态表里，不清就会：
 * 1. 长期堆积，女仆越多泄漏越多；
 * 2. 换存档后同 UUID 的女仆带着上一个世界的排程，出现「怎么都不出刀/不放法术」。
 */
public final class MaidLifecycleHandler {

    private MaidLifecycleHandler() {
    }

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof EntityMaid maid) {
            BladeDriver.forget(maid);
            SpellSupport.forget(maid);
            PodCompat.forget(maid);
        }
    }
}