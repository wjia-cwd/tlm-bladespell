/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.client;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.core.processor.ILocationBone;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.GeoLayerRenderer;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.IGeoEntityRenderer;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.animated.ILocationModel;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.util.RenderUtils;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.compat.irons.StaffPodPose;
import com.ripple.bladespell.network.PodSyncPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 法杖 Pod 渲染层：把同步过来的法杖画在女仆右肩后上方，待机缓慢悬浮摆动、
 * 施法时朝目标倾转并冒附魔粒子。
 *
 * <p>锚点优先用 TLM 模型的背包 locator（和背包同一套腰背坐标，+X 右 / +Z 后），
 * 没有背包骨时退回头部/左腰 locator；超过 64 格整层跳过。
 */
public final class GeoLayerMaidStaffPodRenderer<T extends Mob, R extends IGeoEntityRenderer<T>>
        extends GeoLayerRenderer<T, R> {

    private static final double MAX_RENDER_DISTANCE = 64.0D;

    /** 只有铁魔法法杖才冒附魔粒子；弓/弩/枪械瞄准时不喷魔法粒子。 */
    private static final TagKey<Item> STAFF_ITEM_TAG =
            ItemTags.create(new ResourceLocation("irons_spellbooks", "staff"));

    public GeoLayerMaidStaffPodRenderer(R renderer) {
        super(renderer);
    }

    @Override
    public GeoLayerRenderer<T, R> copy(R renderer) {
        return new GeoLayerMaidStaffPodRenderer<>(renderer);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void render(PoseStack pose, MultiBufferSource buffer, int light, T entity,
                       float limbSwing, float limbSwingAmount, float partialTicks,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        if (!(entity instanceof EntityMaid maid) || !Config.POD_ENABLE.get()) {
            return;
        }
        StaffPodClientState.Entry entry = StaffPodClientState.get(maid.getId());
        if (entry == null || entry.staff().isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null
                && minecraft.player.distanceToSqr(maid) > MAX_RENDER_DISTANCE * MAX_RENDER_DISTANCE) {
            return;
        }
        ILocationModel model = this.getLocationModel((T) maid);
        if (model == null) {
            return;
        }

        ItemStack staff = entry.staff();
        boolean casting = entry.state() == PodSyncPacket.STATE_CASTING;
        pose.pushPose();
        try {
            List<? extends ILocationBone> anchor;
            double baseX;
            double baseY;
            double baseZ;
            if (!model.backpackBones().isEmpty()) {
                anchor = model.backpackBones();
                baseX = StaffPodPose.HOVER_RIGHT;
                baseY = StaffPodPose.HOVER_UP;
                baseZ = StaffPodPose.HOVER_BACK;
            } else if (!model.headBones().isEmpty()) {
                anchor = model.headBones();
                // 头部 locator 起点约在 1.4 格高，偏移改为相对头顶
                baseX = 0.30D;
                baseY = 0.12D;
                baseZ = 0.15D;
            } else if (!model.leftWaistBones().isEmpty()) {
                anchor = model.leftWaistBones();
                baseX = -0.30D;
                baseY = 0.35D;
                baseZ = 0.10D;
            } else {
                return;
            }
            // prepMatrixForLocator 返回 true 表示整条骨链缩放全 0（坏模型），不能画
            if (RenderUtils.prepMatrixForLocator(pose, anchor)) {
                return;
            }

            float bob = Mth.sin(ageInTicks * 0.12F) * 0.035F;
            float swayX = Mth.sin(ageInTicks * 0.07F + 1.3F) * 0.015F;
            float swayZ = Mth.cos(ageInTicks * 0.09F) * 0.012F;
            pose.translate(baseX + swayX, baseY + bob, baseZ + swayZ);

            float relativeYaw = Mth.wrapDegrees(entry.aimYaw() - maid.yBodyRot);
            if (casting) {
                pose.mulPose(Axis.YP.rotationDegrees(180.0F + relativeYaw));
                float tilt = Mth.clamp(entry.aimPitch() * 0.6F, -35.0F, 35.0F);
                pose.mulPose(Axis.XP.rotationDegrees(tilt));
            } else {
                float orbit = Mth.sin(ageInTicks * 0.06F) * 18.0F;
                pose.mulPose(Axis.YP.rotationDegrees(180.0F + orbit));
                pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(ageInTicks * 0.11F) * 5.0F));
            }

            float scale = (float) Config.POD_SCALE.get().doubleValue();
            pose.scale(scale, scale, scale);
            minecraft.getItemRenderer().renderStatic(staff, ItemDisplayContext.FIXED, light,
                    OverlayTexture.NO_OVERLAY, pose, buffer, maid.level(), maid.getId());
        } finally {
            pose.popPose();
        }

        if (casting && staff.is(STAFF_ITEM_TAG) && (maid.tickCount % 3 == 0)) {
            var hover = StaffPodPose.hoverPoint(maid);
            maid.level().addParticle(ParticleTypes.ENCHANT,
                    hover.x, hover.y + 0.05D, hover.z,
                    (maid.getRandom().nextDouble() - 0.5D) * 0.25D,
                    0.08D + maid.getRandom().nextDouble() * 0.1D,
                    (maid.getRandom().nextDouble() - 0.5D) * 0.25D);
        }
    }
}