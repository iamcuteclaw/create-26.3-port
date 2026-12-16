package com.simibubi.create.foundation.item.render;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import com.simibubi.create.foundation.mixin.accessor.ItemStackRenderStateAccessor;
import com.simibubi.create.foundation.mixin.accessor.LayerRenderStateAccessor;

/**
 * 物品模型的「自定义绘制」包装。
 * <p>
 * 26.3 里 {@code BakedModel#isCustomRenderer()} 这条老路没了：一个层要么提交静态四边形，要么挂一个
 * {@code SpecialModelRenderer}。这里走后者——先把原模型解析成一份独立的
 * {@link ItemStackRenderState}（供 {@link PartialItemModelRenderer} 复用），再把整个绘制过程交给
 * {@link CustomItemSpecialRenderer}，由它在 submit 阶段驱动 Create 自己的渲染器。
 */
public class CustomRenderedItemModel implements ItemModel {

	protected final ItemModel originalModel;
	protected final CustomRenderedItemModelRenderer renderer;

	public CustomRenderedItemModel(ItemModel originalModel, CustomRenderedItemModelRenderer renderer) {
		this.originalModel = originalModel;
		this.renderer = renderer;
	}

	@Override
	public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver,
		ItemDisplayContext displayContext, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
		if (renderer == null || item.isEmpty()) {
			originalModel.update(output, item, resolver, displayContext, level, owner, seed);
			return;
		}

		// base 层直接交给 vanilla 物品管线：sprite quads 与 JSON display 变换全部原生生效。
		// 自定义几何由追加的 special 层承担，在 submit 阶段经 SubmitNodeCollector#submitBlockModel
		// 提交（BlockModelFeatureRenderer 阶段）。不能在 special 回调里再走 submitCustomGeometry ——
		// 那是 prepare 阶段内的二次提交，会被丢弃（表现：手持自绘物品整体隐形/只剩扁平图标）。
		ItemStackRenderState base = renderer.rendersOriginalModel(displayContext) ? output : new ItemStackRenderState();
		ItemStackRenderStateAccessor baseState = (ItemStackRenderStateAccessor) (Object) base;
		int firstLayer = baseState.create$getActiveLayerCount();
		originalModel.update(base, item, resolver, displayContext, level, owner, seed);

		// Carry the base model's display transform to the special layer, even when it replaces the base geometry.
		ItemTransform carried = ItemTransform.NO_TRANSFORM;
		ItemStackRenderState.LayerRenderState[] baseLayers = baseState.create$getLayers();
		int count = baseState.create$getActiveLayerCount();
		for (int i = firstLayer; i < count; i++) {
			ItemTransform t = ((LayerRenderStateAccessor) baseLayers[i]).create$getItemTransform();
			if (t != null && t != ItemTransform.NO_TRANSFORM)
				carried = t;
		}

		ItemStackRenderState.LayerRenderState layer = output.newLayer();
		layer.setItemTransform(carried);
		layer.setupSpecialModel(CustomItemSpecialRenderer.INSTANCE,
			new CustomItemSpecialRenderer.Args(item, displayContext, renderer));
	}

	public ItemModel getOriginalModel() {
		return originalModel;
	}

	public CustomRenderedItemModelRenderer getRenderer() {
		return renderer;
	}

}
