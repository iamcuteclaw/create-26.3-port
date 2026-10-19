package com.simibubi.create.foundation.mixin;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.foundation.render.CreateBuffer;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 临时调试探针：renderRotatingBuffer —— BER 渲染的最后一环。
 *
 * 已确认走到BER（上一版getRotatedModel 探针有 6 行输出，六种朝向全对）。
 * 这一环是「把 buffer 渲染到屏幕上」之前的最后一步：
 *   standardKineticRotationTransform(buffer, be, light)
 *     -> kineticRotationTransform(...)  ← 内部 rotateCentered
 * 这里打印 buffer 的最终变换状态。
 *
 * 注意 26.3 的 PoseStack 不再暴露 last()，改用 CreateBuffer.transforms()。
 */
@Mixin(KineticBlockEntityRenderer.class)
public class RenderBufferProbeMixin {

	private static final Logger LOGGER = LoggerFactory.getLogger("RenderBufferProbe");

	private static final java.util.Set<String> PRINTED = java.util.Collections.newSetFromMap(
		new java.util.concurrent.ConcurrentHashMap<>());

	// 签名（javap 核对）：
	// static void renderRotatingBuffer(KineticBlockEntity, CreateBuffer, PoseStack, VertexConsumer, int)
	@Inject(method = "renderRotatingBuffer", at = @At("HEAD"))
	private static void renderProbe$rotatingBuffer(KineticBlockEntity be, CreateBuffer buffer,
												   PoseStack ms,
												   com.mojang.blaze3d.vertex.VertexConsumer consumer,
												   int light, CallbackInfo ci) {
		if (!(be instanceof CreativeMotorBlockEntity))
			return;
		BlockState state = be.getBlockState();
		StringBuilder sb = new StringBuilder();
		for (var prop : state.getProperties()) {
			if (prop.getValueClass() == Direction.class)
				sb.append(prop.getName()).append('=').append(state.getValue(prop)).append(' ');
		}
		if (!PRINTED.add(sb.toString()))
			return;
		LOGGER.info("[RenderBufferProbe] renderRotatingBuffer {}", sb);
	}

	// 签名：static CreateBuffer kineticRotationTransform(CreateBuffer, KineticBlockEntity, Axis, float, int, Direction)
	@Inject(method = "kineticRotationTransform(Lcom/simibubi/create/foundation/render/CreateBuffer;"
		+ "Lcom/simibubi/create/content/kinetics/base/KineticBlockEntity;"
		+ "Lnet/minecraft/core/Direction$Axis;FILnet/minecraft/core/Direction;)"
		+ "Lcom/simibubi/create/foundation/render/CreateBuffer;", at = @At("RETURN"))
	private static void renderProbe$transform(
			CreateBuffer buffer, KineticBlockEntity be, Direction.Axis axis,
			float angle, int light, Direction rotationDirection,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<CreateBuffer> cir) {
		if (!(be instanceof CreativeMotorBlockEntity))
			return;
		BlockState state = be.getBlockState();
		StringBuilder sb = new StringBuilder();
		for (var prop : state.getProperties()) {
			if (prop.getValueClass() == Direction.class)
				sb.append(prop.getName()).append('=').append(state.getValue(prop));
		}
		if (!PRINTED.add("t:" + sb))
			return;
		LOGGER.info("[RenderBufferProbe] transform facing={} axis={} rotationDirection={} angle={}",
			sb, axis, rotationDirection, String.format("%.3f", angle));
	}
}