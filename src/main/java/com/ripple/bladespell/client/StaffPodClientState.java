/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.client;

import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 客户端按实体 id 缓存服务端同步来的法杖 Pod 状态，供 {@link GeoLayerMaidStaffPodRenderer} 读取。
 */
public final class StaffPodClientState {

    public record Entry(ItemStack staff, int state, float aimYaw, float aimPitch) {
    }

    private static final Map<Integer, Entry> STATES = new ConcurrentHashMap<>();

    private StaffPodClientState() {
    }

    public static void apply(int entityId, ItemStack staff, int state, float aimYaw, float aimPitch) {
        if (state <= 0 || staff == null || staff.isEmpty()) {
            STATES.remove(entityId);
            return;
        }
        STATES.put(entityId, new Entry(staff.copy(), state, aimYaw, aimPitch));
    }

    public static Entry get(int entityId) {
        return STATES.get(entityId);
    }

    public static void forget(int entityId) {
        STATES.remove(entityId);
    }

    public static void clear() {
        STATES.clear();
    }
}