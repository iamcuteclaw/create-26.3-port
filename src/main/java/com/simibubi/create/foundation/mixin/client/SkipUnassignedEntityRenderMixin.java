package com.simibubi.create.foundation.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

/**
 * mc26.3: {@code Entity#getId()} throws for id == {@link Entity#INVALID_ENTITY_ID} (0).
 * After a Ponder scene closes, its ItemEntity (e.g. honey bottle on a belt) can survive
 * in a render list with id 0; the world renderer calls {@code extractEntity} directly
 * (it does NOT go through shouldRender) and crashes.
 *
 * <p>Assign a throwaway non-zero id right before extraction. The entity is a leftover
 * about to be discarded, so mutating its id has no gameplay effect; this keeps the
 * extraction/submit pipeline intact instead of returning null.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class SkipUnassignedEntityRenderMixin {

	@Inject(method = "extractEntity", at = @At("HEAD"))
	private <E extends Entity> void create$assignIdIfUnassigned(E entity, float partialTick,
			CallbackInfoReturnable<EntityRenderState> cir) {
		if (((EntityIdAccessor) entity).create$rawId() == Entity.INVALID_ENTITY_ID)
			entity.setId(-1);
	}
}
