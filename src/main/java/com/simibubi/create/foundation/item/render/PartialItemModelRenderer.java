package com.simibubi.create.foundation.item.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.render.ModelRenderHelper;
import com.simibubi.create.foundation.render.RenderTypes;

import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 自绘物品渲染器的「画笔」。
 * <p>
 * 1.21 时代它直接遍历 {@code BakedModel} 的四边形列表；26.3 里物品模型是 {@link ItemModel}，
 * 只能在 {@code update} 阶段解析成 {@link ItemStackRenderState}。所以：
 * <ul>
 * <li>{@link ItemModel} 重载 = 把预先解析好的基础状态整体重放（等价于原来「画原模型」的行为）；</li>
 * <li>{@link BlockStateModel} 重载 = 直接写局部模型的四边形（等价于原来画 {@code PartialModel}）。</li>
 * </ul>
 * 副作用：原先按 RenderType 分开的 {@code renderSolid}/{@code renderGlowing} 变体，在
 * {@link ItemModel} 路径上已经无法区分（层里自带渲染类型），这里统一按基础状态提交。
 */
public class PartialItemModelRenderer {

	private static final PartialItemModelRenderer INSTANCE = new PartialItemModelRenderer();

	private ItemStack stack;
	private ItemDisplayContext transformType;
	private PoseStack ms;
	private DeferredBufferSource buffer;
	private int overlay;
	private ItemStackRenderState baseState;

	public static PartialItemModelRenderer of(ItemStack stack, ItemDisplayContext transformType,
		PoseStack ms, DeferredBufferSource buffer, int overlay, ItemStackRenderState baseState) {
		PartialItemModelRenderer instance = INSTANCE;
		instance.stack = stack;
		instance.transformType = transformType;
		instance.ms = ms;
		instance.buffer = buffer;
		instance.overlay = overlay;
		instance.baseState = baseState;
		return instance;
	}

	// --- 基础物品模型 ---

	public void render(ItemModel model, int light) {
		renderState(light);
	}

	public void renderSolid(ItemModel model, int light) {
		renderState(light);
	}

	public void renderGlowing(ItemModel model, int light) {
		renderState(light);
	}

	public void renderSolidGlowing(ItemModel model, int light) {
		renderState(light);
	}

	public void render(ItemModel model, RenderType type, int light) {
		renderState(light);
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
	 * 之前这里用 {@code Sheets.translucentItemSheet()}（物品图集）⇒ 拿方块图集的
	 * UV 去采样物品图集 ⇒ 完全画不出来（扳手的小齿轮就是这样消失的）。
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

		ms.pushPose();
		ms.translate(-0.5D, -0.5D, -0.5D);
		VertexConsumer vc = buffer.getBuffer(type);
		int before = buffer.recordedVertexCount();
		ModelRenderHelper.renderModel(model, ms, vc, light, overlay);
		int recorded = buffer.recordedVertexCount() - before;
		String key = stack.getItem() + "|" + model.getClass().getSimpleName();
		if (create$gdiag.add(key))
			com.simibubi.create.Create.LOGGER.info("[item-gdiag] item={} model={} quads={}", key, recorded / 4);
		ms.popPose();
	}

	/// TODO 临时诊断（确认后删除）
	private static final java.util.Set<String> create$gdiag = new java.util.HashSet<>();

}
