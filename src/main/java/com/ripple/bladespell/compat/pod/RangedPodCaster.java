/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.pod;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.compat.irons.StaffPodPose;
import com.ripple.bladespell.network.PodSyncPacket;
import com.ripple.bladespell.task.TaskBladeSpell;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 弓/弩 Pod：未安装铁魔法与 TaCZ 时的无人机攻击进程。
 *
 * <p>专属槽里的弓或弩悬停在女仆右肩后上方，自动索敌、拉弓/上弦并射出箭矢。
 * 识别原版弓弩附魔：力量（Power）、冲击（Punch）、火矢（Flame）、无限（Infinity）、
 * 多重射击（Multishot）、穿透（Piercing）、快速装填（Quick Charge），以及可选的耐久消耗（Unbreaking）。
 * 箭矢从女仆可用背包（含饰品/背包栏）消耗；无限附魔仍要求背包里至少有一支箭。
 */
public final class RangedPodCaster {

    private static final Map<UUID, PodState> STATES = new ConcurrentHashMap<>();

    /** 实体重载后 tickCount 归零：超过这个窗口的排程视为旧世界数据。 */
    private static final int STALE_TICK_WINDOW = 400;

    private static final int IDLE_SEARCH_INTERVAL = 8;
    private static final int NO_AMMO_RETRY_INTERVAL = 20;

    private static final class PodState {
        boolean drawing;
        int drawStartTick;
        LivingEntity drawTarget;
        long nextAttackTick;
        long lastSyncTick = Long.MIN_VALUE;
        int lastSentState = -1;
        ItemStack lastSentWeapon = ItemStack.EMPTY;
        ItemStack weaponCache = ItemStack.EMPTY;
        float aimYaw;
        float aimPitch;
        long lastNoAmmoLogTick = Long.MIN_VALUE;
        long lastDiagTick = Long.MIN_VALUE;
    }

    private RangedPodCaster() {
    }

    private static PodState state(EntityMaid maid) {
        PodState s = STATES.computeIfAbsent(maid.getUUID(), k -> new PodState());
        boolean stale = (s.nextAttackTick > 0 && s.nextAttackTick - maid.tickCount > STALE_TICK_WINDOW)
                || (s.drawing && s.drawStartTick - maid.tickCount > STALE_TICK_WINDOW)
                || (s.lastSyncTick != Long.MIN_VALUE && s.lastSyncTick - maid.tickCount > STALE_TICK_WINDOW);
        if (stale) {
            s.drawing = false;
            s.drawStartTick = 0;
            s.drawTarget = null;
            s.nextAttackTick = 0L;
            s.lastSyncTick = Long.MIN_VALUE;
            s.lastSentState = -1;
            s.lastSentWeapon = ItemStack.EMPTY;
            s.weaponCache = ItemStack.EMPTY;
            s.lastNoAmmoLogTick = Long.MIN_VALUE;
            s.lastDiagTick = Long.MIN_VALUE;
        }
        return s;
    }

    public static void forget(EntityMaid maid) {
        if (maid == null) {
            return;
        }
        PodState s = STATES.remove(maid.getUUID());
        if (s != null) {
            s.drawing = false;
            s.drawTarget = null;
            s.weaponCache = ItemStack.EMPTY;
        }
    }

    /** 专属槽/主手武器变化时让客户端同步和拉弓状态立刻重置，下一 tick 重发。 */
    public static void invalidate(EntityMaid maid) {
        if (maid == null) {
            return;
        }
        PodState s = STATES.get(maid.getUUID());
        if (s != null) {
            s.drawing = false;
            s.drawStartTick = 0;
            s.drawTarget = null;
            s.lastSentState = -1;
            s.lastSentWeapon = ItemStack.EMPTY;
            s.weaponCache = ItemStack.EMPTY;
        }
    }

    static boolean tick(EntityMaid maid) {
        if (!Config.POD_ENABLE.get()) {
            PodState old = STATES.get(maid.getUUID());
            if (old != null) {
                old.drawing = false;
                old.drawTarget = null;
                syncPod(maid, old, PodSyncPacket.STATE_HIDDEN, ItemStack.EMPTY, false);
            }
            return false;
        }

        PodState s = state(maid);
        ItemStack weapon = PodWeapons.weaponStack(maid, PodWeapons.Kind.RANGED);
        if (weapon.isEmpty()) {
            s.drawing = false;
            s.drawStartTick = 0;
            s.drawTarget = null;
            s.weaponCache = ItemStack.EMPTY;
            syncPod(maid, s, PodSyncPacket.STATE_HIDDEN, ItemStack.EMPTY, false);
            return false;
        }
        if (!ItemStack.isSameItemSameTags(weapon, s.weaponCache)) {
            // 武器被换掉/附魔变化时中断拉弓，避免用旧武器状态把箭射出去
            s.drawing = false;
            s.drawStartTick = 0;
            s.drawTarget = null;
            s.weaponCache = weapon.copy();
        }

        if (s.drawing) {
            LivingEntity target = s.drawTarget;
            if (!PodTargeting.validTarget(maid, target)) {
                s.drawing = false;
                s.drawStartTick = 0;
                s.drawTarget = null;
                syncPod(maid, s, PodSyncPacket.STATE_IDLE, weapon, false);
                return false;
            }
            updateAim(maid, s, target);
            syncPod(maid, s, PodSyncPacket.STATE_CASTING, weapon, false);
            int charge = chargeTicks(weapon);
            if (maid.tickCount - s.drawStartTick >= charge) {
                boolean fired = fire(maid, weapon, target);
                s.drawing = false;
                s.drawStartTick = 0;
                s.drawTarget = null;
                int baseInterval = Math.max(4, Config.POD_CAST_INTERVAL.get());
                int cycle = Math.max(baseInterval, charge + 4);
                s.nextAttackTick = fired
                        ? (long) (maid.tickCount - charge) + cycle
                        : (long) maid.tickCount + baseInterval;
                syncPod(maid, s, PodSyncPacket.STATE_IDLE, weapon, false);
                return fired;
            }
            return true;
        }

        if (maid.tickCount < s.nextAttackTick) {
            syncPod(maid, s, PodSyncPacket.STATE_IDLE, weapon, false);
            return false;
        }

        LivingEntity target = PodTargeting.resolveTarget(maid);
        if (target == null) {
            syncPod(maid, s, PodSyncPacket.STATE_IDLE, weapon, false);
            s.nextAttackTick = (long) maid.tickCount + IDLE_SEARCH_INTERVAL;
            return false;
        }
        if (!PodTargeting.validTarget(maid, target)) {
            syncPod(maid, s, PodSyncPacket.STATE_IDLE, weapon, false);
            s.nextAttackTick = (long) maid.tickCount + IDLE_SEARCH_INTERVAL;
            return false;
        }

        if (findAmmoSlot(maid) < 0) {
            if (Config.DEBUG.get() && (s.lastNoAmmoLogTick == Long.MIN_VALUE
                    || maid.tickCount - s.lastNoAmmoLogTick >= 200)) {
                s.lastNoAmmoLogTick = maid.tickCount;
                BladeSpellMod.LOGGER.info("[剑咒] Pod 弓弩待命：女仆={} 武器={} 缺少箭矢",
                        maid.getId(), weapon.getHoverName().getString());
            }
            syncPod(maid, s, PodSyncPacket.STATE_IDLE, weapon, false);
            s.nextAttackTick = (long) maid.tickCount + NO_AMMO_RETRY_INTERVAL;
            return false;
        }

        // 起手拉弓/上弦：先进入 CASTING 让渲染层朝目标倾转
        s.drawing = true;
        s.drawStartTick = maid.tickCount;
        s.drawTarget = target;
        updateAim(maid, s, target);
        if (weapon.is(net.minecraft.world.item.Items.CROSSBOW)) {
            playSound(maid, net.minecraft.sounds.SoundEvents.CROSSBOW_LOADING_START, 0.8F, 1.0F);
        }
        syncPod(maid, s, PodSyncPacket.STATE_CASTING, weapon, true);
        if (Config.DEBUG.get() && (s.lastDiagTick == Long.MIN_VALUE
                || maid.tickCount - s.lastDiagTick >= 100)) {
            s.lastDiagTick = maid.tickCount;
            BladeSpellMod.LOGGER.info("[剑咒] Pod 弓弩起手：女仆={} 武器={} 弓弩={} tick 目标={}",
                    maid.getId(), weapon.getHoverName().getString(), chargeTicks(weapon), target.getId());
        }
        return true;
    }

    private static void updateAim(EntityMaid maid, PodState s, LivingEntity target) {
        Vec3 aimPoint = StaffPodPose.aimPoint(maid, target);
        float[] angles = StaffPodPose.aimAngles(maid, aimPoint);
        s.aimYaw = angles[0];
        s.aimPitch = angles[1];
    }

    private static int chargeTicks(ItemStack weapon) {
        if (weapon.is(net.minecraft.world.item.Items.CROSSBOW)) {
            int quickCharge = net.minecraft.world.item.enchantment.EnchantmentHelper
                    .getItemEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.QUICK_CHARGE, weapon);
            return Math.max(5, 25 - 5 * quickCharge);
        }
        return 20;
    }

    private static int findAmmoSlot(EntityMaid maid) {
        try {
            net.minecraftforge.items.IItemHandler inv = maid.getAvailableInv(true);
            for (int i = 0; i < inv.getSlots(); i++) {
                ItemStack stack = inv.getStackInSlot(i);
                if (isArrow(stack)) {
                    return i;
                }
            }
        } catch (RuntimeException ignored) {
            // 背包尚未挂上，下一轮再试
        }
        return -1;
    }

    private static boolean isArrow(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && (stack.is(net.minecraft.world.item.Items.ARROW)
                || stack.is(net.minecraft.world.item.Items.SPECTRAL_ARROW)
                || stack.is(net.minecraft.world.item.Items.TIPPED_ARROW));
    }

    private static boolean fire(EntityMaid maid, ItemStack weapon, LivingEntity target) {
        net.minecraftforge.items.IItemHandler inv;
        try {
            inv = maid.getAvailableInv(true);
        } catch (RuntimeException ignored) {
            return false;
        }
        int ammoSlot = -1;
        for (int i = 0; i < inv.getSlots(); i++) {
            if (isArrow(inv.getStackInSlot(i))) {
                ammoSlot = i;
                break;
            }
        }
        if (ammoSlot < 0) {
            return false;
        }
        int power = ench(weapon, net.minecraft.world.item.enchantment.Enchantments.POWER_ARROWS);
        int punch = ench(weapon, net.minecraft.world.item.enchantment.Enchantments.PUNCH_ARROWS);
        int flame = ench(weapon, net.minecraft.world.item.enchantment.Enchantments.FLAMING_ARROWS);
        int infinity = ench(weapon, net.minecraft.world.item.enchantment.Enchantments.INFINITY_ARROWS);
        int multishot = ench(weapon, net.minecraft.world.item.enchantment.Enchantments.MULTISHOT);
        int piercing = ench(weapon, net.minecraft.world.item.enchantment.Enchantments.PIERCING);
        boolean isCrossbow = weapon.is(net.minecraft.world.item.Items.CROSSBOW);
        boolean useInfinity = !isCrossbow && infinity > 0;

        // 先确认瞄准方向有效再扣箭：方向退化时直接退回，不能把箭白白消耗掉
        Vec3 aimPoint = StaffPodPose.aimPoint(maid, target);
        Vec3 start = StaffPodPose.tip(maid, aimPoint);
        Vec3 aim = aimPoint.subtract(start);
        if (aim.lengthSqr() < 1.0E-8D) {
            return false;
        }
        Vec3 baseDir = aim.normalize();

        ItemStack arrowItem;
        if (useInfinity) {
            arrowItem = inv.getStackInSlot(ammoSlot).copy();
        } else {
            arrowItem = inv.extractItem(ammoSlot, 1, false);
            if (arrowItem.isEmpty()) {
                return false;
            }
        }

        double speed = isCrossbow ? 3.15D : 3.0D;
        int[] offsets = isCrossbow && multishot > 0 ? new int[]{-10, 0, 10} : new int[]{0};
        for (int offset : offsets) {
            Vec3 dir = rotateY(baseDir, offset);
            net.minecraft.world.entity.projectile.Arrow arrow =
                    new net.minecraft.world.entity.projectile.Arrow(maid.level(), maid);
            arrow.setPos(start.x, start.y, start.z);
            arrow.setEffectsFromItem(arrowItem);
            arrow.shoot(dir.x, dir.y, dir.z, (float) speed, 0.0F);
            double baseDamage = 2.0D;
            if (power > 0) {
                baseDamage += power * 0.5D + 0.5D;
            }
            if (arrowItem.is(net.minecraft.world.item.Items.SPECTRAL_ARROW)) {
                baseDamage += 2.0D;
            }
            arrow.setBaseDamage(baseDamage);
            if (punch > 0) {
                arrow.setKnockback(punch);
            }
            if (flame > 0) {
                arrow.setSecondsOnFire(100);
            }
            if (piercing > 0) {
                arrow.setPierceLevel((byte) piercing);
            }
            maid.level().addFreshEntity(arrow);
        }
        playSound(maid, isCrossbow
                ? net.minecraft.sounds.SoundEvents.CROSSBOW_SHOOT
                : net.minecraft.sounds.SoundEvents.ARROW_SHOOT, 1.0F, 1.0F);

        if (Config.POD_RANGED_DURABILITY.get()) {
            int unbreaking = ench(weapon, net.minecraft.world.item.enchantment.Enchantments.UNBREAKING);
            boolean skipDamage = unbreaking > 0 && maid.getRandom().nextInt(unbreaking + 1) > 0;
            if (!skipDamage) {
                weapon.hurtAndBreak(1, maid, e -> {
                });
            }
        }
        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] Pod 弓弩射击：女仆={} 武器={} 力量={} 冲击={} 火矢={} 无限={} "
                            + "多重={} 穿透={} 目标={}",
                    maid.getId(), weapon.getHoverName().getString(), power, punch, flame > 0, useInfinity,
                    multishot > 0, piercing, target.getId());
        }
        return true;
    }

    private static int ench(ItemStack stack, net.minecraft.world.item.enchantment.Enchantment enchantment) {
        return net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
    }

    private static Vec3 rotateY(Vec3 vec, double degrees) {
        if (degrees == 0.0D) {
            return vec;
        }
        double rad = Math.toRadians(degrees);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        return new Vec3(vec.x * cos - vec.z * sin, vec.y, vec.x * sin + vec.z * cos);
    }

    private static void playSound(EntityMaid maid, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        maid.level().playSound(null, maid.getX(), maid.getY(), maid.getZ(), sound,
                net.minecraft.sounds.SoundSource.PLAYERS, volume, pitch);
    }

    // ---------------------------------------------------------------- 客户端同步

    private static void syncPod(EntityMaid maid, PodState s, int state, ItemStack weapon, boolean force) {
        ItemStack safeWeapon = weapon == null ? ItemStack.EMPTY : weapon;
        boolean stateChanged = state != s.lastSentState
                || !ItemStack.matches(safeWeapon, s.lastSentWeapon);
        long now = maid.tickCount;
        boolean castUpdate = state == PodSyncPacket.STATE_CASTING
                && (s.lastSyncTick == Long.MIN_VALUE || now - s.lastSyncTick >= 5);
        if (!force && !stateChanged && !castUpdate) {
            return;
        }
        s.lastSentState = state;
        s.lastSentWeapon = safeWeapon.isEmpty() ? ItemStack.EMPTY : safeWeapon.copy();
        s.lastSyncTick = now;
        PodSyncPacket.send(maid, safeWeapon, state, s.aimYaw, s.aimPitch);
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
        ItemStack weapon = PodWeapons.weaponStack(maid, PodWeapons.Kind.RANGED);
        if (weapon.isEmpty()) {
            PodSyncPacket.sendTo(player, maid.getId(), ItemStack.EMPTY,
                    PodSyncPacket.STATE_HIDDEN, 0.0F, 0.0F);
            return;
        }
        PodState s = STATES.get(maid.getUUID());
        boolean casting = s != null && s.drawing;
        float yaw = 0.0F;
        float pitch = 0.0F;
        if (casting) {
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
        PodSyncPacket.sendTo(player, maid.getId(), weapon,
                casting ? PodSyncPacket.STATE_CASTING : PodSyncPacket.STATE_IDLE, yaw, pitch);
    }
}