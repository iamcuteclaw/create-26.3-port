package com.simibubi.create.foundation.utility;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public class InteractionCompat {
	public static boolean canInteractWith(Entity entity, BlockPos target, double maxDistance) {
		if (!entity.canInteractWithLevel())
			return false;
		return entity.position()
			.distanceToSqr(Vec3.atCenterOf(target)) < maxDistance * maxDistance;
	}
}
