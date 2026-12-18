/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.network;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.client.StaffPodClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/**
 * 把 Pod 的当前状态同步给追踪女仆的客户端：
 * 槽里的武器物品（法杖 / 枪械 / 弓弩）、状态（0 无 / 1 待机悬停 / 2 施法或瞄准中）、瞄准偏航与俯仰。
 *
 * <p>客户端渲染层只认这份同步数据，不直接读服务端的 Curios 背包；
 * 女仆进入玩家追踪范围时由 {@code PodEvents} 按当前 Pod 分支补发一次。
 */
public class PodSyncPacket {

    public static final int STATE_HIDDEN = 0;
    public static final int STATE_IDLE = 1;
    public static final int STATE_CASTING = 2;

    private final int entityId;
    private final ItemStack staff;
    private final int state;
    private final float aimYaw;
    private final float aimPitch;

    public PodSyncPacket(int entityId, ItemStack staff, int state, float aimYaw, float aimPitch) {
        this.entityId = entityId;
        this.staff = staff == null ? ItemStack.EMPTY : staff.copy();
        this.state = state;
        this.aimYaw = aimYaw;
        this.aimPitch = aimPitch;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(this.entityId);
        buf.writeItem(this.staff);
        buf.writeByte(this.state);
        buf.writeFloat(this.aimYaw);
        buf.writeFloat(this.aimPitch);
    }

    public static PodSyncPacket decode(FriendlyByteBuf buf) {
        return new PodSyncPacket(buf.readVarInt(), buf.readItem(), buf.readByte(),
                buf.readFloat(), buf.readFloat());
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> StaffPodClientState.apply(this.entityId, this.staff,
                        this.state, this.aimYaw, this.aimPitch)));
        context.setPacketHandled(true);
    }

    public static void send(EntityMaid maid, ItemStack staff, int state, float aimYaw, float aimPitch) {
        if (maid == null || maid.level().isClientSide) {
            return;
        }
        NetworkHandler.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY.with(() -> maid),
                new PodSyncPacket(maid.getId(), staff, state, aimYaw, aimPitch));
    }

    public static void sendTo(ServerPlayer player, int entityId, ItemStack staff,
                              int state, float aimYaw, float aimPitch) {
        if (player == null) {
            return;
        }
        NetworkHandler.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new PodSyncPacket(entityId, staff, state, aimYaw, aimPitch));
    }
}