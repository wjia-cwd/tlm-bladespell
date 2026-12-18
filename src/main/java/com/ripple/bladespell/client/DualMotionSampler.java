/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.client;

import com.cloudy.doubleedgedreforged.DualComboStateRegistry;
import com.cloudy.doubleedgedreforged.ExtraResources;
import com.cloudy.doubleedgedreforged.client.DualVmdPoseSampler;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;

/**
 * 「双刃重铸」双刀 VMD 采样的客户端门面。
 *
 * 双刃重铸自带 {@code dual_player_motion.vmd}，里面同时录了左右两条手臂骨骼的挥砍轨迹。
 * {@link DualVmdPoseSampler#sample} 把它按毫秒采样成 {@code right arm} / {@code left arm} 两组姿态，
 * 我们拿「当前帧 - 起始帧」的差值，单独作用在刀身矩阵上 —— 这样女仆的手臂骨骼不用改，
 * 两把刀却能各走各的挥砍路线。
 *
 * 所有第三方符号都关在 {@link Impl} 里，没装双刃重铸时这个嵌套类不会被加载。
 */
public final class DualMotionSampler {

    private static final boolean LOADED = ModList.get().isLoaded("double_edged_reforged");

    private DualMotionSampler() {
    }

    /** 这个连段状态是否挂着双刀 VMD。裸刀的 combo_a* 挂的是单刀 VMD，这里会返回 false。 */
    public static boolean hasDualMotion(ComboState combo) {
        return LOADED && Impl.hasDualMotion(combo);
    }

    /**
     * 把裸刀的 {@code slashblade:combo_aX} 映射到 {@code double_edged_reforged:dual_combo_aX}。
     *
     * 为什么需要：双刃重铸的 {@code DualComboRedirectHandler} 只在「主手上下文」里做重定向，
     * 我们副手出刀时是在 OFFHAND 上下文里跑的，连段状态仍然是裸刀的 combo_aX，
     * 拿不到双刀 VMD。这里只在渲染取姿态时做一次等价映射，不动任何战斗状态。
     *
     * @return 对应的双刀状态；没有对应项时返回 null
     */
    public static ComboState dualCounterpart(ResourceLocation plainComboId) {
        return LOADED ? Impl.dualCounterpart(plainComboId) : null;
    }

    /**
     * 采样手臂增量，写进两个 float[6]：{@code [0..2]=旋转 XYZ（度）}、{@code [3..5]=位移 XYZ}。
     *
     * @return 采样成功返回 true；失败时不改动数组
     */
    public static boolean sampleDeltas(ComboState combo, double elapsedMs, float[] right, float[] left) {
        return LOADED && Impl.sampleDeltas(combo, elapsedMs, right, left);
    }

    private static final class Impl {

        private static boolean hasDualMotion(ComboState combo) {
            return combo != null && ExtraResources.DualMotionLocation.equals(combo.getMotionLoc());
        }

        private static ComboState dualCounterpart(ResourceLocation id) {
            if (id == null || !"slashblade".equals(id.getNamespace())) {
                return null;
            }
            return switch (id.getPath()) {
                case "combo_a1" -> DualComboStateRegistry.DUAL_COMBO_A1.get();
                case "combo_a1_end" -> DualComboStateRegistry.DUAL_COMBO_A1_END.get();
                case "combo_a1_end2" -> DualComboStateRegistry.DUAL_COMBO_A1_END2.get();
                case "combo_a2" -> DualComboStateRegistry.DUAL_COMBO_A2.get();
                case "combo_a2_end" -> DualComboStateRegistry.DUAL_COMBO_A2_END.get();
                case "combo_a2_end2" -> DualComboStateRegistry.DUAL_COMBO_A2_END2.get();
                case "combo_a3" -> DualComboStateRegistry.DUAL_COMBO_A3.get();
                case "combo_a3_end" -> DualComboStateRegistry.DUAL_COMBO_A3_END.get();
                case "combo_a3_end2" -> DualComboStateRegistry.DUAL_COMBO_A3_END2.get();
                case "combo_a3_end3" -> DualComboStateRegistry.DUAL_COMBO_A3_END3.get();
                default -> null;
            };
        }

        private static boolean sampleDeltas(ComboState combo, double elapsedMs, float[] right, float[] left) {
            // 调用方（渲染层）会复用数组：先清零，避免某一侧采样缺数据时残留上一帧的增量
            for (int i = 0; i < 6; i++) {
                right[i] = 0.0F;
                left[i] = 0.0F;
            }
            DualVmdPoseSampler.DualPose now = DualVmdPoseSampler.sample(combo, elapsedMs);
            DualVmdPoseSampler.DualPose origin = DualVmdPoseSampler.sample(combo, 0.0D);
            if (now == null || origin == null) {
                return false;
            }
            write(right, now.rightArm(), origin.rightArm());
            write(left, now.leftArm(), origin.leftArm());
            return true;
        }

        private static void write(float[] out, DualVmdPoseSampler.BonePose now, DualVmdPoseSampler.BonePose origin) {
            if (now == null || origin == null) {
                return;
            }
            out[0] = (float) Math.toDegrees(now.rotationX() - origin.rotationX());
            out[1] = (float) Math.toDegrees(now.rotationY() - origin.rotationY());
            out[2] = (float) Math.toDegrees(now.rotationZ() - origin.rotationZ());
            out[3] = now.positionX() - origin.positionX();
            out[4] = now.positionY() - origin.positionY();
            out[5] = now.positionZ() - origin.positionZ();
        }
    }
}