package com.simibubi.create.content.kinetics.base;

import com.simibubi.create.foundation.render.CreateBuffers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.KineticDebugger;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.client.render.CachedBuffers;
import com.simibubi.create.foundation.render.CreateBuffer;
import net.createmod.catnip.api.client.render.SuperByteBufferCache;
import net.createmod.catnip.api.theme.Color;
import net.minecraft.client.Minecraft;
import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.simibubi.create.foundation.render.RenderTypes;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import net.minecraft.client.resources.model.geometry.BakedQuad;

public class KineticBlockEntityRenderer<T extends KineticBlockEntity> extends SafeBlockEntityRenderer<T> {

	public static final SuperByteBufferCache.Compartment<BlockState> KINETIC_BLOCK = new SuperByteBufferCache.Compartment<>();
	public static boolean rainbowMode = false;

	public KineticBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	protected void renderSafe(T be, float partialTicks, PoseStack ms, DeferredBufferSource buffer,
							  int light, int overlay) {
		if (VisualizationManager.supportsVisualization(be.getLevel())) return;

		BlockState state = getRenderedBlockState(be);
		RenderType type = getRenderType(be, state);
		renderRotatingBuffer(be, getRotatedModel(be, state), ms, buffer.getBuffer(type), light);
	}

	protected BlockState getRenderedBlockState(T be) {
		return be.getBlockState();
	}

	protected RenderType getRenderType(T be, BlockState state) {
		// 26.3：模型不再声明 RenderType 集合，改为按四边形的 ChunkSectionLayer 判定透明度
		BlockStateModel model = Minecraft.getInstance()
			.getModelManager()
			.getBlockStateModelSet()
			.get(state);
		if (model.hasMaterialFlag(BakedQuad.FLAG_TRANSLUCENT))
			return RenderTypes.translucent();
		return RenderTypes.cutoutMipped();
	}

	protected CreateBuffer getRotatedModel(T be, BlockState state) {
		return CreateBuffers.wrap(CachedBuffers.block(KINETIC_BLOCK, state));
	}

	public static void renderRotatingKineticBlock(KineticBlockEntity be, BlockState renderedState, PoseStack ms,
												  VertexConsumer buffer, int light) {
		CreateBuffer superByteBuffer = CreateBuffers.wrap(CachedBuffers.block(KINETIC_BLOCK, renderedState));
		renderRotatingBuffer(be, superByteBuffer, ms, buffer, light);
	}

	public static void renderRotatingBuffer(KineticBlockEntity be, CreateBuffer superBuffer, PoseStack ms,
											VertexConsumer buffer, int light) {
		standardKineticRotationTransform(superBuffer, be, light).renderInto(ms, buffer);
	}

	public static float getAngleForBe(KineticBlockEntity be, final BlockPos pos, Axis axis) {
		float time = AnimationTickHolder.getRenderTime();
		float offset = getRotationOffsetForPosition(be, pos, axis);
		float angle = ((time * be.getSpeed() * 3f / 10 + offset) % 360) / 180 * (float) Math.PI;
		return angle;
	}

public static CreateBuffer standardKineticRotationTransform(CreateBuffer buffer, KineticBlockEntity be,
															   int light) {
		final BlockPos pos = be.getBlockPos();
		BlockState state = be.getBlockState();
		Axis axis = ((IRotate) state.getBlock()).getRotationAxis(state);
		return kineticRotationTransform(buffer, be, axis, getAngleForBe(be, pos, axis), light,
				getRotationDirection(state, axis));
	}

	/**
	 * mc26.3: {@link Axis} 与 {@link Direction} 是分离的，{@code getRotationAxis} 只给出轴、不含朝向。
	 * 旋转的**方向**必须从方块状态的 {@code facing} 属性取，否则 west/north 会被当成 east/south
	 * （Y 轴取反看不出问题，所以只有水平轴暴露）。
	 * 旋转动画始终绕**轴的正方向**。
	 *
	 * <p>上游 1.21.1 就是这样（没有这个方法，直接用 Direction.get(POSITIVE, axis)）。
	 * 端口曾在 6acccc4ea 改成「优先用方块的 facing」，但 facing 可能是负方向
	 * （DOWN/WEST），会让整个旋转轴反过来 → 手柄转向与实际旋转相反。
	 *
	 * <p>动画要表达的是「方块在转」，所以轴 = 方块的旋转轴（正方向），
	 * 与网络的转向基准一致；**模型自身的朝向由 partialFacing 负责，不该影响动画轴**。
	 */
	private static Direction getRotationDirection(BlockState state, Axis axis) {
		return Direction.get(AxisDirection.POSITIVE, axis);
	}

	public static CreateBuffer kineticRotationTransform(CreateBuffer buffer, KineticBlockEntity be, Axis axis,
													   float angle, int light) {
		return kineticRotationTransform(buffer, be, axis, angle, light,
				Direction.get(AxisDirection.POSITIVE, axis));
	}

	public static CreateBuffer kineticRotationTransform(CreateBuffer buffer, KineticBlockEntity be, Axis axis,
													   float angle, int light, Direction rotationDirection) {
		buffer.light(light);
		// mc26.3：变换叠加顺序是 getRotatedModel(rotateToFace) → 本方法的旋转动画，
		// 而 PoseStack 是**后乘**，所以总变换为 T = R_face · R_spin ——
		// 旋转动画作用在 **模型空间**（即 R_face 之前的坐标系）。
		//
		// 被 rotateToFace 转过的 buffer，朝向由 R_face 提供，动画必须绕
		// **模型自身轴**（rotateToFace 时记在 buffer 上）转：
		//   shaft_half 等 → SOUTH(+Z)；齿轮类 partialFacingVertical → UP(+Y)
		// 传世界空间的 rotationDirection 只在 facing 恰好与该轴重合时才碰巧正确，
		// 其余会绕错轴（表现为「都变成绕 Z 轴转」/「水平轮面绕水平轴翻滚」）。
		//
		// 未被 rotateToFace 的 buffer（blockstate 烘焙的普通方块模型），
		// buffer 空间 == 世界空间，此时绕世界方向旋转才是对的。
		Direction modelAxis = buffer.getModelAxis();
		// TEMP 诊断（#3 旋转轴）：每类方块打一次，看清楚是哪一层给出了错误的轴
		if (com.simibubi.create.content.kinetics.KineticConflictDebug.logOnce("ber-axis",
			be.getBlockState().getBlock())) {
			com.simibubi.create.content.kinetics.KineticConflictDebug.log("ber-axis", "block="
				+ be.getBlockState().getBlock() + " stateAxis=" + axis + " modelAxis=" + modelAxis
				+ " rotationDirection=" + rotationDirection + " angle=" + angle);
		}
		buffer.rotateCentered(angle, modelAxis != null ? modelAxis : rotationDirection);

		if (KineticDebugger.isActive()) {
			rainbowMode = true;
			buffer.color(be.hasNetwork() ? Color.generateFromLong(be.network) : Color.WHITE);
		} else {
			float overStressedEffect = be.effects.overStressedEffect;
			if (overStressedEffect != 0) {
				boolean overstressed = overStressedEffect > 0;
				Color color = overstressed ? Color.RED : Color.SPRING_GREEN;
				float weight = overstressed ? overStressedEffect : -overStressedEffect;

				buffer.color(Color.WHITE.mixWith(color, weight));
			} else {
				buffer.color(Color.WHITE);
			}
		}

		return buffer;
	}

	public static float getRotationOffsetForPosition(KineticBlockEntity be, final BlockPos pos, final Axis axis) {
		return KineticBlockEntityVisual.rotationOffset(be.getBlockState(), axis, pos) + be.getRotationAngleOffset(axis);
	}

	public static BlockState shaft(Axis axis) {
		return AllBlocks.SHAFT.getDefaultState()
			.setValue(BlockStateProperties.AXIS, axis);
	}

	public static Axis getRotationAxisOf(KineticBlockEntity be) {
		return ((IRotate) be.getBlockState()
			.getBlock()).getRotationAxis(be.getBlockState());
	}

}
