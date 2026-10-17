package com.simibubi.create.content.trains.bogey;

import com.mojang.blaze3d.vertex.PoseStack;

import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.nbt.CompoundTag;

public interface BogeyRenderer {
	void render(CompoundTag bogeyData, float wheelAngle, float partialTick, PoseStack poseStack, DeferredBufferSource bufferSource, int packedLight, int packedOverlay, boolean inContraption);
}
