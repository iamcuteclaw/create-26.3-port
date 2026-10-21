package com.simibubi.create.foundation.item.render;

import java.util.function.Consumer;

import com.mojang.blaze3d.vertex.PoseStack;

import com.simibubi.create.foundation.render.DeferredBufferSource;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

/**
 * 把 {@link CustomRenderedItemModelRenderer} 接到 26.3 的 {@code SpecialModelRenderer} 上。
 * <p>
 * 提交时新建一个 {@link DeferredBufferSource} 让渲染器照旧写顶点，最后统一回放到
 * {@link SubmitNodeCollector#submitCustomGeometry}。
 */
public class CustomItemSpecialRenderer implements SpecialModelRenderer<CustomItemSpecialRenderer.Args> {

	public static final CustomItemSpecialRenderer INSTANCE = new CustomItemSpecialRenderer();

	/** 一次物品绘制的全部输入。 */
	public record Args(ItemStack stack, ItemDisplayContext context, ItemStackRenderState base,
		CustomRenderedItemModelRenderer renderer, net.minecraft.client.renderer.item.ItemModel original) {}

	private static final java.util.Set<String> create$loggedContexts = new java.util.HashSet<>();

	private CustomItemSpecialRenderer() {}

	@Override
	public void submit(@Nullable Args argument, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
		int overlayCoords, boolean hasFoil, int outlineColor) {
		if (argument == null)
			return;

		boolean first = create$loggedContexts.add(argument.context().name());
		if (first) {
			com.simibubi.create.Create.LOGGER.info("[item] special render ctx={} collector={} base={}",
				argument.context(), collector == null ? "null" : collector.getClass()
					.getSimpleName(), argument.base());
		}
		DeferredBufferSource buffer = new DeferredBufferSource();
		argument.renderer()
			.renderByItem(argument.stack(), argument.context(), poseStack, buffer, argument.base(),
				argument.original(), lightCoords, overlayCoords);
		if (first) {
			com.simibubi.create.Create.LOGGER.info("[item] ctx={} recorded={} (empty={})", argument.context(),
				!buffer.isEmpty(), buffer.isEmpty());
		}
		buffer.submit(collector, poseStack);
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
