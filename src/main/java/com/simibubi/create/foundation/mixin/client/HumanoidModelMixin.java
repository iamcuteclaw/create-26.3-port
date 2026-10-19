package com.simibubi.create.foundation.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.simibubi.create.foundation.render.CreateAvatarRenderState;
import com.simibubi.create.foundation.render.PlayerSkyhookRenderer;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/**
 * mc26.3: {@code HumanoidModel#setupAnim} lost all of its float parameters <em>and</em> its entity -
 * it now takes a {@code RenderState}. The chain-conveyor hanging flag therefore travels on
 * {@link CreateAvatarRenderState}, which {@link AvatarRendererMixin} fills in while the entity is
 * still available.
 *
 * <p>mc26.3: the former {@code @Shadow ModelPart body} was dropped. It lived on {@code HumanoidModel},
 * but this mixin now targets {@code PlayerModel}, and {@code @Shadow} only resolves against the
 * target class itself - so the shadow failed to attach. Nothing referenced it anyway.
 */
@Mixin(PlayerModel.class)
public class HumanoidModelMixin {

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("RETURN"))
	private void create$afterSetupAnim(AvatarRenderState pState, CallbackInfo callbackInfo) {
		CreateAvatarRenderState state = (CreateAvatarRenderState) pState;
		PlayerSkyhookRenderer.afterSetupAnim(state.create$isSkyhookHanging(), state.create$isSkyhookLeftArmMain(),
			(HumanoidModel<?>) (Object) this);
	}

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("HEAD"))
	private void create$beforeSetupAnim(AvatarRenderState pState, CallbackInfo callbackInfo) {
		PlayerSkyhookRenderer.beforeSetupAnim(((CreateAvatarRenderState) pState).create$isSkyhookHanging(),
			(HumanoidModel<?>) (Object) this);
	}
}