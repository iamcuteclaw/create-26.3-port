package com.simibubi.create.content.trains.entity;

import com.simibubi.create.foundation.utility.InteractionCompat;
import java.util.UUID;

import com.simibubi.create.AllPackets;
import com.simibubi.create.Create;
import com.simibubi.create.content.contraptions.ContraptionRelocationPacket;
import com.simibubi.create.content.trains.track.BezierTrackPointLocation;
import com.simibubi.create.foundation.utility.CreateLang;
import com.simibubi.create.infrastructure.config.AllConfigs;

import io.netty.buffer.ByteBuf;
import net.createmod.catnip.api.data.codec.stream.CatnipStreamCodecBuilders;
import net.createmod.catnip.api.network.NetworkHelper;
import net.createmod.catnip.api.data.codec.stream.CatnipStreamCodecs;
import com.simibubi.create.foundation.networking.ServerboundPacketPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public record TrainRelocationPacket(UUID trainId, BlockPos pos, Vec3 lookAngle, int entityId, boolean direction,
									BezierTrackPointLocation hoveredBezier) implements ServerboundPacketPayload {

	public static final StreamCodec<ByteBuf, TrainRelocationPacket> STREAM_CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, TrainRelocationPacket::trainId,
			BlockPos.STREAM_CODEC, TrainRelocationPacket::pos,
			CatnipStreamCodecs.VEC3, TrainRelocationPacket::lookAngle,
			ByteBufCodecs.INT, TrainRelocationPacket::entityId,
			ByteBufCodecs.BOOL, TrainRelocationPacket::direction,
			CatnipStreamCodecBuilders.nullable(BezierTrackPointLocation.STREAM_CODEC), TrainRelocationPacket::hoveredBezier,
	        TrainRelocationPacket::new
	);

	public PacketTypeProvider getTypeProvider() {
		return AllPackets.RELOCATE_TRAIN;
	}

	@Override
	public void handle(ServerPlayer sender) {
		Train train = Create.RAILWAYS.trains.get(trainId);
		Entity entity = sender.level().getEntity(entityId);

		String messagePrefix = sender.getName()
				.getString() + " could not relocate Train ";

		if (train == null || !(entity instanceof CarriageContraptionEntity cce)) {
			Create.LOGGER.warn(messagePrefix + trainId.toString()
					.substring(0, 5) + ": not present on server");
			return;
		}

		if (!train.id.equals(cce.trainId))
			return;

		int verifyDistance = AllConfigs.server().trains.maxTrackPlacementLength.get() * 2;
		if (!InteractionCompat.canInteractWith(sender, pos, verifyDistance)) {
			Create.LOGGER.warn(messagePrefix + train.name.getString() + ": player too far from clicked pos");
			return;
		}
		// mc26.3: Entity#canInteractWithEntity 被移除，改用与 InteractionCompat 相同的平方距离判定
		if (!sender.canInteractWithLevel() || sender.distanceToSqr(cce) >= (double) verifyDistance * verifyDistance) {
			Create.LOGGER.warn(messagePrefix + train.name.getString() + ": player too far from carriage entity");
			return;
		}

		if (TrainRelocator.relocate(train, sender.level(), pos, hoveredBezier, direction, lookAngle, false)) {
			sender.sendOverlayMessage(CreateLang.translateDirect("train.relocate.success")
					.withStyle(ChatFormatting.GREEN));
			train.carriages.forEach(c -> c.forEachPresentEntity(e -> {
				e.nonDamageTicks = 10;
				NetworkHelper.INSTANCE.sendToClientsTrackingEntity(e,
						new ContraptionRelocationPacket(e.getId()));
			}));
			return;
		}

		Create.LOGGER.warn(messagePrefix + train.name.getString() + ": relocation failed server-side");
	}
}
