/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.client;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;

/**
 * 只在客户端加载：重置女仆的挥手字段，让 TLM 的 predicateSwing 播 swing_hand。
 */
public final class ClientSwing {

    private ClientSwing() {
    }

    public static void apply(int entityId, boolean offhand) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        Entity entity = minecraft.level.getEntity(entityId);
        if (entity instanceof EntityMaid maid) {
            maid.swingTime = -1;
            maid.swingingArm = offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            maid.swinging = true;
        }
    }
}