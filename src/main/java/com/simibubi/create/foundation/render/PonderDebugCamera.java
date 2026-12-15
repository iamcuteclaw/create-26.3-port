package com.simibubi.create.foundation.render;

import net.minecraft.world.phys.Vec3;

/**
 * First-person free camera for Ponder scenes (debug aid).
 *
 * <p>When enabled, {@code PonderScene.renderScene} uses this camera's position/orientation
 * instead of the fixed orbit camera, so the scene can be explored from inside with WASD + mouse.
 * Pure client-side transient state; does not touch game data or Ponder assets.
 */
public final class PonderDebugCamera {

	private PonderDebugCamera() {
	}

	public static boolean enabled = false;

	/** Camera position in Ponder scene (block) coordinates. */
	public static Vec3 position = new Vec3(0, 2, 8);

	/** Yaw in degrees; 0 looks toward +Z. */
	public static float yaw = 180.0f;
	/** Pitch in degrees; positive looks up. */
	public static float pitch = -20.0f;

	public static float moveSpeed = 0.15f;
	public static float lookSpeed = 0.35f;

	public static void reset() {
		position = new Vec3(0, 2, 8);
		yaw = 180.0f;
		pitch = -20.0f;
	}

	/** Move according to the current yaw, on the horizontal plane plus vertical. */
	public static void move(float forward, float strafe, float up) {
		double yawRad = Math.toRadians(yaw);
		// forward direction on XZ plane
		double fx = -Math.sin(yawRad);
		double fz = Math.cos(yawRad);
		// right vector
		double rx = Math.cos(yawRad);
		double rz = Math.sin(yawRad);
		position = position.add(
			fx * forward * moveSpeed + rx * strafe * moveSpeed,
			up * moveSpeed,
			fz * forward * moveSpeed + rz * strafe * moveSpeed);
	}

	public static void look(float deltaYaw, float deltaPitch) {
		yaw += deltaYaw * lookSpeed;
		pitch = (float) Math.max(-89.0, Math.min(89.0, pitch - deltaPitch * lookSpeed));
	}
}
