package com.simibubi.create.foundation.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.foundation.debug.RenderProbe;
import com.simibubi.create.foundation.render.CreateBuffer;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 临时调试探针 4/4：renderRotatingBuffer
 *
 * 在矩阵最终 renderInto 之前打印 PoseStack 的实际旋转四元数 ——
 * 这能直接看出「最终模型被转成了什么朝向」，
 * 与方块状态的 facing 一对比，就能判断问题出在变换链还是模型本身。
 */
@Mixin(KineticBlockEntityRenderer.class)
public class KineticBufferProbeMixin {

	// 签名（javap 核对）：
	// static void renderRotatingBuffer(KineticBlockEntity, CreateBuffer, PoseStack, VertexConsumer, int)
	@Inject(method = "renderRotatingBuffer", at = @At("HEAD"))
	private static void kineticProbe$renderRotatingBuffer(KineticBlockEntity be, CreateBuffer buffer,
														   PoseStack ms,
														   com.mojang.blaze3d.vertex.VertexConsumer consumer,
														   int light, CallbackInfo ci) {
		if (!(be instanceof CreativeMotorBlockEntity))
			return;
		BlockState state = be.getBlockState();
		// 26.3 的 PoseStack 不再暴露 last()（poses 为私有字段），
		// 无法直接读最终四元数；旋转轴信息已由 P5-axisVec 覆盖。
		RenderProbe.once("P6-renderRotatingBuffer", be.getBlockPos().toShortString(),
			"facing=[" + RenderProbe.describeFacings(state) + "] light=" + light);
	}

	// 标准渲染变换链的最后一环：kineticRotationTransform(buffer, be, axis, angle, light, dir)
	@Inject(method = "kineticRotationTransform(Lcom/simibubi/create/foundation/render/CreateBuffer;"
		+ "Lcom/simibubi/create/content/kinetics/base/KineticBlockEntity;"
		+ "Lnet/minecraft/core/Direction$Axis;FILnet/minecraft/core/Direction;)Lcom/simibubi/create/foundation/render/CreateBuffer;", at = @At("HEAD"))
	private static void kineticProbe$transformDirection(
			CreateBuffer buffer, KineticBlockEntity be, Direction.Axis axis,
			float angle, int light, Direction rotationDirection,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<
				com.simibubi.create.foundation.render.CreateBuffer> cir) {
		if (!(be instanceof CreativeMotorBlockEntity))
			return;
		RenderProbe.once("P7-transformDir", be.getBlockPos().toShortString(),
			"axis=" + axis + " rotationDirection=" + rotationDirection
				+ " angle=" + String.format("%.3f", angle));
	}
}