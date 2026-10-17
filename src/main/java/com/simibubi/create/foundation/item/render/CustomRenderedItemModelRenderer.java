package com.simibubi.create.foundation.item.render;

import com.mojang.blaze3d.vertex.PoseStack;

import com.simibubi.create.foundation.render.DeferredBufferSource;

import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 物品自绘渲染器的基类。
 * <p>
 * 26.3 删掉了 {@code BlockEntityWithoutLevelRenderer}，所以这里不再继承它；入口改为
 * {@link #renderByItem}，由 {@link CustomItemSpecialRenderer} 在提交阶段调用。
 */
public abstract class CustomRenderedItemModelRenderer {

	public CustomRenderedItemModelRenderer() {}

	public void renderByItem(ItemStack stack, ItemDisplayContext transformType, PoseStack ms,
		DeferredBufferSource buffer, ItemStackRenderState base, ItemModel original, int light, int overlay) {
		CustomRenderedItemModel mainModel = new CustomRenderedItemModel(original, this);
		PartialItemModelRenderer renderer = PartialItemModelRenderer.of(stack, transformType, ms, buffer, overlay, base);

		ms.pushPose();
		ms.translate(0.5F, 0.5F, 0.5F);
		render(stack, mainModel, renderer, transformType, ms, buffer, light, overlay);
		ms.popPose();
	}

	protected abstract void render(ItemStack stack, CustomRenderedItemModel model,
		PartialItemModelRenderer renderer, ItemDisplayContext transformType, PoseStack ms,
		DeferredBufferSource buffer, int light, int overlay);

}
