/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.irons;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.compat.curios.CuriosCompat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 把女仆专属法杖槽里法杖的「铁魔法属性」复制到女仆身上。
 *
 * <p>铁魔法法杖（{@code StaffItem}）通过 {@code getAttributeModifiers(MAINHAND)} 给出
 * {@code staffTier} 的 {@code AttributeContainer}，其中铁魔法属性（法术强度、最大法力、
 * 冷却缩减、施法速度等）的注册命名空间都是 {@code irons_spellbooks}。这里只保留这些属性，
 * 原版的攻击力/攻速/触及距离不复制，避免法杖变成一把隐藏的近战武器。
 *
 * <p>修饰符用固定 UUID（按属性注册名派生）做瞬时添加，法杖失效/换下/女仆卸载时按记录的
 * UUID 精确移除，不会和拔刀剑的 {@code HandAttributes} 或别的模组修饰符互相顶掉。
 * 本类不引用任何 {@code io.redspace.*} 类型，只在 {@link IronsCompat#isLoaded()} 为真时调用。
 */
public final class StaffAttributes {

    /** 铁魔法法杖物品标签：专属 Curios 槽的物品标签与这里共用同一判定。 */
    private static final TagKey<Item> STAFF_TAG_KEY =
            ItemTags.create(new ResourceLocation(IronsCompat.MOD_ID, "staff"));

    private static final Map<UUID, Applied> APPLIED = new ConcurrentHashMap<>();

    private record AppliedModifier(Attribute attribute, UUID id, double amount,
                                   AttributeModifier.Operation operation) {
    }

    private record Applied(ItemStack display, List<AppliedModifier> modifiers) {
    }

    private StaffAttributes() {
    }

    /** 当前用于施法/属性/渲染的法杖：优先专属槽；配置关闭“必须有法杖”时退回主手法杖。 */
    public static ItemStack staffStack(EntityMaid maid) {
        if (maid == null) {
            return ItemStack.EMPTY;
        }
        ItemStack slotStack = CuriosCompat.staffOf(maid);
        if (isStaff(slotStack)) {
            return slotStack;
        }
        if (!Config.POD_REQUIRE_STAFF.get()) {
            ItemStack main = maid.getMainHandItem();
            if (isStaff(main)) {
                return main;
            }
        }
        return ItemStack.EMPTY;
    }

    public static boolean isStaff(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && stack.is(STAFF_TAG_KEY);
    }

    /** 每 tick 对账：只比较实际要复制的铁魔法属性集合，不比较整份 ItemStack NBT。 */
    public static void sync(EntityMaid maid) {
        if (maid == null || !IronsCompat.isLoaded()) {
            return;
        }
        ItemStack current = staffStack(maid);
        UUID maidId = maid.getUUID();

        List<AppliedModifier> desired = new ArrayList<>();
        StringBuilder summary = new StringBuilder();
        if (!current.isEmpty()) {
            for (Map.Entry<Attribute, AttributeModifier> entry
                    : current.getAttributeModifiers(EquipmentSlot.MAINHAND).entries()) {
                Attribute attribute = entry.getKey();
                ResourceLocation key = ForgeRegistries.ATTRIBUTES.getKey(attribute);
                if (key == null || !IronsCompat.MOD_ID.equals(key.getNamespace())) {
                    continue;
                }
                if (maid.getAttribute(attribute) == null) {
                    continue;
                }
                UUID modifierId = UUID.nameUUIDFromBytes(
                        ("tlm_bladespell:staff_slot:" + key).getBytes(StandardCharsets.UTF_8));
                AttributeModifier source = entry.getValue();
                desired.add(new AppliedModifier(attribute, modifierId,
                        source.getAmount(), source.getOperation()));
                if (summary.length() > 0) {
                    summary.append(',');
                }
                summary.append(key.getPath()).append('=').append(String.format("%.3f", source.getAmount()));
            }
        }

        Applied old = APPLIED.get(maidId);
        if (old != null && sameModifiers(old.modifiers(), desired)) {
            return;
        }
        if (old != null) {
            removeModifiers(maid, old);
        }
        if (desired.isEmpty()) {
            APPLIED.remove(maidId);
            if (old != null && Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] Pod 法杖属性移除：女仆={}", maid.getId());
            }
            return;
        }

        for (AppliedModifier modifier : desired) {
            AttributeInstance instance = maid.getAttribute(modifier.attribute());
            if (instance == null) {
                continue;
            }
            instance.removeModifier(modifier.id());
            instance.addTransientModifier(new AttributeModifier(
                    modifier.id(), "tlm_bladespell:staff_slot",
                    modifier.amount(), modifier.operation()));
        }
        APPLIED.put(maidId, new Applied(current.copy(), desired));
        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] Pod 法杖属性生效：女仆={} 法杖={} 属性数={} [{}]",
                    maid.getId(), ForgeRegistries.ITEMS.getKey(current.getItem()),
                    desired.size(), summary);
        }
    }

    private static boolean sameModifiers(List<AppliedModifier> a, List<AppliedModifier> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            AppliedModifier left = a.get(i);
            AppliedModifier right = b.get(i);
            if (left.attribute() != right.attribute()
                    || !left.id().equals(right.id())
                    || left.operation() != right.operation()
                    || Math.abs(left.amount() - right.amount()) > 1.0E-9D) {
                return false;
            }
        }
        return true;
    }

    /** 彻底摘掉已复制到女仆身上的法杖属性（卸载/关 Pod/生命周期清理）。 */
    public static void forget(EntityMaid maid) {
        if (maid == null) {
            return;
        }
        Applied old = APPLIED.remove(maid.getUUID());
        if (old != null) {
            removeModifiers(maid, old);
        }
    }

    private static void removeModifiers(EntityMaid maid, Applied applied) {
        for (AppliedModifier modifier : applied.modifiers()) {
            AttributeInstance instance = maid.getAttribute(modifier.attribute());
            if (instance != null) {
                instance.removeModifier(modifier.id());
            }
        }
    }
}