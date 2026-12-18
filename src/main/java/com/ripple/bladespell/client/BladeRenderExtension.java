/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.client;

import com.github.tartaricacid.touhoulittlemaid.api.ILittleMaid;
import com.github.tartaricacid.touhoulittlemaid.api.LittleMaidExtension;
import com.github.tartaricacid.touhoulittlemaid.client.renderer.entity.GeckoEntityMaidRenderer;
import com.ripple.bladespell.BladeSpellMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 把单持 / 双持刀身渲染层挂到车万女仆的 Gecko 渲染器上。
 *
 * <p>只在客户端被调用（{@code addAdditionGeckoMaidLayer} 本身带 {@code @OnlyIn(CLIENT)}）。
 * 类里没有任何客户端静态字段，服务端扫到这个扩展也不会触发客户端类加载。
 */
@LittleMaidExtension
public class BladeRenderExtension implements ILittleMaid {

    /** TLM 会给不同模型类型的渲染器各挂一次层，日志只打一遍免得看着像装了两次。 */
    private static final java.util.concurrent.atomic.AtomicBoolean LAYER_LOGGED =
            new java.util.concurrent.atomic.AtomicBoolean();

    @Override
    @OnlyIn(Dist.CLIENT)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void addAdditionGeckoMaidLayer(GeckoEntityMaidRenderer<? extends Mob> renderer,
                                         EntityRendererProvider.Context context) {
        // 这里的 <? extends Mob> 通配符没法直接实例化带 T 的层，用裸类型绕过（TLM 内部也是这么转的）
        renderer.addGeoLayerRenderer(new GeoLayerMaidBladeRenderer(renderer));
        renderer.addGeoLayerRenderer(new GeoLayerMaidStaffPodRenderer(renderer));
        if (LAYER_LOGGED.compareAndSet(false, true)) {
            BladeSpellMod.LOGGER.info("[tlm_bladespell] 刀身与法杖 Pod 渲染层已挂载（单持 VMD / 双持双刀 / 法杖悬浮）");
        }
    }
}