/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.irons;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;

/**
 * 铁魔法（Iron's Spells 'n Spellbooks）软依赖入口。
 *
 * <p><b>这个类里绝对不能出现任何 io.redspace.* 的类型</b>：它会被主流程每 tick 调用，
 * 一旦它在铁魔法缺席时触发类加载，就会 NoClassDefFoundError。所有真正的调用都转发给
 * {@link StaffPodCaster} / {@link StaffAttributes}，只有 {@link #isLoaded()} 为真时才会被触达。
 */
public final class IronsCompat {

    public static final String MOD_ID = "irons_spellbooks";

    private static Boolean loaded;

    private IronsCompat() {
    }

    public static boolean isLoaded() {
        if (loaded == null) {
            loaded = ModList.get().isLoaded(MOD_ID);
        }
        return loaded;
    }

    /**
     * @return true 表示本 tick Pod 正在施法（或刚开始施法）；不再用于阻塞近战
     */
    public static boolean tick(EntityMaid maid) {
        if (!isLoaded()) {
            return false;
        }
        try {
            return StaffPodCaster.tick(maid);
        } catch (Throwable t) {
            // 铁魔法的某个法术炸了不能连累拔刀剑主循环
            com.ripple.bladespell.BladeSpellMod.LOGGER.warn("[剑咒] 铁魔法 Pod 施法异常：{}", t.toString());
            return false;
        }
    }

    public static void forget(EntityMaid maid) {
        if (!isLoaded()) {
            return;
        }
        try {
            StaffPodCaster.forget(maid);
        } catch (Throwable ignored) {
            // 卸载路径不抛
        }
    }

    /**
     * 女仆是否正在吟唱铁魔法法术（诊断用；2.3.0 起 Pod 独立施法，不再阻塞近战）。
     */
    public static boolean isCasting(EntityMaid maid) {
        if (!isLoaded()) {
            return false;
        }
        try {
            return StaffPodCaster.isCasting(maid);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 书源/Curios 变化（换书/换背包/换饰品/换法杖/捡到书）时让缓存立刻失效。 */
    public static void invalidateBooks(EntityMaid maid) {
        if (!isLoaded()) {
            return;
        }
        try {
            StaffPodCaster.invalidateBooks(maid);
        } catch (Throwable ignored) {
            // 事件路径不抛
        }
    }

    /** 专属法杖槽变化时让 Pod 客户端同步立刻重发（内部复用 invalidateBooks 的缓存失效）。 */
    public static void invalidateStaff(EntityMaid maid) {
        invalidateBooks(maid);
    }

    /** 玩家开始追踪女仆时补发法杖 Pod 状态。 */
    public static void syncToPlayer(ServerPlayer player, EntityMaid maid) {
        if (!isLoaded()) {
            return;
        }
        try {
            StaffPodCaster.syncToPlayer(player, maid);
        } catch (Throwable t) {
            com.ripple.bladespell.BladeSpellMod.LOGGER.warn("[剑咒] 法杖 Pod 同步异常：{}", t.toString());
        }
    }
}