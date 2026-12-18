/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.combat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.google.common.collect.Multimap;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;

/**
 * 女仆副手出刀时的「攻击属性借位」。
 *
 * <p>为什么需要它：拔刀剑把攻击力挂在物品的 {@code MAINHAND} 属性修饰符上，
 * 原版只会给「装备在对应槽位」的物品应用这些修饰符。女仆的副手刀放在 OFFHAND 槽，
 * 它的 {@code getAttributeModifiers(MAINHAND)} 永远不会被实体属性表采纳，
 * 所以直接挥副手刀，算出来的是**主手刀**的攻击力。
 *
 * <p>「双刃重铸」自己做过这件事（{@code DualWieldContext.withAttackAttributes}），
 * 但第一行就是 {@code if (entity instanceof Player && slot != MAINHAND)}，女仆被跳过。
 * 2.2.1 的「拔刀之招·双持统一版」用 mixin 拦它的私有方法来补，这里不这么做：
 * 直接在自己的挥刀作用域里摘主手修饰符、挂副手修饰符、跑完还原，
 * 不依赖第三方私有实现，双刃重铸换版本也不会把注入点改崩。
 *
 * <p>实现细节：
 * <ul>
 *   <li>摘/挂都按 {@code ItemStack#getAttributeModifiers(MAINHAND)} 的原始 Multimap，
 *       同一把刀重复进出时 UUID 一致，摘干净了再加不会叠加；</li>
 *   <li>用 ThreadLocal 深度计数防重入——刀光/SA 可能在结算过程中再次触发一次挥刀；</li>
 *   <li>只在服务端主线程被调用，不需要额外加锁。</li>
 * </ul>
 */
public final class HandAttributes {

    private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

    private HandAttributes() {
    }

    /**
     * 在「副手刀的攻击属性生效」的前提下执行 {@code body}。
     * 主副手任一为空时直接执行，不做任何改动。
     */
    public static void withOffhand(EntityMaid maid, Runnable body) {
        int depth = DEPTH.get();
        if (depth > 0) {
            DEPTH.set(depth + 1);
            try {
                body.run();
            } finally {
                DEPTH.set(depth);
            }
            return;
        }

        ItemStack main = maid.getItemBySlot(EquipmentSlot.MAINHAND);
        ItemStack off = maid.getItemBySlot(EquipmentSlot.OFFHAND);
        if (main.isEmpty() || off.isEmpty()) {
            body.run();
            return;
        }

        Multimap<Attribute, AttributeModifier> mainMods = main.getAttributeModifiers(EquipmentSlot.MAINHAND);
        Multimap<Attribute, AttributeModifier> offMods = off.getAttributeModifiers(EquipmentSlot.MAINHAND);
        if (mainMods.isEmpty() && offMods.isEmpty()) {
            body.run();
            return;
        }

        AttributeMap attributes = maid.getAttributes();
        attributes.removeAttributeModifiers(mainMods);
        attributes.addTransientAttributeModifiers(offMods);
        DEPTH.set(1);
        try {
            body.run();
        } finally {
            attributes.removeAttributeModifiers(offMods);
            attributes.addTransientAttributeModifiers(mainMods);
            DEPTH.set(0);
        }
    }
}