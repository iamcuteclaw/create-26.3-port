package com.simibubi.create.foundation.item.render;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.render.ModelRenderHelper;
import com.simibubi.create.foundation.render.RenderTypes;

import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 自绘物品渲染器的「画笔」。
 * <ul>
 * <li><b>物品 special 路径</b>（{@link #of(ItemStack, ItemDisplayContext, PoseStack, SubmitNodeCollector, int)}）：
 * base 已由 {@link CustomRenderedItemModel#update} 原生放进 {@link ItemStackRenderState}，
 * {@code render(ItemModel)} 因此是 no-op；partial 几何经
 * {@code SubmitNodeCollector#submitBlockModel} 提交（BlockModelFeatureRenderer 阶段 ——
 * 不能在 special 回调里走 submitCustomGeometry，prepare 阶段内的二次提交会被丢弃）。</li>
 * <li><b>方块实体路径</b>（{@link #of(ItemStack, ItemDisplayContext, PoseStack, DeferredBufferSource, int, ItemStackRenderState)}）：
 * BE 渲染发生在收集阶段，DeferredBufferSource 的延迟回放照常工作。</li>
 * </ul>
 */
public class PartialItemModelRenderer {

	private static final PartialItemModelRenderer INSTANCE = new PartialItemModelRenderer();

	private ItemStack stack;
	private ItemDisplayContext transformType;
	private PoseStack ms;
	private int overlay;

	// BE/world 路径
	private DeferredBufferSource buffer;
	private ItemStackRenderState baseState;

	// 物品 special 路径
	private SubmitNodeCollector collector;

	public static PartialItemModelRenderer of(ItemStack stack, ItemDisplayContext transformType, PoseStack ms,
		DeferredBufferSource buffer, int overlay, ItemStackRenderState baseState) {
		PartialItemModelRenderer instance = INSTANCE;
		instance.stack = stack;
		instance.transformType = transformType;
		instance.ms = ms;
		instance.overlay = overlay;
		instance.buffer = buffer;
		instance.baseState = baseState;
		instance.collector = null;
		return instance;
	}

	public static PartialItemModelRenderer of(ItemStack stack, ItemDisplayContext transformType, PoseStack ms,
		SubmitNodeCollector collector, int overlay) {
		PartialItemModelRenderer instance = INSTANCE;
		instance.stack = stack;
		instance.transformType = transformType;
		instance.ms = ms;
		instance.overlay = overlay;
		instance.buffer = null;
		instance.baseState = null;
		instance.collector = collector;
		return instance;
	}

	// --- 基础物品模型 ---

	public void render(ItemModel model, int light) {
		if (buffer != null)
			renderState(light);
		// 物品路径：base 已由 CustomRenderedItemModel#update 原生放进渲染状态，这里无需重放
	}

	public void renderSolid(ItemModel model, int light) {
		render(model, light);
	}

	public void renderGlowing(ItemModel model, int light) {
		render(model, light);
	}

	public void renderSolidGlowing(ItemModel model, int light) {
		render(model, light);
	}

	public void render(ItemModel model, RenderType type, int light) {
		render(model, light);
	}

	private void renderState(int light) {
		if (stack.isEmpty() || baseState == null)
			return;
		// baseState 各层的 ItemTransform 已在 CustomRenderedItemModel.update 里
		// 清成 NO_TRANSFORM（变换被提取到 special 层，由 vanilla 统一应用一次），
		// 这里重放即裸模型，不会二次变换。
		buffer.renderItem(ms, baseState, light, overlay);
	}

	// --- 局部方块模型 ---

	/**
	 * 画局部模型（{@code PartialModel}）。
	 *
	 * <p>⚠️ 必须用**方块图集**的 RenderType：这些 partial 是通过
	 * {@code PartialModel#get()} 按<b>方块</b>图集烘焙的，UV 是方块图集的坐标。
	 */
	public void render(BlockStateModel model, int light) {
		render(model, RenderTypes.cutoutMipped(), light);
	}

	public void renderSolid(BlockStateModel model, int light) {
		render(model, Sheets.cutoutBlockItemSheet(), light);
	}

	public void renderGlowing(BlockStateModel model, int light) {
		render(model, RenderTypes.itemGlowingTranslucent(), light);
	}

	public void renderSolidGlowing(BlockStateModel model, int light) {
		render(model, RenderTypes.itemGlowingSolid(), light);
	}

	public void render(BlockStateModel model, RenderType type, int light) {
		if (model == null)
			return;

		List<BlockStateModelPart> parts = new ArrayList<>();
		model.collectParts(RandomSource.create(42), parts);

		if (collector != null) {
			ms.pushPose();
			ms.translate(-0.5D, -0.5D, -0.5D);
			collector.submitBlockModel(ms, type, parts, null, light, overlay, 0xffffffff);
			ms.popPose();
			return;
		}

		ms.pushPose();
		ms.translate(-0.5D, -0.5D, -0.5D);
		VertexConsumer vc = buffer.getBuffer(type);
		ModelRenderHelper.renderModel(model, ms, vc, light, overlay);
		ms.popPose();
	}

}
