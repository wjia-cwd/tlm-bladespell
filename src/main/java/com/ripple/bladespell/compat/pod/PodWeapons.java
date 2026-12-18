/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.pod;

import com.ripple.bladespell.compat.pod.PodWeapons.Kind;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.compat.curios.CuriosCompat;
import com.ripple.bladespell.compat.irons.StaffAttributes;
import com.ripple.bladespell.compat.tacz.TaczCompat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Pod 来源武器选择：所有 Pod 共用专属 Curios 槽 {@code bladespell_staff}。
 *
 * <p>铁魔法 Pod 认 {@code #irons_spellbooks:staff}；无铁魔法有 TaCZ 时认任意 TaCZ 枪械；
 * 两者都没有时认原版弓/弩。{@code podRequireStaffSlot=false} 时兼容旧玩法回退主手。
 */
public final class PodWeapons {

    public enum Kind {
        IRON_STAFF,
        TACZ_GUN,
        RANGED
    }

    private PodWeapons() {
    }

    public static ItemStack weaponStack(EntityMaid maid, Kind kind) {
        if (maid == null) {
            return ItemStack.EMPTY;
        }
        ItemStack slot = CuriosCompat.staffOf(maid);
        if (matches(kind, slot)) {
            return slot;
        }
        if (!Config.POD_REQUIRE_STAFF.get()) {
            ItemStack main = maid.getMainHandItem();
            if (matches(kind, main)) {
                return main;
            }
        }
        return ItemStack.EMPTY;
    }

    public static boolean matches(Kind kind, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return switch (kind) {
            case IRON_STAFF -> StaffAttributes.isStaff(stack);
            case TACZ_GUN -> TaczCompat.isGun(stack);
            case RANGED -> isRanged(stack);
        };
    }

    public static boolean isRanged(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && (stack.is(Items.BOW) || stack.is(Items.CROSSBOW));
    }
}