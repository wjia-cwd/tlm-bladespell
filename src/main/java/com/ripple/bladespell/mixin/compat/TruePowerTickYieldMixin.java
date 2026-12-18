/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.mixin.compat;

import com.github.tartaricacid.touhoulittlemaid.api.event.MaidTickEvent;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.task.TaskBladeSpell;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 同装避让：True POWER of Maid（1.2.3）的 {@code MaidTickHandler.onMaidTickEvent} 对「任意」
 * 主手带 BLADESTATE 的女仆都会跑一整套流程（其中每 tick 的 {@code ItemStack.inventoryTick}
 * 会重复触发 {@code ComboState.tickAction}，还有专属于它自己任务的血量/经验/连段索敌/闪避逻辑）。
 * 对「任务是剑咒」的女仆整段跳过，让它只服务自己的任务。
 */
@Mixin(targets = "net.mrqx.slashblade.maidpower.event.MaidTickHandler", remap = false)
public abstract class TruePowerTickYieldMixin {

    @Inject(
            method = "onMaidTickEvent(Lcom/github/tartaricacid/touhoulittlemaid/api/event/MaidTickEvent;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void bladespell$yieldForBladeSpellTask(MaidTickEvent event, CallbackInfo ci) {
        EntityMaid maid = event == null ? null : event.getMaid();
        if (maid == null) {
            return;
        }
        if (TaskBladeSpell.isBladeSpellTask(maid)) {
            ci.cancel();
        }
    }
}