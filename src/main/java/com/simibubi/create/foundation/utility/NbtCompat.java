package com.simibubi.create.foundation.utility;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;

/**
 * Bridging helpers between the tag-based ({@link CompoundTag}) and the new value-based
 * ({@link net.minecraft.world.level.storage.ValueOutput} / {@link ValueInput}) serialization APIs.
 */
public class NbtCompat {

	public static TagValueOutput output(HolderLookup.Provider registries) {
		return TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
	}

	public static TagValueOutput outputNoContext() {
		return TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
	}

	/** 判断 ValueInput 里是否存在某个键（ValueInput 本身没有 contains）。 */
	public static boolean has(ValueInput input, String key) {
		return input.read(key, com.mojang.serialization.Codec.PASSTHROUGH)
			.isPresent();
	}

	public static ValueInput input(HolderLookup.Provider registries, CompoundTag tag) {
		return TagValueInput.create(ProblemReporter.DISCARDING, registries, tag);
	}

}
