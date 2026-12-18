/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.tacz;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.BladeSpellMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

/**
 * 永恒枪械工坊（TaCZ）软依赖入口。
 *
 * <p><b>这个类里绝对不能出现任何 {@code com.tacz.*} 类型</b>：它会被主流程调用，
 * 一旦它在 TaCZ 缺席时触发类加载，就会 NoClassDefFoundError。真正的调用转发给
 * {@link TaczGunPodCaster}，只有 {@link #isLoaded()} 为真时才会被触达。
 */
public final class TaczCompat {

    public static final String MOD_ID = "tacz";

    private static Boolean loaded;
    private static long lastErrorLogMillis;

    private TaczCompat() {
    }

    public static boolean isLoaded() {
        if (loaded == null) {
            loaded = ModList.get().isLoaded(MOD_ID);
        }
        return loaded;
    }

    public static boolean isGun(ItemStack stack) {
        if (!isLoaded() || stack == null || stack.isEmpty()) {
            return false;
        }
        try {
            return TaczGunPodCaster.isGun(stack);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean tick(EntityMaid maid) {
        if (!isLoaded()) {
            return false;
        }
        try {
            return TaczGunPodCaster.tick(maid);
        } catch (Throwable t) {
            logThrottled("枪械 Pod 运行异常：{}", t.toString());
            return false;
        }
    }

    public static void forget(EntityMaid maid) {
        if (!isLoaded()) {
            return;
        }
        try {
            TaczGunPodCaster.forget(maid);
        } catch (Throwable ignored) {
            // 卸载路径不抛
        }
    }

    public static void invalidate(EntityMaid maid) {
        if (!isLoaded()) {
            return;
        }
        try {
            TaczGunPodCaster.invalidate(maid);
        } catch (Throwable ignored) {
            // 事件路径不抛
        }
    }

    public static void syncToPlayer(ServerPlayer player, EntityMaid maid) {
        if (!isLoaded()) {
            return;
        }
        try {
            TaczGunPodCaster.syncToPlayer(player, maid);
        } catch (Throwable t) {
            logThrottled("枪械 Pod 同步异常：{}", t.toString());
        }
    }

    private static void logThrottled(String message, String detail) {
        long now = System.currentTimeMillis();
        if (now - lastErrorLogMillis < 5000L) {
            return;
        }
        lastErrorLogMillis = now;
        BladeSpellMod.LOGGER.warn("[剑咒] " + message, detail);
    }
}