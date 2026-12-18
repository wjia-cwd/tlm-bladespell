/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.item;

import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.item.bauble.MaidBaubleItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 本模组物品与创造标签页注册。
 *
 * <p>六件饰品全部是普通 {@link Item}（{@link MaidBaubleItem} 只补 tooltip）：
 * 前四件仅通过 TLM 的 {@code IMaidBauble} 绑定在女仆饰品栏生效；
 * 刃咏勾玉 / 咒刃勾玉额外注册 Curios 玩家饰品，可同时佩戴于玩家的剑咒饰品槽与女仆饰品栏。
 */
public final class ModItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, BladeSpellMod.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, BladeSpellMod.MOD_ID);

    public static final RegistryObject<Item> SOUL_LANTERN_CHARM = ITEMS.register(
            "soul_lantern_charm",
            () -> new MaidBaubleItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON),
                    "soul_lantern_charm"));
    public static final RegistryObject<Item> TOKOYO_OMAMORI = ITEMS.register(
            "tokoyo_omamori",
            () -> new MaidBaubleItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON),
                    "tokoyo_omamori"));
    public static final RegistryObject<Item> BLADESOUL_MAGATAMA = ITEMS.register(
            "bladesoul_magatama",
            () -> new MaidBaubleItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE),
                    "bladesoul_magatama"));
    public static final RegistryObject<Item> SPELLSONG_MAGATAMA = ITEMS.register(
            "spellsong_magatama",
            () -> new MaidBaubleItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE),
                    "spellsong_magatama"));
    public static final RegistryObject<Item> BLADECHANT_MAGATAMA = ITEMS.register(
            "bladechant_magatama",
            () -> new MaidBaubleItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC),
                    "bladechant_magatama", true));
    public static final RegistryObject<Item> SPELLBLADE_MAGATAMA = ITEMS.register(
            "spellblade_magatama",
            () -> new MaidBaubleItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC),
                    "spellblade_magatama", true));

    public static final RegistryObject<CreativeModeTab> BLADESPELL_TAB = CREATIVE_TABS.register(
            "bladespell",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.tlm_bladespell"))
                    .icon(() -> new ItemStack(SOUL_LANTERN_CHARM.get()))
                    .displayItems((params, output) -> {
                        output.accept(SOUL_LANTERN_CHARM.get());
                        output.accept(TOKOYO_OMAMORI.get());
                        output.accept(BLADESOUL_MAGATAMA.get());
                        output.accept(SPELLSONG_MAGATAMA.get());
                        output.accept(BLADECHANT_MAGATAMA.get());
                        output.accept(SPELLBLADE_MAGATAMA.get());
                    })
                    .build());

    private ModItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);
    }
}