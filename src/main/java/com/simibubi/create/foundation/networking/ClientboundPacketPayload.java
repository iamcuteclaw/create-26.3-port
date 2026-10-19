package com.simibubi.create.foundation.networking;

import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;

/**
 * A payload sent from server to client. The client side handler is bound in
 * {@code CreateClientPackets}; catnip no longer ships a clientbound equivalent of
 * {@link net.createmod.catnip.api.network.SelfHandlingPayload}, since that would be side unsafe.
 */
public interface ClientboundPacketPayload extends PacketPayload {

	void handle(LocalPlayer player);
}
