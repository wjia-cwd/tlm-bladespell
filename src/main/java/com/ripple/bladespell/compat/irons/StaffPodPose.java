/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.irons;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.Config;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 法杖 Pod 的共享位姿计算：服务端改投射物起点/同步朝向与客户端渲染共用同一套公式。
 *
 * <p>坐标约定与女仆 Gecko 模型空间一致：模型局部 +X = 女仆右侧，+Y = 上，+Z = 身后
 * （TLM 的背包锚点也是 +Z 向后）。{@link #HOVER_RIGHT}/{@link #HOVER_UP}/{@link #HOVER_BACK}
 * 是相对女仆脚底中心（也是模型腰部/背包骨锚点附近）的偏移。
 */
public final class StaffPodPose {

    /** 悬停点在女仆右侧的距离（格） */
    public static final double HOVER_RIGHT = 0.34D;
    /** 悬停点在脚底以上的高度（格） */
    public static final double HOVER_UP = 1.15D;
    /** 悬停点在女仆身后的距离（格） */
    public static final double HOVER_BACK = 0.18D;

    /** 法杖尖端相对悬停点沿瞄准方向前移的基础距离（格），再乘 podScale。 */
    public static final double TIP_FORWARD = 0.45D;

    private StaffPodPose() {
    }

    /** 女仆右肩后上方的法杖悬浮点（世界坐标）。 */
    public static Vec3 hoverPoint(EntityMaid maid) {
        float yaw = maid.yBodyRot * Mth.DEG_TO_RAD;
        float sin = Mth.sin(yaw);
        float cos = Mth.cos(yaw);
        // 模型局部 +X（右）→ 世界 (-cos, 0, -sin)；局部 +Z（后）→ 世界 (sin, 0, -cos)
        double rightX = -cos;
        double rightZ = -sin;
        double backX = sin;
        double backZ = -cos;
        return new Vec3(
                maid.getX() + rightX * HOVER_RIGHT + backX * HOVER_BACK,
                maid.getY() + HOVER_UP,
                maid.getZ() + rightZ * HOVER_RIGHT + backZ * HOVER_BACK
        );
    }

    /** 法杖尖端位置：从悬停点朝瞄准点前移，距离随 podScale 等比缩放。 */
    public static Vec3 tip(EntityMaid maid, Vec3 aimPoint) {
        Vec3 hover = hoverPoint(maid);
        Vec3 delta = aimPoint.subtract(hover);
        double length = delta.length();
        if (length < 1.0E-4D) {
            return hover;
        }
        double forward = TIP_FORWARD * Config.POD_SCALE.get();
        return hover.add(delta.scale(forward / length));
    }

    /** 瞄准点：有目标取目标包围盒中心，否则沿女仆视线取 16 格远点。 */
    public static Vec3 aimPoint(EntityMaid maid, LivingEntity target) {
        if (target != null && target.isAlive()) {
            return new Vec3(target.getX(),
                    target.getY() + target.getBbHeight() * 0.5D,
                    target.getZ());
        }
        return maid.getEyePosition().add(maid.getLookAngle().scale(16.0D));
    }

    /** 以悬停点为起点的瞄准偏航/俯仰（度，Minecraft 约定）。 */
    public static float[] aimAngles(EntityMaid maid, Vec3 aimPoint) {
        Vec3 delta = aimPoint.subtract(hoverPoint(maid));
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) (Mth.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) (-(Mth.atan2(delta.y, horizontal) * Mth.RAD_TO_DEG));
        return new float[]{yaw, pitch};
    }
}