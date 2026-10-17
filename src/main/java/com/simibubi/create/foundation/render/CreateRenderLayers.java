package com.simibubi.create.foundation.render;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;

/**
 * 26.3 removed the standalone block-layer RenderTypes ({@code RenderType.cutoutMipped()} & co.);
 * chunk meshing now derives a block's layer from the model itself. Registrate's registration
 * plumbing still threads a render-type supplier through Create's block datagen, so these shims
 * keep that plumbing compiling; the resolved values are not consumed at runtime.
 */
public final class CreateRenderLayers {
	private CreateRenderLayers() {
	}

	public static RenderType cutoutMipped() {
		return RenderTypes.itemCutout(TextureAtlas.LOCATION_BLOCKS);
	}

	public static RenderType cutout() {
		return RenderTypes.itemCutout(TextureAtlas.LOCATION_BLOCKS);
	}

	public static RenderType translucent() {
		return RenderTypes.itemTranslucent(TextureAtlas.LOCATION_BLOCKS);
	}
}
