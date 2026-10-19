package com.simibubi.create.foundation.mixin.compat.flywheel;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Locale;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.DeviceInfo;

import dev.engine_room.flywheel.lib.backend.SimpleBackend;

/**
 * Flywheel 1.0.6-mc26.3 only ships an OpenGL backend, but its capability probe is too permissive:
 * {@code GlCompat} only disables itself when {@code GL.getCapabilities()} throws, and 26.3's
 * renderpearl still hands out a GL context on the Vulkan path (the vanilla loader log even prints
 * "GL info: Intel(R) Iris(R) Xe Graphics GL version 3.3.0" on a Vulkan run). So the instancing
 * backend happily reports {@code supported} and then drives the Vulkan renderer with raw GL calls,
 * and Create content comes out black.
 *
 * <p>Upstream marks the replacement compute-based backend as "phase 2 (Vulkan)" work and excludes
 * it from the build, so there is no correct backend to pick here. Reporting unsupported lets
 * {@code BackendManagerImpl#chooseBackend} fall back to {@code flywheel:off}, which restores the
 * vanilla block-entity renderer path.
 *
 * <p>Set {@code -Dcreate.flywheel.forceOnVulkan=true} to bypass this and keep instancing enabled
 * under Vulkan — useful for A/B-ing the visual difference while a real Vulkan backend is written.
 */
@Mixin(value = SimpleBackend.class, remap = false)
public abstract class SimpleBackendMixin {

	private static final String OVERRIDE_PROPERTY = "create.flywheel.forceOnVulkan";

	@Inject(method = "isSupported", at = @At("HEAD"), cancellable = true)
	private void create$disableInstancingOnVulkan(CallbackInfoReturnable<Boolean> cir) {
		boolean gl = isUsingOpenGl();
		// 排查辅助：Flywheel 的 supported 判定是三个条件的与
		//   GlCompat.SUPPORTS_INSTANCING && InstancingPrograms.allLoaded() && !shaderPackInUse
		// 逐个打出来，确认到底哪个为 false。
		try {
			org.slf4j.LoggerFactory.getLogger("CreateFlywheelCompat").info(
				"[FlywheelCompat] deviceBackend={} isOpenGl={} force={} | SUPPORTS_INSTANCING={} allLoaded={} shaderPack={}",
				deviceBackendName(), gl, FORCE_ON_VULKAN,
				dev.engine_room.flywheel.backend.gl.GlCompat.SUPPORTS_INSTANCING,
				dev.engine_room.flywheel.backend.compile.InstancingPrograms.allLoaded(),
				dev.engine_room.flywheel.lib.util.ShadersModHelper.isShaderPackInUse());
		} catch (Throwable ignored) {
		}
		if (!FORCE_ON_VULKAN && !gl) {
			cir.setReturnValue(false);
		}
	}

	private static String deviceBackendName() {
		DeviceInfo device = RenderSystemDevice.get();
		return device == null ? "<null>" : String.valueOf(device.backendName());
	}

	private static final boolean FORCE_ON_VULKAN =
		Boolean.parseBoolean(System.getProperty(OVERRIDE_PROPERTY, "false"));

	private static boolean isUsingOpenGl() {
		DeviceInfo device = RenderSystemDevice.get();
		if (device == null) {
			// Device not up yet - let Flywheel decide.
			return true;
		}
		return device.backendName() != null
			&& device.backendName().toLowerCase(Locale.ROOT).contains("opengl");
	}

	private static final class RenderSystemDevice {
		private static DeviceInfo cached;

		private static DeviceInfo get() {
			if (cached != null) {
				return cached;
			}
			try {
				// throws IllegalStateException while the backend is still initialising
				cached = RenderSystem.getDevice().getDeviceInfo();
			} catch (Throwable t) {
				return null;
			}
			return cached;
		}
	}
}