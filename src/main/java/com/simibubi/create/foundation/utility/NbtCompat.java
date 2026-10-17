package com.simibubi.create.foundation.utility;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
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

	public static ValueInput input(HolderLookup.Provider registries, @Nullable CompoundTag tag) {
		return TagValueInput.create(ProblemReporter.DISCARDING, registries, tag == null ? new CompoundTag() : tag);
	}

	/**
	 * 把实体按乘客格式写进一个全新的 {@link CompoundTag}。实体拒绝被写入时返回 {@code null}。
	 */
	@Nullable
	public static CompoundTag saveAsPassenger(Entity entity, HolderLookup.Provider registries) {
		TagValueOutput output = output(registries);
		return entity.saveAsPassenger(output) ? output.buildResult() : null;
	}

}
