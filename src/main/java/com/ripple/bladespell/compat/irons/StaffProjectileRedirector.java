/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.irons;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.Config;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 把铁魔法在 {@code onCast} 中刚生成的投射物改道到法杖尖端。
 *
 * <p>为什么不改 {@code Entity#getEyePosition}：那会连带影响所有射线检测和瞄准判定。
 * 这里只在服务端同步捕获 {@code spell.onCast(...)} 期间新加入世界的投射物：
 * 归属是这只女仆（或 owner 为空的法术弹）且初始位置就在女仆身边时，
 * 把位置挪到法杖尖端并沿「尖端 → 瞄准点」重设速度方向（保留原速度大小）。
 *
 * <p>连续光束类法术（虹吸射线等）不是实体投射物，第一版不改起点。
 * 本类不引用 {@code io.redspace.*} 类型，没有铁魔法时也不会被注册。
 */
public final class StaffProjectileRedirector {

    private static final ThreadLocal<Capture> ACTIVE = new ThreadLocal<>();

    /** 单次施法最多改道这么多个投射物，避免某个法术生成弹幕时无限拦截。 */
    private static final int MAX_CAPTURE_PER_CAST = 16;

    /** owner 匹配时的位置护栏：投射物必须离女仆足够近，避免误伤召唤/远程生成的法术弹。 */
    private static final double OWNED_GUARD_DISTANCE = 3.5D;
    /** owner 为空时的位置护栏。 */
    private static final double LOOSE_GUARD_DISTANCE = 2.5D;

    private static final class Capture {
        final EntityMaid maid;
        final Vec3 tip;
        final Vec3 aimPoint;
        int captured;

        Capture(EntityMaid maid, Vec3 tip, Vec3 aimPoint) {
            this.maid = maid;
            this.tip = tip;
            this.aimPoint = aimPoint;
        }
    }

    private StaffProjectileRedirector() {
    }

    /** 在 {@code spell.onCast(...)} 调用前开启捕获；必须与 {@link #end()} 成对。 */
    public static void begin(EntityMaid maid, Vec3 tip, Vec3 aimPoint) {
        if (maid == null || maid.level().isClientSide || !Config.POD_BIND_PROJECTILE_ORIGIN.get()) {
            return;
        }
        ACTIVE.set(new Capture(maid, tip, aimPoint));
    }

    public static void end() {
        ACTIVE.remove();
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide) {
            return;
        }
        Capture capture = ACTIVE.get();
        if (capture == null || capture.captured >= MAX_CAPTURE_PER_CAST) {
            return;
        }
        Entity entity = event.getEntity();
        if (!(entity instanceof Projectile projectile)) {
            return;
        }
        EntityMaid maid = capture.maid;
        if (maid == null || maid.isRemoved() || maid.level() != event.getLevel()) {
            return;
        }
        Entity owner = projectile.getOwner();
        if (owner != null && owner != maid) {
            return;
        }
        double guard = owner == null ? LOOSE_GUARD_DISTANCE : OWNED_GUARD_DISTANCE;
        if (projectile.position().distanceToSqr(maid.getEyePosition()) > guard * guard) {
            return;
        }

        Vec3 tip = capture.tip;
        Vec3 aimPoint = capture.aimPoint;
        Vec3 aim = aimPoint.subtract(tip);
        double aimLength = aim.length();
        if (aimLength < 1.0E-4D) {
            return;
        }
        Vec3 unit = aim.scale(1.0D / aimLength);

        double oldSpeed = projectile.getDeltaMovement().length();
        projectile.setPos(tip.x, tip.y, tip.z);
        projectile.setOldPosAndRot();
        if (oldSpeed > 1.0E-4D) {
            projectile.setDeltaMovement(unit.scale(oldSpeed));
        }
        float yaw = (float) (Mth.atan2(unit.x, unit.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (-(Mth.atan2(unit.y,
                Math.sqrt(unit.x * unit.x + unit.z * unit.z)) * Mth.RAD_TO_DEG));
        projectile.setYRot(yaw);
        projectile.setXRot(pitch);
        projectile.yRotO = yaw;
        projectile.xRotO = pitch;
        capture.captured++;

        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] Pod投射物改道：女仆={} 投射物={} 原速度={} 尖端=({},{},{})",
                    maid.getId(), projectile.getType(),
                    String.format("%.2f", oldSpeed),
                    String.format("%.2f", tip.x), String.format("%.2f", tip.y), String.format("%.2f", tip.z));
        }
    }
}