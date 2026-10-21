package com.simibubi.create.content.kinetics.saw;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ContraptionMatrices;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import com.simibubi.create.foundation.render.CreateBuffers;
import net.createmod.catnip.api.client.render.CachedBuffers;
import com.simibubi.create.foundation.render.CreateBuffer;
import net.createmod.catnip.api.math.VecHelper;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import com.simibubi.create.foundation.item.render.ItemRenderHelper;
import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.simibubi.create.foundation.render.RenderTypes;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.simibubi.create.foundation.render.LightHelper;

public class SawRenderer extends SafeBlockEntityRenderer<SawBlockEntity> {

	public SawRenderer(BlockEntityRendererProvider.Context context) {}

	@Override
	protected void renderSafe(SawBlockEntity be, float partialTicks, PoseStack ms, DeferredBufferSource buffer, int light,
		int overlay) {
		renderBlade(be, ms, buffer, light);
		renderItems(be, partialTicks, ms, buffer, light, overlay);
		FilteringRenderer.renderOnBlockEntity(be, partialTicks, ms, buffer, light, overlay);

		if (VisualizationManager.supportsVisualization(be.getLevel()))
			return;

		renderShaft(be, ms, buffer, light, overlay);
	}

	protected void renderBlade(SawBlockEntity be, PoseStack ms, DeferredBufferSource buffer, int light) {
		BlockState blockState = be.getBlockState();
		PartialModel partial;
		float speed = be.getSpeed();
		boolean rotate = false;

		if (SawBlock.isHorizontal(blockState)) {
			if (speed > 0) {
				partial = AllPartialModels.SAW_BLADE_HORIZONTAL_ACTIVE;
			} else if (speed < 0) {
				partial = AllPartialModels.SAW_BLADE_HORIZONTAL_REVERSED;
			} else {
				partial = AllPartialModels.SAW_BLADE_HORIZONTAL_INACTIVE;
			}
		} else {
			if (be.getSpeed() > 0) {
				partial = AllPartialModels.SAW_BLADE_VERTICAL_ACTIVE;
			} else if (speed < 0) {
				partial = AllPartialModels.SAW_BLADE_VERTICAL_REVERSED;
			} else {
				partial = AllPartialModels.SAW_BLADE_VERTICAL_INACTIVE;
			}

			if (blockState.getValue(SawBlock.AXIS_ALONG_FIRST_COORDINATE))
				rotate = true;
		}

		// 刀片模型自身沿 +Z 伸出（blade_horizontal/vertical 的几何都是 z=11→18/19），
		// 必须转到方块的 FACING 方向。上游用的是 CachedBuffers.partialFacing(partial, state)，
		// 移植时换成了普通的 partial(...) —— **丢了这一步朝向变换**，
		// 于是刀片永远朝 +Z（正好是 hasShaftTowards 说的「动力输入那侧」），
		// 表现为「锯片始终和动力输入处重合」。
		//
		// ⚠️ 顺序：上游 1.21.1 的 SuperByteBuffer 是**立即烘焙**（新变换乘在左边，
		// 作用在方块空间），而我们的 transforms() 是 PoseStack **后乘**（新变换作用在
		// 已有变换之后的模型空间）。两者顺序正好相反，所以这里必须**先**推 rotateCentered、
		// **再**做 rotateToFace，合成为 R_extra·R_face 才等价于上游的「先摆正、再绕世界的
		// 竖直轴转 90°」。
		//
		// 反了会怎样：朝下放的锯子（FACING=DOWN）刀片中心相对坐标 (0,0,6.5)，
		//   上游 R90·R_face → 先转成 (0,-6.5,0)，再绕竖直轴转（不变）= 垂直挂在正下方 ✓
		//   我们 R_face·R90 → 先在平面内转成 (6.5,0,0)，再摆正 = 横在方块右边 ✗
		CreateBuffer superBuffer = CreateBuffers.partial(partial, blockState);
		if (rotate) {
			superBuffer.rotateCentered(AngleHelper.rad(90), Direction.UP);
		}
		CreateBuffers.rotateToFace(superBuffer, blockState.getValue(SawBlock.FACING), 0, Direction.SOUTH);
		superBuffer.color(0xFFFFFF)
			.light(light)
			.renderInto(ms, buffer.getBuffer(RenderTypes.cutoutMipped()));
	}

	protected void renderShaft(SawBlockEntity be, PoseStack ms, DeferredBufferSource buffer, int light, int overlay) {
		KineticBlockEntityRenderer.renderRotatingBuffer(be, getRotatedModel(be), ms,
			buffer.getBuffer(RenderTypes.solid()), light);
	}

	protected void renderItems(SawBlockEntity be, float partialTicks, PoseStack ms, DeferredBufferSource buffer, int light,
		int overlay) {
		if (be.getBlockState()
			.getValue(SawBlock.FACING) != Direction.UP)
			return;
		if (be.inventory.isEmpty())
			return;

		boolean alongZ = !be.getBlockState()
			.getValue(SawBlock.AXIS_ALONG_FIRST_COORDINATE);

		float duration = be.inventory.recipeDuration;
		boolean moving = duration != 0;
		float offset = moving ? (float) (be.inventory.remainingTime) / duration : 0;
		float processingSpeed = Mth.clamp(Math.abs(be.getSpeed()) / 32, 1, 128);
		if (moving) {
			offset = Mth.clamp(offset + ((-partialTicks + .5f) * processingSpeed) / duration, 0.125f, 1f);
			if (!be.inventory.appliedRecipe)
				offset += 1;
			offset /= 2;
		}

		if (be.getSpeed() == 0)
			offset = .5f;
		if (be.getSpeed() < 0 ^ alongZ)
			offset = 1 - offset;

		int outputs = 0;
		for (int i = 1; i < be.inventory.getSlots(); i++)
			if (!be.inventory.getStackInSlot(i)
				.isEmpty())
				outputs++;

		ms.pushPose();
		if (alongZ)
			ms.rotate(Axis.YP.rotationDegrees(90));
		ms.translate(outputs <= 1 ? .5 : .25, 0, offset);
		ms.translate(alongZ ? -1 : 0, 0, 0);

		int renderedI = 0;
		for (int i = 0; i < be.inventory.getSlots(); i++) {
			ItemStack stack = be.inventory.getStackInSlot(i);
			if (stack.isEmpty())
				continue;

			boolean blockItem = ItemRenderHelper.isGui3d(stack);

			ms.pushPose();
			ms.translate(0, blockItem ? .925f : 13f / 16f, 0);

			if (i > 0 && outputs > 1) {
				ms.translate((0.5 / (outputs - 1)) * renderedI, 0, 0);
				TransformStack.of(ms)
					.nudge(i * 133);
			}

			boolean box = PackageItem.isPackage(stack);
			if (box) {
				ms.translate(0, 4 / 16f, 0);
				ms.scale(1.5f, 1.5f, 1.5f);
			} else
				ms.scale(.5f, .5f, .5f);

			if (!box)
				ms.rotate(Axis.XP.rotationDegrees(90));

			ItemRenderHelper.render(stack, ItemDisplayContext.FIXED, ms, buffer, light, overlay);
			renderedI++;

			ms.popPose();
		}

		ms.popPose();
	}

	protected CreateBuffer getRotatedModel(KineticBlockEntity be) {
		BlockState state = be.getBlockState();
		if (state.getValue(FACING)
			.getAxis()
			.isHorizontal()) {
			// 水平锯的连接杆（轴）指向 FACING 的反方向（见 SawBlock#hasShaftTowards）。
			//
			// mc26.3：PartialModel **不吃 blockstate 的 x/y 旋转**，
			// 所以上游那种「把 state 旋转 180° 再烘焙」的手法在这里失效 ——
			// 模型会保持默认朝向（+Z）⇒ 表现为「连接杆锁定 Z+」。
			// 改用 partialFacing 显式把 SHAFT_HALF（伸出方向 +Z）摆到轴方向。
			return CreateBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state,
				state.getValue(FACING).getOpposite());
		}
		return CreateBuffers.wrap(CachedBuffers.block(KineticBlockEntityRenderer.KINETIC_BLOCK, getRenderedBlockState(be)));
	}

	protected BlockState getRenderedBlockState(KineticBlockEntity be) {
		return KineticBlockEntityRenderer.shaft(KineticBlockEntityRenderer.getRotationAxisOf(be));
	}

	public static void renderInContraption(MovementContext context, VirtualRenderWorld renderWorld,
		ContraptionMatrices matrices, DeferredBufferSource buffer) {
		BlockState state = context.state;
		Direction facing = state.getValue(SawBlock.FACING);

		Vec3 facingVec = Vec3.atLowerCornerOf(context.state.getValue(SawBlock.FACING)
			.getUnitVec3i());
		facingVec = context.rotation.apply(facingVec);

		Direction closestToFacing = Direction.getApproximateNearest(facingVec.x, facingVec.y, facingVec.z);

		boolean horizontal = closestToFacing.getAxis()
			.isHorizontal();
		boolean backwards = VecHelper.isVecPointingTowards(context.relativeMotion, facing.getOpposite());
		boolean moving = context.getAnimationSpeed() != 0;
		boolean shouldAnimate =
			(context.contraption.stalled && horizontal) || (!context.contraption.stalled && !backwards && moving);

		CreateBuffer superBuffer;
		if (SawBlock.isHorizontal(state)) {
			if (shouldAnimate)
				superBuffer = CreateBuffers.partial(AllPartialModels.SAW_BLADE_HORIZONTAL_ACTIVE, state);
			else
				superBuffer = CreateBuffers.partial(AllPartialModels.SAW_BLADE_HORIZONTAL_INACTIVE, state);
		} else {
			if (shouldAnimate)
				superBuffer = CreateBuffers.partial(AllPartialModels.SAW_BLADE_VERTICAL_ACTIVE, state);
			else
				superBuffer = CreateBuffers.partial(AllPartialModels.SAW_BLADE_VERTICAL_INACTIVE, state);
		}

		superBuffer.transform(matrices.getModel())
			.center()
			.rotateYDegrees(AngleHelper.horizontalAngle(facing))
			.rotateXDegrees(AngleHelper.verticalAngle(facing));

		if (!SawBlock.isHorizontal(state)) {
			superBuffer.rotateZDegrees(state.getValue(SawBlock.AXIS_ALONG_FIRST_COORDINATE) ? 90 : 0);
		}

		superBuffer.uncenter()
			.light(LightHelper.getLightColor(renderWorld, context.localPos))
			.useLevelLight(context.world, matrices.getWorld())
			.renderInto(matrices.getViewProjection(), buffer.getBuffer(RenderTypes.cutoutMipped()));
	}

}
