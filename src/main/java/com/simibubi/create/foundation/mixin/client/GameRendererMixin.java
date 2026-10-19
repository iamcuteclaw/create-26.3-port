package com.simibubi.create.foundation.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.content.trains.track.TrackBlockOutline;
import com.simibubi.create.foundation.block.BigOutlines;

import net.minecraft.client.renderer.GameRenderer;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
	// mc26.3: GameRenderer#pick(float) is gone. shouldRenderBlockOutline() runs right before the
	// outline is drawn and Minecraft#hitResult is already up to date, which is what both pick
	// helpers read, so the refresh is moved here.
	// mc26.3: shouldRenderBlockOutline() returns boolean, so the callback must take a
	// CallbackInfoReturnable - a plain CallbackInfo makes mixin reject the descriptor.
	@Inject(method = "shouldRenderBlockOutline()Z", at = @At("HEAD"))
	private void create$bigShapePick(CallbackInfoReturnable<Boolean> cir) {
		BigOutlines.pick();
		TrackBlockOutline.pickCurves();
	}
}
