package com.simibubi.create.foundation.mixin;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.RotatingInstance;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;

import net.minecraft.core.Direction;

/**
 * 临时调试探针：RotatingInstance 实例的最终状态。
 *
 * 这是 Flywheel 渲染管线的最后一环 —— 探针数据全部打到这里：
 *   - setRotationAxis(axis) 决定实例的 rotationAxis 字节（绕哪个轴转）
 *   - rotation 四元数决定模型朝向（由 rotateToFace 设置）
 *
 * 之前 OrientedVisualProbeMixin 零输出，说明马达可能压根没走
 * OrientedRotatingVisual —— 这次直接盯实例层。
 */
@Mixin(RotatingInstance.class)
public class RotatingInstanceProbeMixin {

	private static final Logger LOGGER = LoggerFactory.getLogger("RotatingProbe");

	private static final java.util.Set<String> PRINTED = java.util.Collections.newSetFromMap(
		new java.util.concurrent.ConcurrentHashMap<>());

	// setRotationAxis(Direction.Axis)
	@Inject(method = "setRotationAxis(Lnet/minecraft/core/Direction$Axis;)Lcom/simibubi/create/content/kinetics/base/RotatingInstance;",
		at = @At("RETURN"))
	private void rotatingProbe$setRotationAxis(Direction.Axis axis,
											   CallbackInfoReturnable<RotatingInstance> cir) {
		if (PRINTED.add("axis:" + axis))
			LOGGER.info("[RotatingProbe] setRotationAxis({}) -> POSITIVE={}", axis,
				Direction.get(Direction.AxisDirection.POSITIVE, axis));
	}

	// setup(KineticBlockEntity, Axis, float)
	@Inject(method = "setup(Lcom/simibubi/create/content/kinetics/base/KineticBlockEntity;"
		+ "Lnet/minecraft/core/Direction$Axis;F)Lcom/simibubi/create/content/kinetics/base/RotatingInstance;",
		at = @At("RETURN"))
	private void rotatingProbe$setup(KineticBlockEntity be, Direction.Axis axis, float speed,
									 CallbackInfoReturnable<RotatingInstance> cir) {
		if (!(be instanceof CreativeMotorBlockEntity))
			return;
		RotatingInstance self = cir.getReturnValue();
		var q = self.rotation;
		String key = be.getBlockState().toString();
		if (!PRINTED.add("setup:" + key))
			return;
		LOGGER.info("[RotatingProbe] setup state={} axis={} quat=({},{},{},{}) rotAxisByte=({},{},{})",
			be.getBlockState(), axis,
			q.x(), q.y(), q.z(), q.w(),
			self.rotationAxisX, self.rotationAxisY, self.rotationAxisZ);
	}

	// rotateToFace(Direction from, Direction orientation)
	@Inject(method = "rotateToFace(Lnet/minecraft/core/Direction;Lnet/minecraft/core/Direction;)"
		+ "Lcom/simibubi/create/content/kinetics/base/RotatingInstance;", at = @At("RETURN"))
	private void rotatingProbe$rotateToFace(Direction from, Direction orientation,
											CallbackInfoReturnable<RotatingInstance> cir) {
		if (!PRINTED.add("r2f:" + from + "->" + orientation))
			return;
		RotatingInstance self = cir.getReturnValue();
		var q = self.rotation;
		LOGGER.info("[RotatingProbe] rotateToFace({} -> {}) step {} to {} quat=({},{},{},{})",
			from, orientation,
			from.getStepX() + "," + from.getStepY() + "," + from.getStepZ(),
			orientation.getStepX() + "," + orientation.getStepY() + "," + orientation.getStepZ(),
			q.x(), q.y(), q.z(), q.w());
	}
}