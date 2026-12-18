/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.mixin.client;

import com.github.tartaricacid.touhoulittlemaid.client.renderer.entity.geckolayer.GeckoLayerMaidHeld;
import com.github.tartaricacid.touhoulittlemaid.compat.slashblade.SlashBladeRender;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.animated.ILocationModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ripple.bladespell.client.GeoLayerMaidBladeRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 我们接管刀身渲染时，只跳过 TLM 原生持物层里的「拔刀剑」分支，不再整层取消。
 *
 * <p>2.2.0 起单持也由本层绘制：主手刀交由本层、副手如果拿的是普通物品（火把/食物等）
 * 仍要由 TLM 原生持物层渲染。所以这里用两个 {@code @Redirect} 分别拦住主/副手的
 * {@code SlashBladeRender} 调用，其余 {@code renderArmWithItem} 逻辑原样保留。
 *
 * <p>副手调用不传实体参数，用 {@link #CURRENT_MAID} 在 render 入口/出口记下当前女仆。
 *
 * <p>目标是模组类，方法名不混淆，所以 {@code remap = false}；
 * 但 render 有重载，必须写完整描述符锁定签名。
 */
@Mixin(value = GeckoLayerMaidHeld.class, remap = false)
public abstract class MaidHeldLayerMixin {

    private static final String RENDER_DESC =
            "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
                    + "ILnet/minecraft/world/entity/Mob;FFFFFF)V";

    private static final ThreadLocal<EntityMaid> CURRENT_MAID = new ThreadLocal<>();

    @Inject(method = RENDER_DESC, at = @At("HEAD"), remap = false)
    private void bladespell$rememberMaid(PoseStack pose, MultiBufferSource buffer, int light, Mob entity,
                                         float limbSwing, float limbSwingAmount, float partialTicks,
                                         float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (entity instanceof EntityMaid maid) {
            CURRENT_MAID.set(maid);
        } else {
            CURRENT_MAID.remove();
        }
    }

    @Inject(method = RENDER_DESC, at = @At("RETURN"), remap = false)
    private void bladespell$clearMaid(PoseStack pose, MultiBufferSource buffer, int light, Mob entity,
                                      float limbSwing, float limbSwingAmount, float partialTicks,
                                      float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        CURRENT_MAID.remove();
    }

    @Redirect(
            method = RENDER_DESC,
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/github/tartaricacid/touhoulittlemaid/compat/slashblade/SlashBladeRender;"
                            + "renderMaidMainhandSlashBlade(Lnet/minecraft/world/entity/LivingEntity;"
                            + "Lcom/github/tartaricacid/touhoulittlemaid/geckolib3/geo/animated/ILocationModel;"
                            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
                            + "ILnet/minecraft/world/item/ItemStack;F)V"
            ),
            remap = false
    )
    private void bladespell$skipNativeMainhand(LivingEntity entity, ILocationModel model,
                                               PoseStack pose, MultiBufferSource buffer, int light,
                                               ItemStack stack, float partialTicks) {
        if (!(entity instanceof EntityMaid maid) || !GeoLayerMaidBladeRenderer.ownsMainhandBlade(maid)) {
            SlashBladeRender.renderMaidMainhandSlashBlade(entity, model, pose, buffer, light, stack, partialTicks);
        }
    }

    @Redirect(
            method = RENDER_DESC,
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/github/tartaricacid/touhoulittlemaid/compat/slashblade/SlashBladeRender;"
                            + "renderMaidOffhandSlashBlade(Lcom/github/tartaricacid/touhoulittlemaid/geckolib3/"
                            + "geo/animated/ILocationModel;Lcom/mojang/blaze3d/vertex/PoseStack;"
                            + "Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/item/ItemStack;)V"
            ),
            remap = false
    )
    private void bladespell$skipNativeOffhand(ILocationModel model, PoseStack pose,
                                              MultiBufferSource buffer, int light, ItemStack stack) {
        EntityMaid maid = CURRENT_MAID.get();
        if (maid == null || !GeoLayerMaidBladeRenderer.ownsOffhandBlade(maid)) {
            SlashBladeRender.renderMaidOffhandSlashBlade(model, pose, buffer, light, stack);
        }
    }
}