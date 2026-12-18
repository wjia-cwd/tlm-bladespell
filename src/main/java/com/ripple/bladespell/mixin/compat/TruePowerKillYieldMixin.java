/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.mixin.compat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.task.TaskBladeSpell;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 同装避让：True POWER of Maid（1.2.3）的 {@code MaidKillEntityHandler.onLivingDeathEvent}
 * 对「任意」持刀女仆击杀都会加 ProudSoul（还会在杀死他人宠物时改索敌）。
 * 剑咒任务女仆的击杀由我们的 {@code MaidSoulHandler} 结算，这里整段跳过防止魂翻倍。
 */
@Mixin(targets = "net.mrqx.slashblade.maidpower.event.MaidKillEntityHandler", remap = false)
public abstract class TruePowerKillYieldMixin {

    @Inject(
            method = "onLivingDeathEvent(Lnet/minecraftforge/event/entity/living/LivingDeathEvent;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void bladespell$yieldKillBonusForBladeSpellTask(LivingDeathEvent event, CallbackInfo ci) {
        if (event == null) {
            return;
        }
        Entity attacker = event.getSource() == null ? null : event.getSource().getEntity();
        if (!(attacker instanceof EntityMaid maid)) {
            return;
        }
        if (TaskBladeSpell.isBladeSpellTask(maid)) {
            ci.cancel();
        }
    }
}