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
import com.ripple.bladespell.combat.BladeDriver;
import com.ripple.bladespell.spell.SpellSupport;
import mods.flammpfeil.slashblade.capability.slashblade.CapabilitySlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;

/**
 * 魂灯护符（生存 1）：致命伤害时免死一次。
 *
 * <p>触发优先扣主手刀当前 30 耀魂；不够则扣 60 咒力；两者都不够则不触发。
 * 触发后回复 30% 最大生命、清除燃烧/中毒并给 3 秒抗性提升 I，冷却 120 秒。
 * 冷却时间戳存在物品 NBT（{@code getGameTime()}），不占全局状态。
 */
public final class SoulLanternCharmBauble implements IMaidBauble {

    private static final long COOLDOWN_TICKS = 2400L; // 120s
    private static final long CLOCK_RESET_WINDOW = 1200L;
    private static final int SOUL_COST = 30;
    private static final int CHARGE_COST = 60;
    private static final float HEAL_RATIO = 0.30F;
    private static final int RESIST_TICKS = 60; // 3s

    private static final String TAG_READY_AT = "tlm_bladespell:lantern_ready_at";

    @Override
    public boolean onDeath(EntityMaid maid, ItemStack baubleItem, DamageSource source) {
        if (maid == null || maid.level().isClientSide) {
            return false;
        }
        // /kill 或虚空等无视无敌的伤害不救，避免把“必定死亡”变成可规避
        if (source != null && source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }

        long now = maid.level().getGameTime();
        CompoundTag tag = baubleItem.getOrCreateTag();
        long readyAt = normalizeTimestamp(tag.getLong(TAG_READY_AT), now);
        if (now < readyAt) {
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] 魂灯护符冷却中：女仆={} 剩余={}t",
                        maid.getId(), readyAt - now);
            }
            return false;
        }

        boolean paidBySoul = tryPayWithSoul(maid);
        if (!paidBySoul && !SpellSupport.trySpend(maid, CHARGE_COST)) {
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] 魂灯护符未触发：耀魂/咒力都不足 女仆={} 咒力={}",
                        maid.getId(), SpellSupport.chargeOf(maid));
            }
            return false;
        }

        tag.putLong(TAG_READY_AT, now + COOLDOWN_TICKS);
        float maxHealth = maid.getMaxHealth();
        maid.setHealth(Math.min(maxHealth, maid.getHealth() + maxHealth * HEAL_RATIO));
        maid.clearFire();
        maid.removeEffect(MobEffects.POISON);
        maid.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, RESIST_TICKS, 0));

        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 魂灯护符免死触发：女仆={} 支付={} 回复={} 生命={}/{}",
                    maid.getId(), paidBySoul ? "耀魂-" + SOUL_COST : "咒力-" + CHARGE_COST,
                    String.format("%.2f", maxHealth * HEAL_RATIO),
                    String.format("%.1f", maid.getHealth()), String.format("%.1f", maxHealth));
        }
        return true;
    }

    private static boolean tryPayWithSoul(EntityMaid maid) {
        ItemStack blade = maid.getMainHandItem();
        if (!BladeDriver.isBlade(blade)) {
            return false;
        }
        ISlashBladeState state = blade.getCapability(CapabilitySlashBlade.BLADESTATE)
                .resolve().orElse(null);
        if (state == null || state.getProudSoulCount() < SOUL_COST) {
            return false;
        }
        state.setProudSoulCount(state.getProudSoulCount() - SOUL_COST);
        BladeDriver.writeStateToTag(blade, state);
        BladeDriver.syncMainHand(maid);
        return true;
    }

    /** 存档/回档后游戏时间可能跳变，过期窗口过大时视为冷却已过。 */
    private static long normalizeTimestamp(long readyAt, long now) {
        if (readyAt <= 0L) {
            return 0L;
        }
        if (readyAt - now > COOLDOWN_TICKS + CLOCK_RESET_WINDOW) {
            return 0L;
        }
        return readyAt;
    }
}