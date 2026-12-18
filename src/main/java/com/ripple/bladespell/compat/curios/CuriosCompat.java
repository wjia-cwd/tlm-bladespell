/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.curios;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.BladeSpellMod;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModList;

import java.util.List;
import java.util.function.Predicate;

/**
 * Curios 软依赖门面。
 *
 * <p><b>本类不出现任何 {@code top.theillusivec4.*} 引用</b>，没装 Curios 时
 * {@link #isLoaded()} 返回 false，调用方直接跳过，不会触发类加载。
 *
 * <p>为什么需要它：车万女仆自带 Curios 兼容，数据包
 * {@code data/touhou_little_maid/curios/entities/curios.json} 把
 * {@code spellbook}/{@code scroll} 等槽位授给了 {@code touhou_little_maid:maid}；
 * 铁魔法则定义了 {@code spellbook} 槽和物品标签（远古法典 = netherite_spell_book 在标签里）。
 * 所以女仆的「饰品槽」是 Curios 槽，不是 TLM 自己那个只收 IMaidBauble 的饰品栏。
 * 2.3.0 起本模组另加 {@code bladespell_staff} 专属法杖槽（数据包授给女仆，物品标签
 * 指向 {@code #irons_spellbooks:staff}）。
 */
public final class CuriosCompat {

    /** 女仆专属法杖槽的 Curios 槽位 ID（数据包在 data/tlm_bladespell/curios/slots）。 */
    public static final String STAFF_SLOT = "bladespell_staff";

    private static Boolean loaded;

    private CuriosCompat() {
    }

    public static boolean isLoaded() {
        if (loaded == null) {
            loaded = ModList.get().isLoaded("curios");
        }
        return loaded;
    }

    /** 取出女仆所有 Curios 槽里满足条件的物品；没装 Curios 或读不到时返回空表。 */
    public static List<ItemStack> collect(EntityMaid maid, Predicate<ItemStack> filter) {
        if (!isLoaded()) {
            return List.of();
        }
        try {
            return CuriosBooks.collect(maid, filter);
        } catch (Throwable t) {
            BladeSpellMod.LOGGER.warn("[剑咒] Curios 读取失败：{}", t.toString());
            return List.of();
        }
    }

    /** 读出女仆专属法杖槽（bladespell_staff）第 0 格的物品；没装 Curios / 没槽位 / 读失败时返回空。 */
    public static ItemStack staffOf(EntityMaid maid) {
        if (!isLoaded()) {
            return ItemStack.EMPTY;
        }
        try {
            return CuriosBooks.staffOf(maid);
        } catch (Throwable t) {
            BladeSpellMod.LOGGER.warn("[剑咒] Curios 法杖槽读取失败：{}", t.toString());
            return ItemStack.EMPTY;
        }
    }

    /** 注册 Curios 换装监听；没装 Curios 时什么都不做。 */
    public static void registerEvents() {
        if (!isLoaded()) {
            return;
        }
        try {
            MinecraftForge.EVENT_BUS.register(new CuriosBooks.ChangeHandler());
        } catch (Throwable t) {
            BladeSpellMod.LOGGER.warn("[剑咒] Curios 事件注册失败：{}", t.toString());
        }
    }

    /** 注册两件玩家饰品；必须在物品注册完成后调用（FMLCommonSetupEvent）。 */
    public static void registerPlayerBaubles() {
        if (!isLoaded()) {
            return;
        }
        try {
            CuriosPlayerBaubles.register();
            BladeSpellMod.LOGGER.info("[剑咒] 玩家饰品已注册 Curios：bladechant_magatama / spellblade_magatama");
        } catch (Throwable t) {
            BladeSpellMod.LOGGER.warn("[剑咒] 玩家 Curios 饰品注册失败：{}", t.toString());
        }
    }
}