/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.curios;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.compat.irons.IronsCompat;
import com.ripple.bladespell.compat.pod.PodCompat;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.event.CurioChangeEvent;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * 真正引用 Curios 的实现，只由 {@link CuriosCompat} 在确认 Curios 在场后调用。
 *
 * <p>读法对齐「万法皆通」{@code IronsSpellbooksProvider#collectSpellsFromCuriosSlots}：
 * {@code CuriosApi.getCuriosInventory(maid).findCurios(过滤器)}。
 */
final class CuriosBooks {

    private CuriosBooks() {
    }

    static List<ItemStack> collect(EntityMaid maid, Predicate<ItemStack> filter) {
        List<ItemStack> out = new ArrayList<>();
        CuriosApi.getCuriosInventory(maid).ifPresent(handler -> {
            for (SlotResult result : handler.findCurios(filter)) {
                ItemStack stack = result.stack();
                if (stack != null && !stack.isEmpty()) {
                    out.add(stack);
                }
            }
        });
        return out;
    }

    static ItemStack staffOf(EntityMaid maid) {
        return CuriosApi.getCuriosInventory(maid)
                .map(handler -> handler.getStacksHandler(CuriosCompat.STAFF_SLOT)
                        .map(stacksHandler -> {
                            IDynamicStackHandler stacks = stacksHandler.getStacks();
                            if (stacks == null || stacks.getSlots() <= 0) {
                                return ItemStack.EMPTY;
                            }
                            ItemStack stack = stacks.getStackInSlot(0);
                            return stack == null ? ItemStack.EMPTY : stack;
                        })
                        .orElse(ItemStack.EMPTY))
                .orElse(ItemStack.EMPTY);
    }

    /** 换饰品立刻让法术书缓存失效，不必等下一轮定时重扫。 */
    public static final class ChangeHandler {

        @SubscribeEvent
        public void onCurioChange(CurioChangeEvent event) {
            if (event.getEntity() instanceof EntityMaid maid && !maid.level().isClientSide) {
                if (CuriosCompat.STAFF_SLOT.equals(event.getIdentifier())) {
                    PodCompat.invalidateWeapon(maid);
                } else {
                    PodCompat.invalidateBooks(maid);
                }
            }
        }
    }
}