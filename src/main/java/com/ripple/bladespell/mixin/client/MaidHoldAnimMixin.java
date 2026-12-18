/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.mixin.client;

import com.github.tartaricacid.touhoulittlemaid.api.entity.IMaid;
import com.github.tartaricacid.touhoulittlemaid.client.animation.gecko.AnimationManager;
import com.github.tartaricacid.touhoulittlemaid.client.entity.GeckoMaidEntity;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.core.PlayState;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.core.event.predicate.AnimationEvent;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.client.GeoLayerMaidBladeRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 刀身接管期间停用对应那只手的 TLM「持物姿势」动画控制器。
 *
 * <p>根因：TLM 的 predicateMainhandHold 每帧都调 {@code playAnimation(...)} 重播 hold_mainhand，
 * 动画被反复从头开始，手臂就在起始帧和抬刀帧之间来回跳 —— 这是待机手臂抽搐的来源。
 * 我们的刀身轨迹已经由 VMD 增量单独驱动，不需要这套持物姿势，直接 STOP。
 *
 * <p>2.2.0 起按手分别判断：单持且副手拿普通物品时，副手的 hold_offhand 保留给 TLM 原生持物层。
 */
@Mixin(value = AnimationManager.class, remap = false)
public abstract class MaidHoldAnimMixin {

    @Inject(method = "predicateMainhandHold", at = @At("HEAD"), cancellable = true, remap = false)
    private void bladespell$skipMainhandHold(AnimationEvent<GeckoMaidEntity<?>> event,
                                             CallbackInfoReturnable<PlayState> cir) {
        if (ownsMainhand(event)) {
            cir.setReturnValue(PlayState.STOP);
        }
    }

    @Inject(method = "predicateOffhandHold", at = @At("HEAD"), cancellable = true, remap = false)
    private void bladespell$skipOffhandHold(AnimationEvent<GeckoMaidEntity<?>> event,
                                            CallbackInfoReturnable<PlayState> cir) {
        if (ownsOffhand(event)) {
            cir.setReturnValue(PlayState.STOP);
        }
    }

    private static boolean ownsMainhand(AnimationEvent<GeckoMaidEntity<?>> event) {
        return baseOwns(event)
                && GeoLayerMaidBladeRenderer.ownsMainhandBlade(maid(event));
    }

    private static boolean ownsOffhand(AnimationEvent<GeckoMaidEntity<?>> event) {
        return baseOwns(event)
                && GeoLayerMaidBladeRenderer.ownsOffhandBlade(maid(event));
    }

    private static boolean baseOwns(AnimationEvent<GeckoMaidEntity<?>> event) {
        return Config.STABILIZE_ARM.get() && maid(event) != null;
    }

    private static EntityMaid maid(AnimationEvent<GeckoMaidEntity<?>> event) {
        IMaid maid = event.getAnimatableEntity().getMaid();
        return maid != null && maid.asEntity() instanceof EntityMaid entity ? entity : null;
    }
}