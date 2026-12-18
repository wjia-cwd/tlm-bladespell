/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.item.bauble;

import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.combat.BladeDriver;
import com.ripple.bladespell.compat.irons.IronsCompat;
import mods.flammpfeil.slashblade.capability.slashblade.CapabilitySlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * 两件「剑咒互通」饰品的公共效果实现，玩家（Curios）与女仆（TLM 饰品栏）共用同一套结算。
 *
 * <ul>
 *   <li><b>刃咏勾玉</b>：读取手持拔刀剑的「基础攻击力 / 精炼 / 杀敌数 / 耀魂数」，
 *       给佩戴者挂载铁魔法的法术强度、吟唱速度、冷却缩减瞬时属性；</li>
 *   <li><b>咒刃勾玉</b>：读取佩戴者当前的铁魔法法术强度、吟唱速度、冷却缩减，
 *       按合计的 50% 挂载到拔刀剑专属属性 {@code slashblade:slashblade_damage} 上，
 *       即提高拔刀剑的伤害倍率。</li>
 * </ul>
 *
 * <p>铁魔法属性一律按注册名查找，不引用 {@code io.redspace.*}；未安装铁魔法时两件饰品
 * 只保留物品与 Curios/女仆饰品栏佩戴能力，不产生属性。所有修饰符使用固定 UUID 瞬时挂载，
 * 每次对账只在数值变化时重建，避免每 tick 反复摘挂。
 */
public final class BladeSpellBaubleEffects {

    public static final String BLADE_TO_SPELL_ID = "bladechant_magatama";
    public static final String SPELL_TO_BLADE_ID = "spellblade_magatama";

    /** 刃咏勾玉：每点基础攻击力 -> 法术强度。 */
    public static final double SPELL_POWER_PER_ATTACK = 0.03D;
    public static final double SPELL_POWER_CAP = 0.45D;
    /** 刃咏勾玉：每级精炼 -> 吟唱速度（缩短施法时间）。 */
    public static final double CAST_SPEED_PER_REFINE = 0.005D;
    public static final double CAST_SPEED_CAP = 0.25D;
    /** 刃咏勾玉：杀敌数 / 耀魂数 -> 冷却缩减。 */
    public static final double COOLDOWN_PER_KILL = 0.0002D;
    public static final double COOLDOWN_PER_SOUL = 0.00005D;
    public static final double COOLDOWN_CAP = 0.20D;
    /** 咒刃勾玉：三项法术属性合计的 50% 转为拔刀剑伤害倍率，上限 +60%。 */
    public static final double SPELL_TO_BLADE_CONVERSION = 0.50D;
    public static final double SPELL_TO_BLADE_CAP = 0.60D;

    private static final String IRON_NS = IronsCompat.MOD_ID;
    private static final String ATTR_SPELL_POWER = "spell_power";
    private static final String ATTR_CAST_TIME_REDUCTION = "cast_time_reduction";
    private static final String ATTR_COOLDOWN_REDUCTION = "cooldown_reduction";
    private static final ResourceLocation SLASHBLADE_DAMAGE_ATTR =
            new ResourceLocation("slashblade", "slashblade_damage");

    private BladeSpellBaubleEffects() {
    }

    /** 女仆饰品栏 / Curios 每 10 tick 调用的幂等对账（佩戴瞬间传 force=true 立即结算）。 */
    public static void updateBladeToSpell(LivingEntity wearer, boolean force) {
        if (wearer == null || wearer.level().isClientSide) {
            return;
        }
        if (!IronsCompat.isLoaded()) {
            return;
        }
        BladeStats stats = readBladeStats(wearer);
        boolean changed = false;
        if (stats == null) {
            changed |= removeIronAttribute(wearer, ATTR_SPELL_POWER);
            changed |= removeIronAttribute(wearer, ATTR_CAST_TIME_REDUCTION);
            changed |= removeIronAttribute(wearer, ATTR_COOLDOWN_REDUCTION);
            if (changed && Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] 刃咏勾玉卸下属性（未持拔刀剑）：{}", wearerLabel(wearer));
            }
            return;
        }
        double spellPower = round4(Math.min(SPELL_POWER_CAP,
                stats.attack() * SPELL_POWER_PER_ATTACK));
        double castSpeed = round4(Math.min(CAST_SPEED_CAP,
                stats.refine() * CAST_SPEED_PER_REFINE));
        double cooldown = round4(Math.min(COOLDOWN_CAP,
                stats.kills() * COOLDOWN_PER_KILL + stats.soul() * COOLDOWN_PER_SOUL));
        changed |= ensureIronAttribute(wearer, ATTR_SPELL_POWER, spellPower);
        changed |= ensureIronAttribute(wearer, ATTR_CAST_TIME_REDUCTION, castSpeed);
        changed |= ensureIronAttribute(wearer, ATTR_COOLDOWN_REDUCTION, cooldown);
        if (changed && Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 刃咏勾玉属性生效：{} 刀[攻={} 精炼={} 杀敌={} 耀魂={}] -> spell_power+{} cast_time_reduction+{} cooldown_reduction+{}",
                    wearerLabel(wearer), stats.attack(), stats.refine(), stats.kills(), stats.soul(),
                    spellPower, castSpeed, cooldown);
        }
    }

    public static void removeBladeToSpell(LivingEntity wearer) {
        if (wearer == null || wearer.level().isClientSide) {
            return;
        }
        boolean changed = false;
        changed |= removeIronAttribute(wearer, ATTR_SPELL_POWER);
        changed |= removeIronAttribute(wearer, ATTR_CAST_TIME_REDUCTION);
        changed |= removeIronAttribute(wearer, ATTR_COOLDOWN_REDUCTION);
        if (changed && Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 刃咏勾玉属性移除：{}", wearerLabel(wearer));
        }
    }

    /** 咒刃勾玉：把当前法强 / 吟唱速度 / 冷却缩减结算成拔刀剑伤害倍率。 */
    public static void updateSpellToBlade(LivingEntity wearer, boolean force) {
        if (wearer == null || wearer.level().isClientSide) {
            return;
        }
        if (!IronsCompat.isLoaded()) {
            removeSpellToBlade(wearer);
            return;
        }
        Attribute slashDamage = ForgeRegistries.ATTRIBUTES.getValue(SLASHBLADE_DAMAGE_ATTR);
        if (slashDamage == null) {
            return;
        }
        AttributeInstance instance = wearer.getAttribute(slashDamage);
        if (instance == null) {
            return;
        }
        double spellPowerBonus = Math.max(0.0D,
                readIronAttribute(wearer, ATTR_SPELL_POWER) - 1.0D);
        double castSpeedBonus = Math.max(0.0D,
                readIronAttribute(wearer, ATTR_CAST_TIME_REDUCTION) - 1.0D);
        double cooldownBonus = Math.max(0.0D,
                readIronAttribute(wearer, ATTR_COOLDOWN_REDUCTION) - 1.0D);
        double bonus = round4(Math.min(SPELL_TO_BLADE_CAP,
                SPELL_TO_BLADE_CONVERSION * (spellPowerBonus + castSpeedBonus + cooldownBonus)));
        UUID id = modifierId(SPELL_TO_BLADE_ID, "slashblade_damage");
        boolean changed = ensureModifier(instance, id,
                "tlm_bladespell:" + SPELL_TO_BLADE_ID, bonus);
        if (changed && Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 咒刃勾玉伤害倍率生效：{} 法强+{} 吟唱+{} 冷却+{} -> slashblade_damage+{}",
                    wearerLabel(wearer), round4(spellPowerBonus), round4(castSpeedBonus),
                    round4(cooldownBonus), bonus);
        }
    }

    public static void removeSpellToBlade(LivingEntity wearer) {
        if (wearer == null || wearer.level().isClientSide) {
            return;
        }
        Attribute slashDamage = ForgeRegistries.ATTRIBUTES.getValue(SLASHBLADE_DAMAGE_ATTR);
        if (slashDamage == null) {
            return;
        }
        AttributeInstance instance = wearer.getAttribute(slashDamage);
        if (instance == null) {
            return;
        }
        UUID id = modifierId(SPELL_TO_BLADE_ID, "slashblade_damage");
        if (instance.getModifier(id) != null) {
            instance.removeModifier(id);
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] 咒刃勾玉伤害倍率移除：{}", wearerLabel(wearer));
            }
        }
    }

    private record BladeStats(double attack, int refine, int kills, int soul) {
    }

    /**
     * 取手持拔刀剑：主手优先，主手不是拔刀剑时回退副手（玩家副手持刀 / 女仆双持副手）。
     */
    private static BladeStats readBladeStats(LivingEntity wearer) {
        ISlashBladeState state = bladeState(wearer.getMainHandItem());
        if (state == null) {
            state = bladeState(wearer.getOffhandItem());
        }
        if (state == null) {
            return null;
        }
        return new BladeStats(
                Math.max(0.0F, state.getBaseAttackModifier()),
                Math.max(0, state.getRefine()),
                Math.max(0, state.getKillCount()),
                Math.max(0, state.getProudSoulCount()));
    }

    private static ISlashBladeState bladeState(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !BladeDriver.isBlade(stack)) {
            return null;
        }
        return stack.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().orElse(null);
    }

    private static boolean ensureIronAttribute(LivingEntity wearer, String attrPath, double bonus) {
        Attribute attribute = ForgeRegistries.ATTRIBUTES.getValue(
                new ResourceLocation(IRON_NS, attrPath));
        if (attribute == null) {
            return false;
        }
        AttributeInstance instance = wearer.getAttribute(attribute);
        if (instance == null) {
            return false;
        }
        return ensureModifier(instance, modifierId(BLADE_TO_SPELL_ID, attrPath),
                "tlm_bladespell:" + BLADE_TO_SPELL_ID, bonus);
    }

    private static boolean removeIronAttribute(LivingEntity wearer, String attrPath) {
        Attribute attribute = ForgeRegistries.ATTRIBUTES.getValue(
                new ResourceLocation(IRON_NS, attrPath));
        if (attribute == null) {
            return false;
        }
        AttributeInstance instance = wearer.getAttribute(attribute);
        if (instance == null) {
            return false;
        }
        UUID id = modifierId(BLADE_TO_SPELL_ID, attrPath);
        if (instance.getModifier(id) == null) {
            return false;
        }
        instance.removeModifier(id);
        return true;
    }

    private static double readIronAttribute(LivingEntity wearer, String attrPath) {
        Attribute attribute = ForgeRegistries.ATTRIBUTES.getValue(
                new ResourceLocation(IRON_NS, attrPath));
        if (attribute == null) {
            return 1.0D;
        }
        AttributeInstance instance = wearer.getAttribute(attribute);
        return instance == null ? 1.0D : instance.getValue();
    }

    /**
     * 让指定 UUID 的瞬时修饰符等于目标值：已有且相同则不动；数值变化则只重建这一条；
     * 目标值为 0 时改为摘除。返回是否真的产生了变化。
     */
    private static boolean ensureModifier(AttributeInstance instance, UUID id,
                                          String name, double amount) {
        AttributeModifier old = instance.getModifier(id);
        double target = round4(amount);
        if (old == null && target <= 1.0E-6D) {
            return false;
        }
        if (old != null
                && old.getOperation() == AttributeModifier.Operation.ADDITION
                && Math.abs(old.getAmount() - target) < 1.0E-5D) {
            return false;
        }
        if (old != null) {
            instance.removeModifier(id);
        }
        if (target > 1.0E-6D) {
            instance.addTransientModifier(new AttributeModifier(
                    id, name, target, AttributeModifier.Operation.ADDITION));
        }
        return true;
    }

    private static UUID modifierId(String itemId, String attrPath) {
        return UUID.nameUUIDFromBytes(
                ("tlm_bladespell:" + itemId + ":" + attrPath).getBytes(StandardCharsets.UTF_8));
    }

    private static double round4(double value) {
        return Math.round(value * 10000.0D) / 10000.0D;
    }

    private static String wearerLabel(LivingEntity wearer) {
        return wearer.getName().getString() + "#" + wearer.getId();
    }
}