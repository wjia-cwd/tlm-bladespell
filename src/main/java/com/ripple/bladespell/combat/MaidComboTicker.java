/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.combat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.task.TaskBladeSpell;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 女仆不是 Player，ItemSlashBlade 的 inventoryTick 不会替她推进 ComboState。
 * A1/A2 的 clickAction 是即时刀光，但 C/A3/SA 的伤害在 tickAction 里，
 * 不补这个 ticker 就会出现「状态显示连段/SA，实际没有刀光也没有伤害」。
 */
public final class MaidComboTicker {

    private MaidComboTicker() {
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
            return;
        }
        if (!BladeDriver.isBlade(maid.getMainHandItem())) {
            return;
        }
        BladeDriver.tickCombo(maid);
    }
}