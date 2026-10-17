package com.simibubi.create.foundation.networking;

import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * A payload sent from server to client. The client side handler is bound in
 * {@code CreateClientPackets}; catnip no longer ships a clientbound equivalent of
 * {@link net.createmod.catnip.api.network.SelfHandlingPayload}, since that would be side unsafe.
 */
public interface ClientboundPacketPayload extends PacketPayload {

	@OnlyIn(Dist.CLIENT)
	void handle(LocalPlayer player);
}
