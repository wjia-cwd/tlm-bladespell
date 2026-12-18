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
import mods.flammpfeil.slashblade.capability.slashblade.CapabilitySlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.util.AttackManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 剑魂勾玉（伤害 1）：每命中 4 次追加一次拔刀剑原生刀光，并给当前主手刀 +3 耀魂。
 *
 * <p>计数、最近一次攻击时间、当前绑定的主手刀都放在饰品物品 NBT 里；
 * 脱战 60 tick（3 秒）或主手刀变化时计数清零（{@code onTick} 低频检查）。
 */
public final class BladeSoulMagatamaBauble implements IMaidBauble {

    private static final int HITS_TO_PROC = 4;
    private static final int EXTRA_SOUL = 3;
    private static final int IDLE_RESET_TICKS = 60;
    private static final float ROLL_BASE = -10.0F;
    private static final float ROLL_SPAN = 20.0F;
    private static final double COMBO_RATIO = 0.44D;

    private static final String TAG_HITS = "tlm_bladespell:bladesoul_hits";
    private static final String TAG_LAST_HIT = "tlm_bladespell:bladesoul_last_hit";
    private static final String TAG_BLADE_ID = "tlm_bladespell:bladesoul_blade_id";

    @Override
    public void onMeleeAttack(EntityMaid maid, ItemStack baubleItem, Entity target) {
        if (maid == null || maid.level().isClientSide) {
            return;
        }
        ItemStack blade = maid.getMainHandItem();
        if (!BladeDriver.isBlade(blade)) {
            return;
        }

        long now = maid.level().getGameTime();
        CompoundTag tag = baubleItem.getOrCreateTag();
        String bladeId = bladeId(blade);
        int hits = tag.getInt(TAG_HITS);
        long lastHit = tag.getLong(TAG_LAST_HIT);
        boolean stale = now - lastHit > IDLE_RESET_TICKS
                || !bladeId.equals(tag.getString(TAG_BLADE_ID));
        if (hits > 0 && stale) {
            hits = 0;
        }

        hits++;
        tag.putLong(TAG_LAST_HIT, now);
        tag.putString(TAG_BLADE_ID, bladeId);
        if (hits < HITS_TO_PROC) {
            tag.putInt(TAG_HITS, hits);
            return;
        }
        tag.putInt(TAG_HITS, 0);

        float roll = ROLL_BASE + maid.getRandom().nextFloat() * ROLL_SPAN;
        AttackManager.doSlash(maid, roll, false, false, COMBO_RATIO);

        ISlashBladeState state = blade.getCapability(CapabilitySlashBlade.BLADESTATE)
                .resolve().orElse(null);
        if (state != null) {
            state.setProudSoulCount(state.getProudSoulCount() + EXTRA_SOUL);
            BladeDriver.writeStateToTag(blade, state);
            BladeDriver.syncMainHand(maid);
        }

        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 剑魂勾玉触发：女仆={} 目标={} 刀光roll={} 主手刀魂={}",
                    maid.getId(), target == null ? "null" : target.getName().getString(),
                    String.format("%.1f", roll),
                    state == null ? "无" : state.getProudSoulCount());
        }
    }

    @Override
    public void onTick(EntityMaid maid, ItemStack baubleItem) {
        if (maid == null || maid.level().isClientSide || maid.isDeadOrDying()) {
            return;
        }
        CompoundTag tag = baubleItem.getTag();
        if (tag == null || !tag.contains(TAG_HITS) || tag.getInt(TAG_HITS) <= 0) {
            return;
        }
        long now = maid.level().getGameTime();
        long lastHit = tag.getLong(TAG_LAST_HIT);
        if (now - lastHit >= IDLE_RESET_TICKS) {
            tag.putInt(TAG_HITS, 0);
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] 剑魂勾玉计数脱战清零：女仆={}", maid.getId());
            }
            return;
        }
        ItemStack blade = maid.getMainHandItem();
        if (!BladeDriver.isBlade(blade)
                || !bladeId(blade).equals(tag.getString(TAG_BLADE_ID))) {
            tag.putInt(TAG_HITS, 0);
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] 剑魂勾玉计数换手清零：女仆={}", maid.getId());
            }
        }
    }

    private static String bladeId(ItemStack blade) {
        Item item = blade.getItem();
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
        return key == null ? item.getDescriptionId() : key.toString();
    }
}