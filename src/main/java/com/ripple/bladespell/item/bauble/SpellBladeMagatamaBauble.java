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
 * 咒刃勾玉：女仆饰品栏适配器。
 * 把女仆当前铁魔法法强 / 吟唱速度 / 冷却缩减按比例转化为拔刀剑伤害倍率。
 */
public final class SpellBladeMagatamaBauble implements IMaidBauble {

    @Override
    public void onPutOn(EntityMaid maid, ItemStack baubleItem) {
        BladeSpellBaubleEffects.updateSpellToBlade(maid, true);
    }

    @Override
    public void onTakeOff(EntityMaid maid, ItemStack baubleItem) {
        BladeSpellBaubleEffects.removeSpellToBlade(maid);
    }

    @Override
    public void onTick(EntityMaid maid, ItemStack baubleItem) {
        if (maid == null || maid.level().isClientSide || maid.isDeadOrDying()) {
            return;
        }
        if (maid.tickCount % 10 == 0) {
            BladeSpellBaubleEffects.updateSpellToBlade(maid, false);
        }
    }

    @Override
    public boolean onDeath(EntityMaid maid, ItemStack baubleItem, DamageSource source) {
        BladeSpellBaubleEffects.removeSpellToBlade(maid);
        return false;
    }
}