/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.mixin.compat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.task.TaskBladeSpell;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 同装避让：拔刀之招（2.2.1）的 {@code GeoLayerMaidDualBladeRenderer.shouldOwnRendering(EntityMaid)}
 * 只看「双持 + 双手都是拔刀剑」，不看女仆的任务 —— 于是它也会把剑咒任务的女仆收走，
 * 两家的渲染层（外加它那套 hold/swing 动画 mixin）同时生效，同一把刀画两遍。
 *
 * <p>这里对「任务是剑咒」的女仆返回 false，让它整层（以及它自己的动画 mixin）让位。
 * 只由 tlm_bladespell_compat.mixins.json 引用，且插件确认 tlmdangdang 已加载才应用，
 * 所以本类用 targets 字符串 + remap=false，不依赖对方的编译期类型。
 */
@Mixin(targets = "com.tlmdangdang.client.GeoLayerMaidDualBladeRenderer", remap = false)
public abstract class DangdangRenderYieldMixin {

    @Inject(
            method = "shouldOwnRendering(Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void bladespell$yieldForBladeSpellTask(EntityMaid maid, CallbackInfoReturnable<Boolean> cir) {
        if (maid == null) {
            return;
        }
        if (TaskBladeSpell.isBladeSpellTask(maid)) {
            cir.setReturnValue(Boolean.FALSE);
        }
    }
}