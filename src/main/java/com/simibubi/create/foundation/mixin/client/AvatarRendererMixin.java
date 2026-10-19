package com.simibubi.create.foundation.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.simibubi.create.foundation.render.CreateAvatarRenderState;
import com.simibubi.create.foundation.render.PlayerSkyhookRenderer;

import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;

/**
 * mc26.3: the entity is only available during {@code extractRenderState}; by the time
 * {@code HumanoidModel#setupAnim(AvatarRenderState)} runs, only the render state survives.
 * So the chain-conveyor hanging flag is computed here and carried along in the state.
 *
 * @see CreateAvatarRenderState
 */
@Mixin(AvatarRenderer.class)
public class AvatarRendererMixin {

	@Inject(
		method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
		at = @At("RETURN")
	)
	private void create$extractSkyhookHanging(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		CreateAvatarRenderState create$state = (CreateAvatarRenderState) state;

		if (!(entity instanceof Player player)) {
			create$state.create$setSkyhookHanging(false, false);
			return;
		}

		boolean hanging = PlayerSkyhookRenderer.isHanging(player);
		create$state.create$setSkyhookHanging(hanging, hanging && PlayerSkyhookRenderer.isLeftArmMain(player));
	}

}