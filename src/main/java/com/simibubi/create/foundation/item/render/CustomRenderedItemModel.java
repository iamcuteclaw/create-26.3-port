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

		// GUI 界面（物品栏/创造模式/固定展示）里走**普通物品模型**：
		// GUI 的渲染管线只认 GuiRenderState（sprite/text 批次），不接受
		// submitCustomGeometry 提交的自定义几何 ⇒ 自绘物品在 GUI 里会是空图标。
		if (displayContext == ItemDisplayContext.GUI || displayContext == ItemDisplayContext.FIXED
			|| displayContext == ItemDisplayContext.GROUND || displayContext == ItemDisplayContext.ON_SHELF) {
			originalModel.update(output, item, resolver, displayContext, level, owner, seed);
			return;
		}

		// 原模型单独解析一份，稍后由 PartialItemModelRenderer 原样重放（保留 GUI/手持等变换）
		ItemStackRenderState base = new ItemStackRenderState();
		originalModel.update(base, item, resolver, displayContext, level, owner, seed);

		ItemStackRenderState.LayerRenderState layer = output.newLayer();
		layer.setupSpecialModel(CustomItemSpecialRenderer.INSTANCE,
			new CustomItemSpecialRenderer.Args(item, displayContext, base, renderer, originalModel));
	}

	public ItemModel getOriginalModel() {
		return originalModel;
	}

	public CustomRenderedItemModelRenderer getRenderer() {
		return renderer;
	}

}
