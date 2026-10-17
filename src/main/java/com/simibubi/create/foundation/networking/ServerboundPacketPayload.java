package com.simibubi.create.foundation.networking;

import net.createmod.catnip.api.network.SelfHandlingPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * A payload sent from client to server which handles itself on arrival.
 */
public interface ServerboundPacketPayload extends PacketPayload, SelfHandlingPayload {

	@Override
	void handle(ServerPlayer player);
}
