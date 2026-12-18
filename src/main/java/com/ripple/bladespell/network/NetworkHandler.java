/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.network;

import com.ripple.bladespell.BladeSpellMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class NetworkHandler {

    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(BladeSpellMod.MOD_ID, "main"))
            .clientAcceptedVersions(PROTOCOL::equals)
            .serverAcceptedVersions(PROTOCOL::equals)
            .networkProtocolVersion(() -> PROTOCOL)
            .simpleChannel();

    private NetworkHandler() {
    }

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(SwingPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SwingPacket::encode)
                .decoder(SwingPacket::decode)
                .consumerMainThread(SwingPacket::handle)
                .add();
        CHANNEL.messageBuilder(PodSyncPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PodSyncPacket::encode)
                .decoder(PodSyncPacket::decode)
                .consumerMainThread(PodSyncPacket::handle)
                .add();
    }
}