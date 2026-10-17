package com.simibubi.create.foundation.item.render;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Marker wrapper for items rendered by a Create-authored renderer.
 * <p>
 * On 26.3 the old {@code BakedModel#isCustomRenderer} / {@code applyTransform} hooks are gone; custom item
 * rendering is now expressed through {@code ItemStackRenderState} + a special model renderer. Until that
 * rewrite lands this wrapper simply delegates, so the identity of the custom-rendered items is preserved for
 * the renderer pipeline to pick up later.
 */
public class CustomRenderedItemModel implements ItemModel {

	protected final ItemModel originalModel;

	public CustomRenderedItemModel(ItemModel originalModel) {
		this.originalModel = originalModel;
	}

	@Override
	public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver,
		ItemDisplayContext displayContext, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
		originalModel.update(output, item, resolver, displayContext, level, owner, seed);
	}

	public ItemModel getOriginalModel() {
		return originalModel;
	}

}
