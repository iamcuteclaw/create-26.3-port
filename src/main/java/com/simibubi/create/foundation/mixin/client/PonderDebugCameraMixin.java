package com.simibubi.create.foundation.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.math.Axis;
import com.simibubi.create.foundation.render.PonderDebugCamera;

import net.createmod.ponder.api.client.scene.PonderScene;
import net.minecraft.client.renderer.SubmitNodeCollector;
import com.mojang.blaze3d.vertex.PoseStack;

/**
 * First-person debug camera for Ponder scenes.
 *
 * <p>Key insight: at {@code renderScene} HEAD the PoseStack's current frame IS the scene
 * block-coordinate frame (SceneTransform.apply ends with the base-plate translate). Appending
 * {@code rotate(yaw/pitch)} then {@code translate(-cameraPos)} yields {@code Orbit · R · T(-pos)},
 * i.e. points are first moved into camera-relative space, then rotated — a working first-person
 * view on top of the existing GUI mapping, without rebuilding the orbit matrix.
 * The SceneCamera override additionally fixes culling/lighting for BERs, entities and particles.
 */
@Mixin(PonderScene.class)
public abstract class PonderDebugCameraMixin {

	@Shadow
	private PonderScene.SceneCamera camera;

	@Inject(method = "renderScene", at = @At("HEAD"))
	private void create$applyDebugCamera(SubmitNodeCollector queue, PoseStack poseStack, float pt,
			CallbackInfo ci) {
		if (!PonderDebugCamera.enabled)
			return;
		// view rotation (inverse of camera orientation); symbol tuning may be needed
		poseStack.rotateDegrees(Axis.YP, 180 - PonderDebugCamera.yaw);
		poseStack.rotateDegrees(Axis.XP, PonderDebugCamera.pitch);
		// move the world so the camera sits at the origin
		poseStack.translate(
			-PonderDebugCamera.position.x,
			-PonderDebugCamera.position.y,
			-PonderDebugCamera.position.z);
		// keep BER/entity/particle culling consistent with the new view
		camera.set(PonderDebugCamera.pitch, PonderDebugCamera.yaw);
		((CameraPositionAccessor) camera).create$setPosition(
			PonderDebugCamera.position.x,
			PonderDebugCamera.position.y,
			PonderDebugCamera.position.z);
	}
}
