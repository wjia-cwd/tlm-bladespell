/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.curios;

import com.ripple.bladespell.item.ModItems;
import com.ripple.bladespell.item.bauble.BladeSpellBaubleEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/**
 * 真正引用 Curios 的玩家饰品注册，由 {@link CuriosCompat#registerPlayerBaubles()} 在确认
 * Curios 在场后、且物品已注册完成的阶段调用。
 *
 * <p>玩家通过本模组数据包新增的 {@code bladespell_bauble} 槽（2 格）佩戴两件勾玉；
 * 女仆仍通过 TLM 原生饰品栏的 {@code IMaidBauble} 适配器佩戴，两边调用同一套效果结算。
 */
final class CuriosPlayerBaubles {

    private CuriosPlayerBaubles() {
    }

    static void register() {
        CuriosApi.registerCurio(ModItems.BLADECHANT_MAGATAMA.get(),
                new EffectCurio(EffectCurio.Kind.BLADE_TO_SPELL));
        CuriosApi.registerCurio(ModItems.SPELLBLADE_MAGATAMA.get(),
                new EffectCurio(EffectCurio.Kind.SPELL_TO_BLADE));
    }

    private static final class EffectCurio implements ICurioItem {

        private enum Kind {
            BLADE_TO_SPELL,
            SPELL_TO_BLADE
        }

        private final Kind kind;

        private EffectCurio(Kind kind) {
            this.kind = kind;
        }

        @Override
        public void onEquip(SlotContext slotContext, ItemStack prevStack, ItemStack stack) {
            LivingEntity wearer = slotContext.entity();
            if (wearer == null) {
                return;
            }
            update(wearer, true);
        }

        @Override
        public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack) {
            LivingEntity wearer = slotContext.entity();
            if (wearer == null) {
                return;
            }
            if (kind == Kind.BLADE_TO_SPELL) {
                BladeSpellBaubleEffects.removeBladeToSpell(wearer);
            } else {
                BladeSpellBaubleEffects.removeSpellToBlade(wearer);
            }
        }

        @Override
        public void curioTick(SlotContext slotContext, ItemStack stack) {
            LivingEntity wearer = slotContext.entity();
            if (wearer == null || wearer.level().isClientSide
                    || wearer.tickCount % 10 != 0) {
                return;
            }
            update(wearer, false);
        }

        private void update(LivingEntity wearer, boolean force) {
            if (kind == Kind.BLADE_TO_SPELL) {
                BladeSpellBaubleEffects.updateBladeToSpell(wearer, force);
            } else {
                BladeSpellBaubleEffects.updateSpellToBlade(wearer, force);
            }
        }
    }
}