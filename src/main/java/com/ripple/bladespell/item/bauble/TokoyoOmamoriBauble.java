/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.item.bauble;

import com.github.tartaricacid.touhoulittlemaid.api.bauble.IMaidBauble;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.Config;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import org.apache.commons.lang3.mutable.MutableFloat;

/**
 * 常世御守（生存 2）：常驻减伤 + 延迟回复 + 脱战自愈。
 *
 * <ul>
 *   <li>{@code onInjured}：每次受击伤害 ×0.75（常驻减伤 25%）；</li>
 *   <li>{@code onTick}：把减免伤害的 60% 在 40 tick 内分次回给女仆；</li>
 *   <li>{@code onTick}：8 秒未受击后，每 40 tick 回 1% 最大生命。</li>
 * </ul>
 */
public final class TokoyoOmamoriBauble implements IMaidBauble {

    /** 脱战判定（8 秒）。 */
    private static final long OUT_OF_COMBAT_TICKS = 160L;
    /** 脱战自愈间隔（2 秒）。 */
    private static final int REGEN_INTERVAL = 40;
    /** 延迟回复分次时长。 */
    private static final int HEAL_DURATION = 40;

    /** 常驻减伤 25%：伤害乘以 0.75。 */
    private static final float DAMAGE_MULTIPLIER = 0.75F;
    private static final float HEAL_FROM_REDUCED = 0.60F;
    private static final float REGEN_RATIO = 0.01F;

    private static final String TAG_LAST_HURT = "tlm_bladespell:omamori_last_hurt";
    private static final String TAG_HEAL_POOL = "tlm_bladespell:omamori_heal_pool";
    private static final String TAG_HEAL_TICKS = "tlm_bladespell:omamori_heal_ticks";

    @Override
    public void onPutOn(EntityMaid maid, ItemStack baubleItem) {
        if (maid == null || maid.level().isClientSide) {
            return;
        }
        CompoundTag tag = baubleItem.getOrCreateTag();
        tag.putLong(TAG_LAST_HURT, maid.level().getGameTime());
        tag.remove(TAG_HEAL_POOL);
        tag.remove(TAG_HEAL_TICKS);
    }

    @Override
    public void onTakeOff(EntityMaid maid, ItemStack baubleItem) {
        CompoundTag tag = baubleItem.getTag();
        if (tag != null) {
            tag.remove(TAG_HEAL_POOL);
            tag.remove(TAG_HEAL_TICKS);
            tag.remove(TAG_LAST_HURT);
        }
    }

    @Override
    public boolean onInjured(EntityMaid maid, ItemStack baubleItem, DamageSource source,
                             MutableFloat damage) {
        if (maid == null || maid.level().isClientSide || damage == null) {
            return false;
        }
        if (source != null && source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        long now = maid.level().getGameTime();
        CompoundTag tag = baubleItem.getOrCreateTag();
        tag.putLong(TAG_LAST_HURT, now);

        float incoming = damage.getValue();
        if (incoming <= 0.0F) {
            return false;
        }

        float reduced = incoming - incoming * DAMAGE_MULTIPLIER;
        damage.setValue(incoming * DAMAGE_MULTIPLIER);

        // 已有未回完的治疗池就并进去，重新排 40 tick 慢慢回
        float pool = Math.max(0.0F, tag.getFloat(TAG_HEAL_POOL))
                + reduced * HEAL_FROM_REDUCED;
        tag.putFloat(TAG_HEAL_POOL, pool);
        tag.putInt(TAG_HEAL_TICKS, HEAL_DURATION);

        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 常世御守常驻减伤：女仆={} 受伤={}→{} 待回复={}",
                    maid.getId(), String.format("%.2f", incoming),
                    String.format("%.2f", incoming * DAMAGE_MULTIPLIER),
                    String.format("%.2f", reduced * HEAL_FROM_REDUCED));
        }
        return false;
    }

    @Override
    public void onTick(EntityMaid maid, ItemStack baubleItem) {
        if (maid == null || maid.level().isClientSide || maid.isDeadOrDying()) {
            return;
        }
        long now = maid.level().getGameTime();
        CompoundTag tag = baubleItem.getOrCreateTag();
        if (!tag.contains(TAG_LAST_HURT)) {
            tag.putLong(TAG_LAST_HURT, now);
        }

        int healTicks = tag.getInt(TAG_HEAL_TICKS);
        if (healTicks > 0) {
            float pool = Math.max(0.0F, tag.getFloat(TAG_HEAL_POOL));
            float amount = pool / healTicks;
            if (amount > 0.0F && maid.isAlive() && maid.getHealth() < maid.getMaxHealth()) {
                maid.heal(amount);
            }
            float left = pool - amount;
            int ticksLeft = healTicks - 1;
            if (ticksLeft <= 0 || left <= 0.001F) {
                tag.remove(TAG_HEAL_POOL);
                tag.remove(TAG_HEAL_TICKS);
            } else {
                tag.putFloat(TAG_HEAL_POOL, left);
                tag.putInt(TAG_HEAL_TICKS, ticksLeft);
            }
            return;
        }

        if (now - tag.getLong(TAG_LAST_HURT) < OUT_OF_COMBAT_TICKS) {
            return;
        }
        if (maid.tickCount % REGEN_INTERVAL != 0 || !maid.isAlive()
                || maid.getHealth() >= maid.getMaxHealth()) {
            return;
        }
        float amount = maid.getMaxHealth() * REGEN_RATIO;
        maid.heal(amount);
        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 常世御守脱战回复：女仆={} +{} 生命={}/{}",
                    maid.getId(), String.format("%.2f", amount),
                    String.format("%.1f", maid.getHealth()),
                    String.format("%.1f", maid.getMaxHealth()));
        }
    }
}