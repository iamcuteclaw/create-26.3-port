package com.simibubi.create.foundation.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.client.Camera;

/** Expose Camera's protected setPosition(double,double,double) for the Ponder debug camera. */
@Mixin(Camera.class)
public interface CameraPositionAccessor {
	@Invoker("setPosition")
	void create$setPosition(double x, double y, double z);
}
