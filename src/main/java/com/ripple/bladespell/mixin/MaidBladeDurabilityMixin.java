/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.task.TaskBladeSpell;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Consumer;

/**
 * 剑咒女仆的拔刀剑耐久从源头拦截。
 *
 * <p>{@code maidBladeDurability=false}（默认）时，拔刀剑的耐久扣除全部经过
 * {@link ItemSlashBlade#damageItem(ItemStack, int, LivingEntity, Consumer)}。
 * 之前只在 {@code BladeDriver.swing} 里包临时 Unbreakable，只能覆盖直接挥刀那一刀；
 * 2.1.3 起 dual_* 状态 tickAction 生成的延迟刀光在实体 tick 阶段才命中，
 * 走的是副手上下文，绕开了那层包裹，于是副手刀开始掉耐久。
 *
 * <p>这里在 Forge 的耐久入口直接返回 0：剑咒任务女仆用刀时，主手直击 / 副手刀光 / SA
 * 所有路径都不会改动刀耐久。{@code maidBladeDurability=true} 时保持原版扣耐久。
 *
 * <p>方法名 {@code damageItem} 是 Forge 补丁方法，SRG/官方映射下都不改名；目标类为模组类，
 * 所以用 {@code remap = false} 并写出完整描述符，避免与其它重载混淆。
 */
@Mixin(value = ItemSlashBlade.class, remap = false)
public abstract class MaidBladeDurabilityMixin {

    @Inject(
            method = "damageItem(Lnet/minecraft/world/item/ItemStack;ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)I",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void bladespell$protectMaidBladeDurability(
            ItemStack stack, int amount, LivingEntity entity, Consumer<LivingEntity> onBroken,
            CallbackInfoReturnable<Integer> cir) {
        if (Config.MAID_BLADE_DURABILITY.get() || !(entity instanceof EntityMaid maid)) {
            return;
        }
        if (!TaskBladeSpell.isBladeSpellTask(maid)) {
            return;
        }
        cir.setReturnValue(0);
    }
}