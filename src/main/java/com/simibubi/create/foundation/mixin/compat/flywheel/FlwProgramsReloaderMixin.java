package com.simibubi.create.foundation.mixin.compat.flywheel;

import java.util.Locale;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.DeviceInfo;

import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Second Vulkan stop-gap, companion to {@link SimpleBackendMixin}.
 *
 * <p>{@link SimpleBackendMixin} only stops Flywheel from <em>choosing</em> the GL instancing backend.
 * It does not stop Flywheel's GL-only resource reload, which is registered unconditionally and runs
 * on every resource reload regardless of which backend was picked:
 *
 * <pre>
 *   FlwProgramsReloader#onResourceManagerReload
 *     -&gt; FlwPrograms.reload    // compiles GL shaders via raw GL calls
 *     -&gt; NoiseTextures.reload  // (GlTexture) BLUE_NOISE.getTexture()   &lt;-- crashes on Vulkan
 * </pre>
 *
 * <p>On 26.3's Vulkan path {@code DynamicTexture#getTexture()} returns a
 * {@code com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture}, so that cast throws:
 *
 * <pre>
 *   java.lang.ClassCastException: class ...VulkanGpuTexture cannot be cast to class ...GlTexture
 *     at dev.engine_room.flywheel.backend.NoiseTextures.reload(NoiseTextures.java:45)
 *     at dev.engine_room.flywheel.backend.compile.FlwProgramsReloader.onResourceManagerReload(...:20)
 * </pre>
 *
 * <p>Because the exception is raised inside a reload task it surfaces as an uncaught
 * {@code CompletionException} during startup and takes the client down before the main menu is
 * usable. Skipping the whole reload leaves {@code FlwPrograms#SOURCES} null and
 * {@code NoiseTextures#BLUE_NOISE} null, which is exactly the state Flywheel is already in on the
 * {@code flywheel:off} path, so nothing downstream needs to handle it specially.
 *
 * <p>The target is referenced by string because Flywheel only ships
 * {@code flywheel-neoforge-api} on the compile classpath, and {@code backend.compile} is not part of
 * that capability - {@code dev.engine_room.flywheel.lib.*} is, which is why
 * {@link SimpleBackendMixin} can name its target directly and this one cannot.
 *
 * <p>Set {@code -Dcreate.flywheel.forceOnVulkan=true} to bypass this as well.
 */
@Mixin(targets = "dev.engine_room.flywheel.backend.compile.FlwProgramsReloader", remap = false)
public abstract class FlwProgramsReloaderMixin {

	private static final String OVERRIDE_PROPERTY = "create.flywheel.forceOnVulkan";

	private static final boolean FORCE_ON_VULKAN =
		Boolean.parseBoolean(System.getProperty(OVERRIDE_PROPERTY, "false"));

	@Inject(method = "onResourceManagerReload", at = @At("HEAD"), cancellable = true)
	private void create$skipGlReloadOnVulkan(ResourceManager manager, CallbackInfo ci) {
		if (!FORCE_ON_VULKAN && !isUsingOpenGl()) {
			ci.cancel();
		}
	}

	private static boolean isUsingOpenGl() {
		DeviceInfo device = device();
		if (device == null) {
			// Device not up yet - let Flywheel run.
			return true;
		}
		return device.backendName() != null
			&& device.backendName().toLowerCase(Locale.ROOT).contains("opengl");
	}

	private static DeviceInfo device() {
		try {
			// throws IllegalStateException while the backend is still initialising
			return RenderSystem.getDevice().getDeviceInfo();
		} catch (Throwable t) {
			return null;
		}
	}
}
