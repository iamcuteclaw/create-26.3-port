package com.simibubi.create.foundation.mixin.accessor;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;

/**
 * mc26.3: DISABLED -- removed from create.mixins.json.
 *
 * <p>{@code LevelRenderer} no longer owns the culling frustum. Frustum management moved to
 * {@code Camera}, which exposes it publicly:
 * <ul>
 * <li>{@code cullingFrustum} → {@code Camera#getCullFrustum()}</li>
 * <li>{@code capturedFrustum} → {@code Camera#getCapturedFrustum()}</li>
 * </ul>
 * (also on {@code Camera}: {@code captureFrustum()} / {@code killFrustum()})
 *
 * <p>The only call site, {@code SafeBlockEntityRenderer#shouldCullItem}, was migrated to the public
 * {@code Minecraft#gameRenderer.mainCamera()} API, so this accessor is now unused.
 *
 * <p>TODO(mc26.3): none needed unless LevelRenderer regains frustum state of its own.
 */
@Mixin(LevelRenderer.class)
public interface LevelRendererAccessor {
	@Deprecated
	@Accessor("cullingFrustum")
	Frustum create$getCullingFrustum();

	@Deprecated
	@Nullable
	@Accessor("capturedFrustum")
	Frustum create$getCapturedFrustum();
}