/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.mixin.compat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.task.TaskBladeSpell;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 同装避让：True POWER of Maid（1.2.3）的 {@code MaidGuardHandler.onLivingAttackEvent}
 * 对「任意」主手持刀的女仆、每次被攻击都调用 {@code trickToTarget}：
 * {@code maid.refreshBrain(level)}（重建整个行为大脑，把正在执行的战斗行为停掉重来）+
 * {@code maid.setTarget(attacker)} + 可能触发瞬步。实测里它让剑咒女仆每挨一下打就重建一次战斗大脑
 * （0.9.1 日志 22:12:45–22:13:03 约每秒一次「构建战斗大脑」）。
 *
 * <p>剑咒任务女仆的受击索敌与反击由我们自己的 {@code MaidTargetBehavior} / {@code BladeAttackBehavior} 处理，
 * 这里对剑咒任务女仆整段跳过。
 */
@Mixin(targets = "net.mrqx.slashblade.maidpower.event.MaidGuardHandler", remap = false)
public abstract class TruePowerGuardYieldMixin {

    @Inject(
            method = "onLivingAttackEvent(Lnet/minecraftforge/event/entity/living/LivingAttackEvent;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void bladespell$yieldGuardForBladeSpellTask(LivingAttackEvent event, CallbackInfo ci) {
        if (event == null) {
            return;
        }
        Entity entity = event.getEntity();
        if (!(entity instanceof EntityMaid maid)) {
            return;
        }
        if (TaskBladeSpell.isBladeSpellTask(maid)) {
            ci.cancel();
        }
    }
}