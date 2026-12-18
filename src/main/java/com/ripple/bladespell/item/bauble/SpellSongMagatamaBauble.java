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
import com.ripple.bladespell.compat.irons.IronsCompat;
import com.ripple.bladespell.item.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * 咒咏勾玉（伤害 2）：佩戴期间给女仆常驻铁魔法属性，并缩短法杖 Pod 施法间隔。
 *
 * <ul>
 *   <li>临时属性：{@code irons_spellbooks:spell_power +0.15}、
 *       {@code irons_spellbooks:cooldown_reduction +0.10}；</li>
 *   <li>不直接引用 {@code io.redspace.*}，属性按注册名查找，兼容没装铁魔法的环境；</li>
 *   <li>修饰符用固定 UUID 瞬时添加，{@code onTick} 低频幂等补挂，脱戴/死亡清理。</li>
 * </ul>
 */
public final class SpellSongMagatamaBauble implements IMaidBauble {

    public static final double SPELL_POWER_BONUS = 0.15D;
    public static final double COOLDOWN_REDUCTION_BONUS = 0.10D;
    /** 法杖 Pod 两次施法尝试间隔的倍率（×0.8，即快 20%）。 */
    public static final double CAST_INTERVAL_MULTIPLIER = 0.80D;

    private static final String ATTR_NAMESPACE = "irons_spellbooks";
    private static final String ATTR_SPELL_POWER = "spell_power";
    private static final String ATTR_COOLDOWN_REDUCTION = "cooldown_reduction";
    private static final String MODIFIER_NAME = "tlm_bladespell:spellsong_magatama";

    public SpellSongMagatamaBauble() {
    }

    /** 女仆饰品栏里是否佩戴了咒咏勾玉。给 Pod 施法间隔查询用。 */
    public static boolean isEquipped(EntityMaid maid) {
        if (maid == null) {
            return false;
        }
        try {
            return maid.getMaidBauble().containsItem(ModItems.SPELLSONG_MAGATAMA.get());
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public void onPutOn(EntityMaid maid, ItemStack baubleItem) {
        ensureModifiers(maid, true);
    }

    @Override
    public void onTakeOff(EntityMaid maid, ItemStack baubleItem) {
        removeModifiers(maid);
    }

    @Override
    public void onTick(EntityMaid maid, ItemStack baubleItem) {
        if (maid == null || maid.level().isClientSide || maid.isDeadOrDying()) {
            return;
        }
        if (maid.tickCount % 20 == 0) {
            ensureModifiers(maid, false);
        }
    }

    @Override
    public boolean onDeath(EntityMaid maid, ItemStack baubleItem, DamageSource source) {
        removeModifiers(maid);
        return false;
    }

    private static void ensureModifiers(EntityMaid maid, boolean forceLog) {
        if (maid == null || maid.level().isClientSide || !IronsCompat.isLoaded()) {
            return;
        }
        boolean added = false;
        added |= ensureOne(maid, ATTR_SPELL_POWER, SPELL_POWER_BONUS);
        added |= ensureOne(maid, ATTR_COOLDOWN_REDUCTION, COOLDOWN_REDUCTION_BONUS);
        if (added || forceLog) {
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] 咒咏勾玉属性生效：女仆={} spell_power+{} cooldown_reduction+{} podInterval×{} added={}",
                        maid.getId(), SPELL_POWER_BONUS, COOLDOWN_REDUCTION_BONUS,
                        CAST_INTERVAL_MULTIPLIER, added);
            }
        }
    }

    private static boolean ensureOne(EntityMaid maid, String path, double bonus) {
        Attribute attribute = ForgeRegistries.ATTRIBUTES.getValue(
                new ResourceLocation(ATTR_NAMESPACE, path));
        if (attribute == null) {
            return false;
        }
        AttributeInstance instance = maid.getAttribute(attribute);
        if (instance == null) {
            return false;
        }
        UUID id = modifierId(path);
        if (instance.getModifier(id) != null) {
            return false;
        }
        instance.removeModifier(id);
        instance.addTransientModifier(new AttributeModifier(
                id, MODIFIER_NAME, bonus, AttributeModifier.Operation.ADDITION));
        return true;
    }

    private static void removeModifiers(EntityMaid maid) {
        if (maid == null || maid.level().isClientSide || !IronsCompat.isLoaded()) {
            return;
        }
        boolean removed = removeOne(maid, ATTR_SPELL_POWER);
        removed |= removeOne(maid, ATTR_COOLDOWN_REDUCTION);
        if (removed && Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 咒咏勾玉属性移除：女仆={}", maid.getId());
        }
    }

    private static boolean removeOne(EntityMaid maid, String path) {
        Attribute attribute = ForgeRegistries.ATTRIBUTES.getValue(
                new ResourceLocation(ATTR_NAMESPACE, path));
        if (attribute == null) {
            return false;
        }
        AttributeInstance instance = maid.getAttribute(attribute);
        if (instance == null) {
            return false;
        }
        UUID id = modifierId(path);
        if (instance.getModifier(id) == null) {
            return false;
        }
        instance.removeModifier(id);
        return true;
    }

    private static UUID modifierId(String path) {
        return UUID.nameUUIDFromBytes(
                ("tlm_bladespell:spellsong_magatama:" + path).getBytes(StandardCharsets.UTF_8));
    }
}