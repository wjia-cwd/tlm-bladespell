/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.client;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.BladeSpellMod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 客户端侧的清理钩子。
 *
 * <p>和 {@code combat.MaidLifecycleHandler} 分开：那边是公共侧，只能引用两个阵营都有的类；
 * 渲染层 {@link GeoLayerMaidBladeRenderer} 在 {@code client} 包里、引用了 TLM 的 Gecko 客户端类，
 * 公共侧一旦直接引用它，专用服务端加载时就会 NoClassDefFoundError。
 * {@code @Mod.EventBusSubscriber(value = Dist.CLIENT)} 在专用服务端不会被加载。
 */
@Mod.EventBusSubscriber(modid = BladeSpellMod.MOD_ID, value = Dist.CLIENT)
public final class ClientLifecycle {

    private ClientLifecycle() {
    }

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof EntityMaid maid) {
            GeoLayerMaidBladeRenderer.forget(maid);
            StaffPodClientState.forget(maid.getId());
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        GeoLayerMaidBladeRenderer.clear();
        StaffPodClientState.clear();
    }
}