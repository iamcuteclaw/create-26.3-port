package com.simibubi.create.foundation.mixin.accessor;

import java.util.Set;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.model.BabyModelTransform;

/**
 * 26.3 removed {@code AgeableListModel}: models no longer expose {@code headParts}/{@code bodyParts}
 * iterables, the head-part names moved into {@link BabyModelTransform}. Consumers that need to hide
 * hat layers on the head (Create's hat renderer) read the names from here and match them against
 * {@code Model#allParts()}.
 */
@Mixin(BabyModelTransform.class)
public interface BabyModelTransformAccessor {
	@Accessor("headParts")
	Set<String> create$getHeadParts();
}
