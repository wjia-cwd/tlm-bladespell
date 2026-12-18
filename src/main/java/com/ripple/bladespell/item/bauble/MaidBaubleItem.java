/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.item.bauble;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 女仆专属饰品物品基类。
 *
 * <p>物品本身只是可叠加数为 1 的普通物品；真正的效果由 TLM 的 {@code IMaidBauble}
 * 绑定提供（{@code MaidBladeExtension#bindMaidBauble}），只有女仆饰品栏能放入。
 * 这里统一补 tooltip，避免四件物品各写一遍。
 */
public class MaidBaubleItem extends Item {

    private final String tooltipKey;
    private final boolean playerUsable;

    public MaidBaubleItem(Properties properties, String id) {
        this(properties, id, false);
    }

    public MaidBaubleItem(Properties properties, String id, boolean playerUsable) {
        super(properties);
        this.tooltipKey = "item.tlm_bladespell." + id + ".tooltip";
        this.playerUsable = playerUsable;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip,
                                TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable(tooltipKey).withStyle(ChatFormatting.GRAY));
        if (playerUsable) {
            tooltip.add(Component.translatable(tooltipKey + ".detail")
                    .withStyle(ChatFormatting.DARK_GRAY));
            tooltip.add(Component.translatable("tooltip.tlm_bladespell.player_and_maid")
                    .withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.tlm_bladespell.maid_only")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}