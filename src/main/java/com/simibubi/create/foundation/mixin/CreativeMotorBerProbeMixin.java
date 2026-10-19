package com.simibubi.create.foundation.mixin;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorRenderer;
import com.simibubi.create.foundation.render.CreateBuffer;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 临时调试探针：CreativeMotorRenderer#getRotatedModel（BER 路径）。
 *
 * 前两个探针都零输出：
 *   - OrientedRotatingVisual 构造器
 *   - RotatingInstance 的setup / setRotationAxis / rotateToFace
 * → 三者都零，说明 **Flywheel Visual 这条路完全没被执行**，
 *   马达实际走的是 BlockEntityRenderer（BER）兜底路径。
 *
 * 所以真正要看的还是 BER 这条链，但这次只在 getRotatedModel
 * 这一个方法上打点，确认「马达到底走哪条路」。
 */
@Mixin(CreativeMotorRenderer.class)
public class CreativeMotorBerProbeMixin {

	private static final Logger LOGGER = LoggerFactory.getLogger("MotorBERProbe");

	private static final java.util.Set<String> PRINTED = java.util.Collections.newSetFromMap(
		new java.util.concurrent.ConcurrentHashMap<>());

	@Inject(method = "getRotatedModel", at = @At("RETURN"))
	private void motorProbe$getRotatedModel(CreativeMotorBlockEntity be, BlockState state,
											CallbackInfoReturnable<CreateBuffer> cir) {
		StringBuilder sb = new StringBuilder();
		sb.append("state=").append(state);
		for (var prop : state.getProperties()) {
			if (prop.getValueClass() == Direction.class)
				sb.append(' ').append(prop.getName()).append('=').append(state.getValue(prop));
		}
		sb.append(" rotationAxis=").append(
			((com.simibubi.create.content.kinetics.base.IRotate) state.getBlock()).getRotationAxis(state));

		if (PRINTED.add(sb.toString()))
			LOGGER.info("[MotorBERProbe] getRotatedModel {}", sb);
	}
}