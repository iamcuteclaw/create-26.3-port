package com.simibubi.create.content.fluids;

import net.createmod.catnip.api.animation.LerpedFloat;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

public final class FluidNbtHelper {
	private FluidNbtHelper() {
	}

	public static CompoundTag writeLerpedFloat(LerpedFloat value, HolderLookup.Provider registries) {
		TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
		value.write(output);
		return output.buildResult();
	}

	public static void readLerpedFloat(LerpedFloat value, CompoundTag tag, HolderLookup.Provider registries,
		boolean clientPacket) {
		value.read(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag), clientPacket);
	}
}
