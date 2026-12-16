package com.simibubi.create.foundation.item.render;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 物品自绘渲染器的基类。
 * <p>
 * 26.3 删掉了 {@code BlockEntityWithoutLevelRenderer}，所以这里不再继承它；入口改为
 * {@link #renderByItem}，由 {@link CustomItemSpecialRenderer} 在提交阶段调用，并把
 * {@link SubmitNodeCollector} 直接交给 {@link PartialItemModelRenderer}（走
 * {@code submitBlockModel} 正规通道，不经 DeferredBufferSource 的二次延迟提交）。
 */
public abstract class CustomRenderedItemModelRenderer {

	public CustomRenderedItemModelRenderer() {}

	protected boolean rendersOriginalModel(ItemDisplayContext context) {
		return true;
	}

	public void renderByItem(ItemStack stack, ItemDisplayContext transformType, PoseStack ms,
		SubmitNodeCollector collector, int light, int overlay) {
		CustomRenderedItemModel mainModel = new CustomRenderedItemModel(null, this);
		PartialItemModelRenderer renderer = PartialItemModelRenderer.of(stack, transformType, ms, collector, overlay);

		ms.pushPose();
		ms.translate(0.5F, 0.5F, 0.5F);
		render(stack, mainModel, renderer, transformType, ms, collector, light, overlay);
		ms.popPose();
	}

	protected abstract void render(ItemStack stack, CustomRenderedItemModel model,
		PartialItemModelRenderer renderer, ItemDisplayContext transformType, PoseStack ms,
		SubmitNodeCollector collector, int light, int overlay);

}
