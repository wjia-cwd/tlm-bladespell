/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.pod;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.compat.irons.IronsCompat;
import com.ripple.bladespell.compat.tacz.TaczCompat;
import com.ripple.bladespell.network.PodSyncPacket;
import com.ripple.bladespell.task.TaskBladeSpell;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pod 总调度门面（不引用铁魔法/TaCZ 的类型）：
 * <ul>
 *   <li>装了铁魔法且 {@code useIronsSpellbooks=true}：铁魔法法杖 Pod（原有）；</li>
 *   <li>没装铁魔法、装了 TaCZ：枪械 Pod；</li>
 *   <li>没装铁魔法、也没装 TaCZ：弓/弩 Pod；</li>
 *   <li>没装铁魔法且 Pod 被 {@code enableStaffPod=false} 关闭：退回内置四法术。</li>
 * </ul>
 */
public final class PodCompat {

    /** 当前服务端确实在跑 Pod 进程的女仆；用于任务切换/坐下/卸刀时只清理真正激活过的对象。 */
    private static final Set<UUID> ACTIVE = ConcurrentHashMap.newKeySet();

    private PodCompat() {
    }

    /** @return true 表示本 tick 的 Pod 逻辑已被接管（不再走内置四法术）。 */
    public static boolean tryTickPod(EntityMaid maid) {
        if (maid == null || maid.level().isClientSide) {
            return false;
        }
        if (!Config.POD_ENABLE.get() || (IronsCompat.isLoaded() && !Config.USE_IRONS.get())) {
            // 配置中途关闭/切回内置法术前，先把已经同步出去的 Pod 收回来
            deactivate(maid);
            return false;
        }
        ACTIVE.add(maid.getUUID());
        if (IronsCompat.isLoaded()) {
            IronsCompat.tick(maid);
            return true;
        }
        if (TaczCompat.isLoaded()) {
            TaczCompat.tick(maid);
            return true;
        }
        RangedPodCaster.tick(maid);
        return true;
    }

    /**
     * 女仆已不在 Pod 激活状态（切任务/坐下/骑乘/主手没刀/关闭开关/换武器）：
     * 停掉当前环境的 Pod、摘掉法杖属性，并广播隐藏包清掉客户端残留的悬浮武器。
     * 对从未激活过的女仆只做一次集合查找，适合每 tick 调用。
     */
    public static void deactivate(EntityMaid maid) {
        if (maid == null || maid.level().isClientSide) {
            return;
        }
        if (!ACTIVE.remove(maid.getUUID())) {
            return;
        }
        forgetActiveBranch(maid);
        PodSyncPacket.send(maid, ItemStack.EMPTY, PodSyncPacket.STATE_HIDDEN, 0.0F, 0.0F);
    }

    /** 女仆离开世界时彻底清掉状态（实体即将从客户端移除，不用再广播隐藏包）。 */
    public static void forget(EntityMaid maid) {
        if (maid == null) {
            return;
        }
        ACTIVE.remove(maid.getUUID());
        if (IronsCompat.isLoaded()) {
            IronsCompat.forget(maid);
        }
        if (TaczCompat.isLoaded()) {
            TaczCompat.forget(maid);
        }
        RangedPodCaster.forget(maid);
    }

    /** 专属槽/主手换武器：立刻收起旧 Pod，下一 tick 再按新武器重新初始化。 */
    public static void invalidateWeapon(EntityMaid maid) {
        if (maid == null) {
            return;
        }
        deactivate(maid);
        // 防御性重置：即使 ACTIVE 集合与某个分支的残留状态不同步，也把旧状态清干净
        if (IronsCompat.isLoaded()) {
            IronsCompat.invalidateStaff(maid);
        }
        if (TaczCompat.isLoaded()) {
            TaczCompat.invalidate(maid);
        }
        RangedPodCaster.invalidate(maid);
    }

    public static void invalidateBooks(EntityMaid maid) {
        if (maid != null && IronsCompat.isLoaded()) {
            IronsCompat.invalidateBooks(maid);
        }
    }

    public static void syncToPlayer(ServerPlayer player, EntityMaid maid) {
        if (player == null || maid == null) {
            return;
        }
        if (!TaskBladeSpell.isBladeSpellTask(maid) || !ACTIVE.contains(maid.getUUID())) {
            PodSyncPacket.sendTo(player, maid.getId(), ItemStack.EMPTY,
                    PodSyncPacket.STATE_HIDDEN, 0.0F, 0.0F);
            return;
        }
        if (IronsCompat.isLoaded()) {
            IronsCompat.syncToPlayer(player, maid);
        } else if (TaczCompat.isLoaded()) {
            TaczCompat.syncToPlayer(player, maid);
        } else {
            RangedPodCaster.syncToPlayer(player, maid);
        }
    }

    public static String activeKind() {
        if (IronsCompat.isLoaded()) {
            return Config.USE_IRONS.get() ? "iron_staff" : "builtin_spells";
        }
        if (TaczCompat.isLoaded()) {
            return "tacz_gun";
        }
        return "bow_crossbow";
    }

    private static void forgetActiveBranch(EntityMaid maid) {
        if (IronsCompat.isLoaded()) {
            IronsCompat.forget(maid);
        } else if (TaczCompat.isLoaded()) {
            TaczCompat.forget(maid);
        } else {
            RangedPodCaster.forget(maid);
        }
    }
}