/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.client;

import com.ripple.bladespell.BladeSpellMod;
import jp.nyatla.nymmd.MmdException;
import jp.nyatla.nymmd.MmdMotionPlayerGL2;
import jp.nyatla.nymmd.MmdPmdModelMc;
import jp.nyatla.nymmd.MmdVmdMotionMc;
import mods.flammpfeil.slashblade.client.renderer.model.BladeMotionManager;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.util.TimeValueHelper;
import mods.flammpfeil.slashblade.util.VectorHelper;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 拔刀剑原生 {@code ComboState.getMotionLoc()} 动作采样（单持 / 双持非双刀状态共用）。
 *
 * <p>2.1.4 之前双持只认双刃重铸的 {@code dual_*} VMD；单持和 SA / 次元斩这类没有双刀对应项的
 * 状态解析不到动作。2.2.0 曾尝试用 {@code slashblade:model/pa/alex.pmd} 的左右手臂骨骼采样，
 * 但拔刀剑原生的 {@code combostate/motion.vmd} 是 {@code bladeholder.pmd} 模型的刀架动画，
 * 没有 {@code right arm} / {@code left arm} 骨骼，导致所有原生状态增量恒为 0。
 *
 * <p>2.2.2 改为与拔刀剑 {@code LayerMainBlade} / True POWER of Maid 一致：加载
 * {@code slashblade:model/bladeholder.pmd}，采样 {@code hardpointA} 刀身骨骼在当前帧相对
 * 连段起始帧的变换增量，交给刀身矩阵使用——女仆手臂仍走 TLM 的通用挥手，不改 Gecko 骨骼。
 *
 * <p>输出约定：{@code [0..2]=旋转 XYZ（度，与渲染层 rotationDegrees 一致）}、
 * {@code [3..5]=位移 XYZ（MMD 模型单位，仅探针使用，渲染层不吃平移）}。
 */
public final class SlashMotionSampler {

    private static final ResourceLocation BLADE_HOLDER_MODEL =
            new ResourceLocation("slashblade", "model/bladeholder.pmd");
    private static final String HARDPOINT_BONE = "hardpointA";

    private static final float[] MATRIX_BUF = new float[16];
    private static final Matrix4f ORIGIN_MATRIX = new Matrix4f();
    private static final Matrix4f CURRENT_MATRIX = new Matrix4f();
    private static final Matrix4f RELATIVE_MATRIX = new Matrix4f();
    private static final Quaternionf RELATIVE_QUAT = new Quaternionf();
    private static final Quaterniond EULER_QUAT = new Quaterniond();
    private static final Vector3d EULER = new Vector3d();
    private static final Vector3f TRANSLATION = new Vector3f();
    private static final AtomicBoolean WARNED = new AtomicBoolean();

    private static MmdMotionPlayerGL2 motionPlayer;
    private static boolean initFailed;
    /** 模型加载后 hardpointA 骨骼索引固定，缓存起来避免每帧按名字重复查找。 */
    private static int hardpointIndex = -1;

    private SlashMotionSampler() {
    }

    /** 这个连段状态是否挂着拔刀剑原生 VMD。none/standby 是站姿空动作，不算真实出刀动作。 */
    public static boolean supports(ComboState combo) {
        return combo != null
                && combo != ComboStateRegistry.NONE.get()
                && combo != ComboStateRegistry.STANDBY.get()
                && combo.getMotionLoc() != null;
    }

    /**
     * 采样当前帧相对连段起始帧的刀身增量，同时写进两个 float[6]：
     * {@code [0..2]=旋转 XYZ（度）}、{@code [3..5]=位移 XYZ}。
     *
     * <p>BladeHolder 的 {@code hardpointA} 是单把刀的骨骼，不存在左右臂区分；主手和副手
     * 单独采样原生动作时都拿同一份刀身增量，因此两个数组写入相同结果，调用方按手取用。
     *
     * @return 采样成功返回 true；失败时不改动数组
     */
    public static boolean sampleDeltas(ComboState combo, double elapsedMs, float[] right, float[] left) {
        // 与 DualMotionSampler 相同：调用方复用数组，先清零，避免某一侧缺数据时残留上一帧
        for (int i = 0; i < 6; i++) {
            right[i] = 0.0F;
            left[i] = 0.0F;
        }
        MmdMotionPlayerGL2 player = getMotionPlayer();
        if (player == null || combo == null) {
            return false;
        }
        ResourceLocation motionLoc = combo.getMotionLoc();
        if (motionLoc == null) {
            return false;
        }
        MmdVmdMotionMc motion = BladeMotionManager.getInstance().getMotion(motionLoc);
        if (motion == null) {
            return false;
        }

        double maxSeconds = TimeValueHelper.getMSecFromFrames(motion.getMaxFrame());
        double start = TimeValueHelper.getMSecFromFrames(combo.getStartFrame());
        double end = TimeValueHelper.getMSecFromFrames(combo.getEndFrame());
        double span = Math.min(maxSeconds, Math.abs(end - start));
        double relative = elapsedMs;
        if (span > 0.0D) {
            if (combo.getLoop()) {
                relative %= span;
            }
            relative = Math.max(0.0D, Math.min(span, relative));
        } else {
            relative = 0.0D;
        }

        if (!sampleAt(player, motion, start, ORIGIN_MATRIX)) {
            return false;
        }
        if (!sampleAt(player, motion, start + relative, CURRENT_MATRIX)) {
            return false;
        }

        // 相对变换放在连段起始帧的局部坐标里：M(origin)^-1 * M(current)
        RELATIVE_MATRIX.set(ORIGIN_MATRIX).invert().mul(CURRENT_MATRIX);
        RELATIVE_MATRIX.getNormalizedRotation(RELATIVE_QUAT);
        EULER_QUAT.set(RELATIVE_QUAT.x, RELATIVE_QUAT.y, RELATIVE_QUAT.z, RELATIVE_QUAT.w).normalize();
        quaternionToEulerZyx(EULER_QUAT, EULER);
        RELATIVE_MATRIX.getTranslation(TRANSLATION);

        // 与旧 alex.pmd 手臂采样保持同样的轴符号约定，但换算成度（渲染层 rotationDegrees 吃度）
        float rotX = (float) Math.toDegrees(-EULER.x);
        float rotY = (float) Math.toDegrees(EULER.y);
        float rotZ = (float) Math.toDegrees(-EULER.z);
        float posX = TRANSLATION.x * 2.0F;
        float posY = TRANSLATION.y * 2.0F * -1.0F;
        float posZ = TRANSLATION.z * 2.0F;
        for (int i = 0; i < 6; i++) {
            right[i] = 0.0F;
        }
        right[0] = rotX;
        right[1] = rotY;
        right[2] = rotZ;
        right[3] = posX;
        right[4] = posY;
        right[5] = posZ;
        System.arraycopy(right, 0, left, 0, 6);
        return true;
    }

    private static boolean sampleAt(MmdMotionPlayerGL2 player, MmdVmdMotionMc motion, double time,
                                    Matrix4f outMatrix) {
        try {
            player.setVmd(motion);
            player.updateMotion((float) time);
        } catch (MmdException | RuntimeException e) {
            if (WARNED.compareAndSet(false, true)) {
                BladeSpellMod.LOGGER.warn("[剑咒] 拔刀剑 VMD 采样失败（后续同类不再刷屏）：{}", e.toString());
            }
            return false;
        }
        int idx = hardpointIndex;
        if (idx < 0) {
            return false;
        }
        player._skinning_mat[idx].getValue(MATRIX_BUF);
        outMatrix.set(VectorHelper.matrix4fFromArray(MATRIX_BUF));
        return true;
    }

    private static void quaternionToEulerZyx(Quaterniond quaternion, Vector3d dest) {
        double wx = quaternion.w * quaternion.x;
        double wy = quaternion.w * quaternion.y;
        double wz = quaternion.w * quaternion.z;
        double xx = quaternion.x * quaternion.x;
        double xy = quaternion.x * quaternion.y;
        double xz = quaternion.x * quaternion.z;
        double yy = quaternion.y * quaternion.y;
        double yz = quaternion.y * quaternion.z;
        double zz = quaternion.z * quaternion.z;
        double m00 = 1.0 - 2.0 * (yy + zz);
        double m01 = 2.0 * (xy + wz);
        double m02 = 2.0 * (xz - wy);
        double m12 = 2.0 * (yz + wx);
        double m22 = 1.0 - 2.0 * (xx + yy);
        dest.set(
                Math.atan2(m12, m22),
                Math.asin(Math.max(-1.0, Math.min(1.0, -m02))),
                Math.atan2(m01, m00));
    }

    private static MmdMotionPlayerGL2 getMotionPlayer() {
        if (motionPlayer == null && !initFailed) {
            try {
                MmdMotionPlayerGL2 player = new MmdMotionPlayerGL2();
                player.setPmd(new MmdPmdModelMc(BLADE_HOLDER_MODEL));
                hardpointIndex = player.getBoneIndexByName(HARDPOINT_BONE);
                motionPlayer = player;
            } catch (MmdException | IOException | RuntimeException e) {
                initFailed = true;
                if (WARNED.compareAndSet(false, true)) {
                    BladeSpellMod.LOGGER.warn("[剑咒] 拔刀剑 VMD 骨架加载失败：{}", e.toString());
                }
            }
        }
        return motionPlayer;
    }
}