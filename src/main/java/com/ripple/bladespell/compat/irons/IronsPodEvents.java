/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.irons;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 铁魔法 Pod 的服务端事件：捕获施法时生成的投射物。
 * 只在 {@link IronsCompat#isLoaded()} 为真时由主模组注册，避免铁魔法缺席时加载相关类。
 * 玩家开始追踪女仆时的 Pod 状态补发已统一到 {@code PodEvents}。
 */
public final class IronsPodEvents {

    private IronsPodEvents() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.register(IronsPodEvents.class);
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        StaffProjectileRedirector.onEntityJoinLevel(event);
    }
}