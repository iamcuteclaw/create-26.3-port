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
 * 头部槽位里画护目镜的**方块模型**。
 *
 * <p>上游 1.21.1 的做法（{@code GogglesModel#applyTransform}）：
 * <pre>
 * if (context == ItemDisplayContext.HEAD)
 *     return AllPartialModels.GOGGLES.get().applyTransform(context, mat, leftHanded);
 * </pre>
 * —— 头部槽位**不画物品图标模型**，改画方块模型（{@code models/block/goggles.json}），
 * 所以护目镜是立体的、清晰的。
 *
 * <p>26.3 的 {@code ItemModel} 没有「变换后换成另一个模型」的钩子（变换来自模型 JSON 的
 * {@code display} 段），所以改成：HEAD 上下文时**不解析物品模型**，改为挂一个特殊模型层，
 * 由本类把方块模型的几何画出来（{@link PartialItemModelRenderer} 的方块模型路径）。
 */
public class GogglesHeadRenderer implements SpecialModelRenderer<BlockStateModel> {

	public static final GogglesHeadRenderer INSTANCE = new GogglesHeadRenderer();

	// 头部槽位的轴向（**实测**得出，与直觉相反）：
	//   -X = 右    +Y = 上    +Z = 后
	// 之前按 "+X 右 / +Z 前" 猜，结果上下、前后都反了。
	/** 绕 Y 轴的额外旋转（度）：0 = 保持模型原朝向（正面朝前）。 */
	private static final float ROTATE_Y = 0f;
	private static final float OFFSET_X = -0.3f;   // 向右
	private static final float OFFSET_Y = +0.5f;   // 向上
	private static final float OFFSET_Z = +0.4f;   // 向后

	private GogglesHeadRenderer() {}

	@Override
	public void submit(BlockStateModel model, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
		int overlayCoords, boolean hasFoil, int outlineColor) {
		if (model == null)
			return;
		DeferredBufferSource buffer = new DeferredBufferSource();
		PartialItemModelRenderer renderer = PartialItemModelRenderer.of(ItemStack.EMPTY, ItemDisplayContext.HEAD,
			poseStack, buffer, overlayCoords, null);

		// 头部槽位里，vanilla 把物品放在**头顶上方**，而护目镜要贴在**脸上**。
		// 模型（models/block/goggles.json）的镜框在 x 4..12 / y 6..9 / z 3..4，
		// 绑带是 z 4..12 的大盒子（绕头一圈）—— 也就是它本身就以"正面贴脸"为前提。
		// ⚠️ 不要加 Y 轴旋转：镜片面本来就是朝前的（模型以"正面贴脸"为前提），
		// 之前看到的"偏向一边"只是**水平位置**没对准，不是朝向问题。
		// 加了 90° 旋转反而让镜片面朝向玩家的右侧。
		GogglesTuning.poll();
		if (GogglesTuning.rotateY() != 0f)
			poseStack.rotateDegrees(Axis.YP, GogglesTuning.rotateY());
		// 把整体挪到脸的位置：向上、向后、向右。
		poseStack.translate(GogglesTuning.x(), GogglesTuning.y(), GogglesTuning.z());
		renderer.render(model, lightCoords);
		buffer.submit(collector, poseStack);
	}

	/** 方块模型与物品栈无关（固定就是 AllPartialModels.GOGGLES），所以这里返回 null。 */
	@Override
	public BlockStateModel extractArgument(ItemStack stack) {
		return null;
	}

	@Override
	public void getExtents(Consumer<Vector3fc> output) {
		// 方块模型大致范围（models/block/goggles.json：x 4..12, y 7..9, z 3..4）
		output.accept(new Vector3f(-0.25f, -0.5f, -0.25f));
		output.accept(new Vector3f(0.25f, 0.5f, 0.25f));
	}
}
