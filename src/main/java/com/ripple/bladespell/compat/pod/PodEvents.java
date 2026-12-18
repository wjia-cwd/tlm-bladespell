/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.pod;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 全环境 Pod 事件：玩家开始追踪女仆时补发当前 Pod 状态（按铁魔法/枪械/弓弩调度）。
 * 不引用铁魔法或 TaCZ 类型，始终注册。
 */
public final class PodEvents {

    private PodEvents() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.register(PodEvents.class);
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof EntityMaid maid
                && event.getEntity() instanceof ServerPlayer player) {
            PodCompat.syncToPlayer(player, maid);
        }
    }
}