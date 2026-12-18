/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.item.bauble;

import com.github.tartaricacid.touhoulittlemaid.api.bauble.IMaidBauble;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;

/**
 * 刃咏勾玉：女仆饰品栏适配器。
 * 把女仆手持拔刀剑的属性实时转化为铁魔法法强 / 吟唱速度 / 冷却缩减。
 */
public final class BladeChantMagatamaBauble implements IMaidBauble {

    @Override
    public void onPutOn(EntityMaid maid, ItemStack baubleItem) {
        BladeSpellBaubleEffects.updateBladeToSpell(maid, true);
    }

    @Override
    public void onTakeOff(EntityMaid maid, ItemStack baubleItem) {
        BladeSpellBaubleEffects.removeBladeToSpell(maid);
    }

    @Override
    public void onTick(EntityMaid maid, ItemStack baubleItem) {
        if (maid == null || maid.level().isClientSide || maid.isDeadOrDying()) {
            return;
        }
        if (maid.tickCount % 10 == 0) {
            BladeSpellBaubleEffects.updateBladeToSpell(maid, false);
        }
    }

    @Override
    public boolean onDeath(EntityMaid maid, ItemStack baubleItem, DamageSource source) {
        BladeSpellBaubleEffects.removeBladeToSpell(maid);
        return false;
    }
}