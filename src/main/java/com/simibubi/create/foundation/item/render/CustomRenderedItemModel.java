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

		// GUI 界面（物品栏/创造模式/固定展示）**也走自绘**：
		// 26.3 的 GUI 物品图标由 GuiItemAtlas.drawToSlot 离屏渲染 —— 内部就是
		// ItemStackRenderState.submit() + FeatureRenderDispatcher.renderAllFeatures，
		// 完整支持 special model / submitCustomGeometry 的 3D 渲染（vanilla 的
		// 三叉戟/盾牌在 GUI 里就是这条链）。之前"GUI 只认 sprite"的判断有误，
		// 早退分支会让之杖/加农炮等在 GUI 里丢掉 partial 部件（散架/紫黑的来源之一）。

		// 原模型单独解析一份，稍后由 PartialItemModelRenderer 原样重放。
		// 用**真实 displayContext** 解析：这样 base 各层携带原模型 JSON display 段的
		// ItemTransform。我们把该变换提取出来挂到 special 层（vanilla 的
		// SpecialModelWrapper.update 末尾就是 ModelRenderProperties.applyToLayer 做的
		// —— 缺了它 applyTransform 空转，手持/GUI 的显示变换全部丢失：
		// 扳手"拿的位置不对、方向反了"、砂纸/塑形器握持错位的根因），
		// 然后把 base 各层变换清成 NO_TRANSFORM —— 重放走 submitCustomGeometry，
		// 不再经过 LayerRenderState.submit 的 applyTransform，避免二次变换；
		// partial 部件与原模型保持同一裸坐标系。
		ItemStackRenderState base = new ItemStackRenderState();
		originalModel.update(base, item, resolver, displayContext, level, owner, seed);

		ItemTransform carried = ItemTransform.NO_TRANSFORM;
		ItemStackRenderState.LayerRenderState[] baseLayers = ((ItemStackRenderStateAccessor) (Object) base)
			.create$getLayers();
		int count = ((ItemStackRenderStateAccessor) (Object) base).create$getActiveLayerCount();
		for (int i = 0; i < count && i < baseLayers.length; i++) {
			ItemTransform t = ((LayerRenderStateAccessor) baseLayers[i]).create$getItemTransform();
			if (t != null && t != ItemTransform.NO_TRANSFORM) {
				carried = t;
			}
			baseLayers[i].setItemTransform(ItemTransform.NO_TRANSFORM);
		}

		ItemStackRenderState.LayerRenderState layer = output.newLayer();
		layer.setItemTransform(carried);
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
