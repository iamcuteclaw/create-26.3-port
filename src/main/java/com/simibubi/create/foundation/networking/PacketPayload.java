package com.simibubi.create.foundation.networking;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Common base for all of Create's packet payloads.
 * <p>
 * Catnip's old {@code BasePacketPayload}/{@code ClientboundPacketPayload}/{@code ServerboundPacketPayload}
 * were removed in the 26.3 line in favour of plain {@link CustomPacketPayload} types plus
 * {@code CatnipPayloadRegistrar}. Create keeps a thin layer on top so that each payload can simply
 * point at its {@link com.simibubi.create.AllPackets} constant instead of declaring its own type field.
 */
public interface PacketPayload extends CustomPacketPayload {

	/// Implemented by {@link com.simibubi.create.AllPackets}: every constant carries the registered type.
	interface PacketTypeProvider {
		CustomPacketPayload.Type<?> type();
	}

	PacketTypeProvider getTypeProvider();

	@Override
	default CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return getTypeProvider().type();
	}
}
