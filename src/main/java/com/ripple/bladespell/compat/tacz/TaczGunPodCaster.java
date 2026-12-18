/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.tacz;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.compat.irons.StaffPodPose;
import com.ripple.bladespell.compat.pod.PodTargeting;
import com.ripple.bladespell.compat.pod.PodWeapons;
import com.ripple.bladespell.network.PodSyncPacket;
import com.ripple.bladespell.task.TaskBladeSpell;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TaCZ 枪械 Pod：未安装铁魔法但安装了永恒枪械工坊时的无人机枪械进程。
 *
 * <p>直接复用 TaCZ 自己的 {@link IGunOperator}（TaCZ 用 Mixin 把 {@code IGunOperator}
 * 注入到所有 {@code LivingEntity}，女仆同样可用），因此枪械的弹匣、口径、射速、配件、
 * 后坐力/散布、换弹、拉栓、过热以及背包弹药消耗都按枪械原始数据结算。
 * 武器放在女仆专属 Curios 槽 {@code bladespell_staff}（{@code podRequireStaffSlot=false} 时回退主手）。
 */
public final class TaczGunPodCaster {

    private static final Map<UUID, GunState> STATES = new ConcurrentHashMap<>();

    private static final int STALE_TICK_WINDOW = 400;
    private static final int SYNC_CAST_INTERVAL = 5;
    private static final int IDLE_SEARCH_INTERVAL = 8;
    private static final int RELOAD_RETRY_TICKS = 10;
    private static final int DIAG_INTERVAL = 60;

    private static final class GunState {
        boolean drawn;
        Item item;
        ResourceLocation gunId;
        boolean aiming;
        long lastSyncTick = Long.MIN_VALUE;
        int lastSentState = -1;
        ItemStack lastSentGun = ItemStack.EMPTY;
        float aimYaw;
        float aimPitch;
        ShootResult lastResult;
        long lastShotTick = Long.MIN_VALUE;
        long nextReloadTryTick = Long.MIN_VALUE;
        long lastDiagTick = Long.MIN_VALUE;
        int shotCount;
    }

    private TaczGunPodCaster() {
    }

    public static boolean isGun(ItemStack stack) {
        return stack != null && !stack.isEmpty() && IGun.getIGunOrNull(stack) != null;
    }

    private static GunState state(EntityMaid maid) {
        GunState s = STATES.computeIfAbsent(maid.getUUID(), k -> new GunState());
        boolean stale = (s.lastSyncTick != Long.MIN_VALUE
                && s.lastSyncTick - maid.tickCount > STALE_TICK_WINDOW)
                || (s.nextReloadTryTick != Long.MIN_VALUE
                && s.nextReloadTryTick - maid.tickCount > STALE_TICK_WINDOW)
                || (s.lastDiagTick != Long.MIN_VALUE
                && s.lastDiagTick - maid.tickCount > STALE_TICK_WINDOW);
        if (stale) {
            s.drawn = false;
            s.item = null;
            s.gunId = null;
            s.aiming = false;
            s.lastSyncTick = Long.MIN_VALUE;
            s.lastSentState = -1;
            s.lastSentGun = ItemStack.EMPTY;
            s.lastResult = null;
            s.lastShotTick = Long.MIN_VALUE;
            s.nextReloadTryTick = Long.MIN_VALUE;
            s.lastDiagTick = Long.MIN_VALUE;
            s.shotCount = 0;
        }
        return s;
    }

    public static void forget(EntityMaid maid) {
        if (maid == null) {
            return;
        }
        STATES.remove(maid.getUUID());
    }

    public static void invalidate(EntityMaid maid) {
        if (maid == null) {
            return;
        }
        STATES.remove(maid.getUUID());
    }

    static boolean tick(EntityMaid maid) {
        if (!Config.POD_ENABLE.get()) {
            GunState old = STATES.get(maid.getUUID());
            if (old != null) {
                old.drawn = false;
                old.aiming = false;
                syncPod(maid, old, PodSyncPacket.STATE_HIDDEN, ItemStack.EMPTY, false);
            }
            return false;
        }

        GunState s = state(maid);
        ItemStack gun = PodWeapons.weaponStack(maid, PodWeapons.Kind.TACZ_GUN);
        IGun iGun = gun.isEmpty() ? null : IGun.getIGunOrNull(gun);
        ResourceLocation gunId = iGun == null ? null : iGun.getGunId(gun);
        if (gun.isEmpty() || iGun == null || gunId == null) {
            s.drawn = false;
            s.item = null;
            s.gunId = null;
            s.aiming = false;
            syncPod(maid, s, PodSyncPacket.STATE_HIDDEN, ItemStack.EMPTY, false);
            return false;
        }

        IGunOperator operator = IGunOperator.fromLivingEntity(maid);
        if (!s.drawn || s.item != gun.getItem() || !Objects.equals(s.gunId, gunId)) {
            operator.draw(() -> PodWeapons.weaponStack(maid, PodWeapons.Kind.TACZ_GUN));
            operator.aim(false);
            s.drawn = true;
            s.item = gun.getItem();
            s.gunId = gunId;
            s.aiming = false;
            s.lastResult = null;
            s.nextReloadTryTick = Long.MIN_VALUE;
            s.shotCount = 0;
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] Pod 枪械就绪：女仆={} 枪械={} 枪械ID={}",
                        maid.getId(), gun.getHoverName().getString(), gunId);
            }
        }

        LivingEntity target = PodTargeting.resolveTarget(maid);
        if (target == null) {
            if (s.aiming) {
                operator.aim(false);
                s.aiming = false;
            }
            syncPod(maid, s, PodSyncPacket.STATE_IDLE, gun, false);
            return false;
        }

        updateAim(maid, s, target);
        if (!s.aiming) {
            operator.aim(true);
            s.aiming = true;
        }
        if (!maid.hasLineOfSight(target)) {
            syncPod(maid, s, PodSyncPacket.STATE_CASTING, gun, false);
            return false;
        }

        ShooterDataHolder holder = operator.getDataHolder();
        long elapsed = System.currentTimeMillis() - holder.baseTimestamp;
        ShootResult result = operator.shoot(() -> s.aimPitch, () -> s.aimYaw, elapsed);
        handleResult(maid, s, operator, gun, target, result);
        syncPod(maid, s, PodSyncPacket.STATE_CASTING, gun, false);
        return result == ShootResult.SUCCESS;
    }

    private static void handleResult(EntityMaid maid, GunState s, IGunOperator operator,
                                     ItemStack gun, LivingEntity target, ShootResult result) {
        switch (result) {
            case SUCCESS -> {
                s.shotCount++;
                s.lastShotTick = maid.tickCount;
                if (Config.DEBUG.get() && (s.shotCount == 1 || s.shotCount % 10 == 0)) {
                    BladeSpellMod.LOGGER.info("[剑咒] Pod 枪械射击：女仆={} 枪械={} 目标={} 累计={}发",
                            maid.getId(), gun.getHoverName().getString(), target.getId(), s.shotCount);
                }
            }
            case NO_AMMO -> {
                if (s.nextReloadTryTick == Long.MIN_VALUE || maid.tickCount >= s.nextReloadTryTick) {
                    operator.reload();
                    s.nextReloadTryTick = (long) maid.tickCount + RELOAD_RETRY_TICKS;
                    diag(maid, s, gun, "无弹，尝试装填");
                }
            }
            case NEED_BOLT -> operator.bolt();
            case NOT_DRAW -> operator.draw(() -> PodWeapons.weaponStack(maid, PodWeapons.Kind.TACZ_GUN));
            default -> {
                if (result != s.lastResult) {
                    diag(maid, s, gun, "射击返回=" + result);
                }
            }
        }
        s.lastResult = result;
    }

    private static void updateAim(EntityMaid maid, GunState s, LivingEntity target) {
        Vec3 aimPoint = StaffPodPose.aimPoint(maid, target);
        float[] angles = StaffPodPose.aimAngles(maid, aimPoint);
        s.aimYaw = angles[0];
        s.aimPitch = angles[1];
    }

    private static void diag(EntityMaid maid, GunState s, ItemStack gun, String reason) {
        if (!Config.DEBUG.get()) {
            return;
        }
        if (s.lastDiagTick != Long.MIN_VALUE && maid.tickCount - s.lastDiagTick < DIAG_INTERVAL) {
            return;
        }
        s.lastDiagTick = maid.tickCount;
        BladeSpellMod.LOGGER.info("[剑咒] Pod 枪械待命：女仆={} 枪械={} 原因={} 弹匣={} 目标={}",
                maid.getId(), gun.getHoverName().getString(), reason,
                IGun.getIGunOrNull(gun) == null ? -1 : IGun.getIGunOrNull(gun).getCurrentAmmoCount(gun),
                maid.getTarget() == null ? "null" : maid.getTarget().getId());
    }

    // ---------------------------------------------------------------- 客户端同步

    private static void syncPod(EntityMaid maid, GunState s, int state, ItemStack gun, boolean force) {
        ItemStack safeGun = gun == null ? ItemStack.EMPTY : gun;
        boolean stateChanged = state != s.lastSentState || !ItemStack.matches(safeGun, s.lastSentGun);
        long now = maid.tickCount;
        boolean castUpdate = state == PodSyncPacket.STATE_CASTING
                && (s.lastSyncTick == Long.MIN_VALUE || now - s.lastSyncTick >= SYNC_CAST_INTERVAL);
        if (!force && !stateChanged && !castUpdate) {
            return;
        }
        s.lastSentState = state;
        s.lastSentGun = safeGun.isEmpty() ? ItemStack.EMPTY : safeGun.copy();
        s.lastSyncTick = now;
        PodSyncPacket.send(maid, safeGun, state, s.aimYaw, s.aimPitch);
    }

    public static void syncToPlayer(ServerPlayer player, EntityMaid maid) {
        if (player == null || maid == null || !TaskBladeSpell.isBladeSpellTask(maid)) {
            return;
        }
        if (!Config.POD_ENABLE.get()) {
            PodSyncPacket.sendTo(player, maid.getId(), ItemStack.EMPTY,
                    PodSyncPacket.STATE_HIDDEN, 0.0F, 0.0F);
            return;
        }
        ItemStack gun = PodWeapons.weaponStack(maid, PodWeapons.Kind.TACZ_GUN);
        if (gun.isEmpty()) {
            PodSyncPacket.sendTo(player, maid.getId(), ItemStack.EMPTY,
                    PodSyncPacket.STATE_HIDDEN, 0.0F, 0.0F);
            return;
        }
        GunState s = STATES.get(maid.getUUID());
        boolean aiming = s != null && s.drawn && maid.getTarget() != null && maid.getTarget().isAlive();
        float yaw = 0.0F;
        float pitch = 0.0F;
        if (aiming) {
            yaw = s.aimYaw;
            pitch = s.aimPitch;
        } else {
            LivingEntity target = maid.getTarget();
            if (target != null && target.isAlive()) {
                float[] angles = StaffPodPose.aimAngles(maid, StaffPodPose.aimPoint(maid, target));
                yaw = angles[0];
                pitch = angles[1];
            }
        }
        PodSyncPacket.sendTo(player, maid.getId(), gun,
                aiming ? PodSyncPacket.STATE_CASTING : PodSyncPacket.STATE_IDLE, yaw, pitch);
    }
}