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
import com.github.tartaricacid.touhoulittlemaid.geckolib3.core.builder.AnimationBuilder;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.core.builder.ILoopType;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.core.event.predicate.AnimationEvent;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.client.GeoLayerMaidBladeRenderer;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 刀身接管期间强制播通用挥手动画 {@code swing_hand}。
 *
 * <p>为什么不能靠 TLM 自己的 predicateSwing：它按 swingingArm 去查模型自带的
 * swing_mainhand / swing_offhand 条件动画，很多模型包根本没配副手那一套，
 * 于是副手挥刀时手臂完全不动。这里统一回退到几乎所有模型都有的 swing_hand。
 *
 * <p>手臂只负责「挥一下」这个通用动作，刀身的挥砍轨迹由刀身矩阵上的 VMD 增量负责。
 */
@Mixin(value = AnimationManager.class, remap = false)
public abstract class MaidSwingAnimMixin {

    @Inject(method = "predicateSwing", at = @At("HEAD"), cancellable = true, remap = false)
    private void bladespell$forceDefaultSwing(AnimationEvent<GeckoMaidEntity<?>> event,
                                              CallbackInfoReturnable<PlayState> cir) {
        if (!Config.STABILIZE_ARM.get()) {
            return;
        }
        IMaid maid = event.getAnimatableEntity().getMaid();
        if (maid == null || !(maid.asEntity() instanceof EntityMaid entity)) {
            return;
        }
        if (!GeoLayerMaidBladeRenderer.shouldOwnRendering(entity)) {
            return;
        }
        Mob mob = maid.asEntity();
        if (GeoLayerMaidBladeRenderer.isCombatActive(entity) && !mob.isUsingItem()) {
            event.getController().setAnimation(
                    new AnimationBuilder().addAnimation("swing_hand", ILoopType.EDefaultLoopTypes.PLAY_ONCE));
            cir.setReturnValue(PlayState.CONTINUE);
        }
    }
}