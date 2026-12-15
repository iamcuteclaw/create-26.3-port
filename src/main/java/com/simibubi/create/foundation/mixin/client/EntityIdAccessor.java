package com.simibubi.create.foundation.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.entity.Entity;

/** Read the raw entity id field without 26.3's getId() defensive check. */
@Mixin(Entity.class)
public interface EntityIdAccessor {
	@Accessor("id")
	int create$rawId();
}
