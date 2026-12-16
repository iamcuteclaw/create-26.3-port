package com.simibubi.create.foundation.item.render;

import java.util.function.Consumer;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

/**
 * 把 {@link CustomRenderedItemModelRenderer} 接到 26.3 的 {@link SpecialModelRenderer} 上。
 * <p>
 * special 回调拿到的是 {@link SubmitNodeCollector}（不是 VertexConsumer），所以自定义几何
 * 不能在这里走 {@code submitCustomGeometry}（prepare 阶段内的二次提交会被丢弃）；而是把
 * collector 传给渲染器，由 {@link PartialItemModelRenderer} 经 {@code submitBlockModel}
 * 提交（BlockModelFeatureRenderer 阶段，晚于 Item 阶段，vanilla 正规通道）。
 */
public class CustomItemSpecialRenderer implements SpecialModelRenderer<CustomItemSpecialRenderer.Args> {

	public static final CustomItemSpecialRenderer INSTANCE = new CustomItemSpecialRenderer();

	/** 一次物品绘制的全部输入。 */
	public record Args(ItemStack stack, ItemDisplayContext context, CustomRenderedItemModelRenderer renderer) {}

	private static final java.util.Set<String> create$contexts = new java.util.HashSet<>();

	private CustomItemSpecialRenderer() {}

	@Override
	public void submit(@Nullable Args argument, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
		int overlayCoords, boolean hasFoil, int outlineColor) {
		// TODO 临时诊断：确认 GUI PiP 路径是否触达 special submit（确认后删除）
		if (create$contexts.add(argument.context().name()))
			com.simibubi.create.Create.LOGGER.info("[item] special submit ctx={} collector={}", argument.context(),
				collector == null ? "null" : collector.getClass().getSimpleName());
		if (argument == null)
			return;

		argument.renderer()
			.renderByItem(argument.stack(), argument.context(), poseStack, collector, lightCoords, overlayCoords);
	}

	@Override
	public void getExtents(Consumer<Vector3fc> output) {
		// 交给静态立方体包围盒即可：这里拿不到当前 stack 的原模型范围
		for (int i = 0; i < 8; i++) {
			float x = (i & 1) == 0 ? -0.5f : 0.5f;
			float y = (i & 2) == 0 ? -0.5f : 0.5f;
			float z = (i & 4) == 0 ? -0.5f : 0.5f;
			output.accept(new org.joml.Vector3f(x, y, z));
		}
	}

	@Override
	public @Nullable Args extractArgument(ItemStack stack) {
		return null;
	}

}
