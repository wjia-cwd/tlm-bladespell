/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat;

import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.List;

/**
 * 同功能「女仆拔刀剑」模组的探测。
 *
 * <p>只读 modId，不引用对方任何类 —— 没装时不会触发类加载。
 * 用来做两件事：启动日志里把冲突现状说清楚，以及让本模组在会被对方重复驱动的路径上主动避让。
 *
 * <p>核对过的两家行为（2.2.1 / 1.2.3 反编译源码）：
 * <ul>
 *   <li><b>拔刀之招（tlmdangdang）</b>：{@code CommonEvents.onMaidTick} 对<b>任意</b>主手持刀的女仆
 *       每 tick 调一次 {@code BladeUtil.tickHeld → ItemStack.inventoryTick}，内部会走
 *       {@code ComboState.tickAction(living)}；客户端还有一套双刀渲染层（按双持判定，不看任务）。</li>
 *   <li><b>True POWER of Maid（true_power_of_maid）</b>：{@code MaidTickHandler.onMaidTickEvent}
 *       对<b>任意</b>主手带 BLADESTATE 的女仆每 tick 调 {@code ItemStack.inventoryTick}；
 *       {@code MaidKillEntityHandler} 对<b>任意</b>持刀女仆击杀加 ProudSoul（与我们补魂叠加 → 魂翻倍）。</li>
 * </ul>
 * 所以同装时必须：主手 tickAction 只留一家来调、击杀补魂只留一家来给、渲染层各自只管自己的任务。
 */
public final class SiblingMods {

    public static final String DANGDANG = "tlmdangdang";
    public static final String TRUE_POWER_OF_MAID = "true_power_of_maid";

    private static volatile Boolean dangdang;
    private static volatile Boolean truePowerOfMaid;

    private SiblingMods() {
    }

    public static boolean dangdang() {
        Boolean b = dangdang;
        if (b == null) {
            if (ModList.get() == null) {
                // 还没到 mod 列表可用的时机，这次不缓存，避免把「未知」当成「没装」
                return false;
            }
            b = ModList.get().isLoaded(DANGDANG);
            dangdang = b;
        }
        return b;
    }

    public static boolean truePowerOfMaid() {
        Boolean b = truePowerOfMaid;
        if (b == null) {
            if (ModList.get() == null) {
                return false;
            }
            b = ModList.get().isLoaded(TRUE_POWER_OF_MAID);
            truePowerOfMaid = b;
        }
        return b;
    }

    /**
     * 同装时是否有别的模组已经在替女仆的主手刀调 {@code ItemSlashBlade.inventoryTick → tickAction}。
     * 有的话我们的主手时间线 tick 必须让出去，否则按帧精确匹配的 TimeLineTickAction 会把
     * 刀光 / 音效 / 实体放两遍。
     */
    public static boolean otherTicksMainhandBlade() {
        return dangdang() || truePowerOfMaid();
    }

    public static boolean any() {
        return dangdang() || truePowerOfMaid();
    }

    public static String describe() {
        List<String> names = new ArrayList<>();
        if (dangdang()) {
            names.add("拔刀之招（tlmdangdang）");
        }
        if (truePowerOfMaid()) {
            names.add("True POWER of Maid（true_power_of_maid）");
        }
        return String.join(" + ", names);
    }
}