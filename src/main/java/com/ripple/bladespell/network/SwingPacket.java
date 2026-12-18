/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.network;

import com.ripple.bladespell.client.ClientSwing;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/**
 * 把女仆的挥刀动作同步给追踪该实体的玩家。
 *
 * 服务端 {@code maid.swing()} 只会改服务端的 swingTime，客户端收不到；
 * TLM 的 Gecko 动画 predicateSwing 读的是客户端的 swinging / swingTime / swingingArm，
 * 所以这里直接把这几个字段按原版挥手语义重置。
 */
public class SwingPacket {

    private final int entityId;
    private final boolean offhand;

    public SwingPacket(int entityId, boolean offhand) {
        this.entityId = entityId;
        this.offhand = offhand;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(this.entityId);
        buf.writeBoolean(this.offhand);
    }

    public static SwingPacket decode(FriendlyByteBuf buf) {
        return new SwingPacket(buf.readVarInt(), buf.readBoolean());
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientSwing.apply(this.entityId, this.offhand)));
        context.setPacketHandled(true);
    }

    public static void send(Entity entity, InteractionHand hand) {
        if (entity.level().isClientSide) {
            return;
        }
        NetworkHandler.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY.with(() -> entity),
                new SwingPacket(entity.getId(), hand == InteractionHand.OFF_HAND));
    }
}