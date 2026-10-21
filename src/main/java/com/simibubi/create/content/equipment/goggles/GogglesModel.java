package com.simibubi.create.content.equipment.goggles;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.multiplayer.ClientLevel;
import com.simibubi.create.AllPartialModels;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 护目镜的物品模型。
 * <p>
 * 1.21 里它重写 {@code applyTransform} 让 {@code HEAD} 槽位改用方块模型的那套变换；26.3 的
 * {@link ItemModel} 没有「变换后返回另一个模型」的钩子，变换来自模型 JSON 的 {@code display} 段，
 * 因此这里退化为纯委托。头部槽位的朝向需要后续在 {@code display.head} 里补齐。
 */
public class GogglesModel implements ItemModel {

	private final ItemModel template;

	public GogglesModel(ItemModel template) {
		this.template = template;
	}

	@Override
	public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver,
		ItemDisplayContext displayContext, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
		// 头部槽位：与上游 1.21.1 一致 —— 不画物品图标模型，改画**方块模型**
		// （AllPartialModels.GOGGLES = models/block/goggles.json）：
		// 一个 8×8×8 单位的紫色绑带方块（正好罩住头）+ 正面黄铜镜片。
		// 26.3 没有「变换后换成另一个模型」的钩子，所以挂一个特殊模型层来画。
		if (displayContext == ItemDisplayContext.HEAD) {
			ItemStackRenderState.LayerRenderState layer = output.newLayer();
			layer.setupSpecialModel(GogglesHeadRenderer.INSTANCE, AllPartialModels.GOGGLES.get());
			return;
		}
		template.update(output, item, resolver, displayContext, level, owner, seed);
	}

}
