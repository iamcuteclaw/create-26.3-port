package com.simibubi.create.content.equipment.goggles;

import java.util.function.Consumer;

import org.joml.Vector3f;
import org.joml.Vector3fc;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import com.simibubi.create.foundation.item.render.PartialItemModelRenderer;
import com.simibubi.create.foundation.render.DeferredBufferSource;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 头部槽位里画护目镜的**方块模型**（上游 1.21.1 的做法）。
 *
 * <p>上游 {@code GogglesModel#applyTransform}：
 * <pre>
 * if (context == ItemDisplayContext.HEAD)
 *     return AllPartialModels.GOGGLES.get().applyTransform(context, mat, leftHanded);
 * </pre>
 * 头部槽位不画物品图标模型，改画方块模型（{@code models/block/goggles.json}），
 * 于是护目镜是**立体的**：一个 8×8×8 单位的紫色绑带方块（正好罩住头）+ 正面黄铜镜片。
 *
 * <p>26.3 的 {@code ItemModel} 没有「变换后换成另一个模型」的钩子，所以改成：
 * HEAD 上下文时**不解析物品模型**，挂一个特殊模型层，由本类画方块模型的几何。
 * 位置/缩放/旋转由 {@link GogglesTuning} 实时可调。
 */
public class GogglesHeadRenderer implements SpecialModelRenderer<BlockStateModel> {

	public static final GogglesHeadRenderer INSTANCE = new GogglesHeadRenderer();

	private GogglesHeadRenderer() {}

	@Override
	public void submit(BlockStateModel model, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
		int overlayCoords, boolean hasFoil, int outlineColor) {
		if (model == null)
			return;
		GogglesTuning.poll();

		DeferredBufferSource buffer = new DeferredBufferSource();
		PartialItemModelRenderer renderer = PartialItemModelRenderer.of(ItemStack.EMPTY, ItemDisplayContext.HEAD,
			poseStack, buffer, overlayCoords, null);

		// 26.3 的头部槽位变换与 1.21.1 不同（物品放在头顶上方、缩放也不是 0.5），
		// 所以这里自己补偿：先缩放到「头的尺寸」，再平移/旋转到脸上。
		poseStack.scale(GogglesTuning.scale(), GogglesTuning.scale(), GogglesTuning.scale());
		if (GogglesTuning.rotateY() != 0f)
			poseStack.rotateDegrees(Axis.YP, GogglesTuning.rotateY());
		poseStack.translate(GogglesTuning.x(), GogglesTuning.y(), GogglesTuning.z());

		renderer.render(model, lightCoords);
		buffer.submit(collector, poseStack);
	}

	@Override
	public BlockStateModel extractArgument(ItemStack stack) {
		return null;
	}

	@Override
	public void getExtents(Consumer<Vector3fc> output) {
		output.accept(new Vector3f(-0.25f, -0.5f, -0.25f));
		output.accept(new Vector3f(0.25f, 0.5f, 0.25f));
	}
}
