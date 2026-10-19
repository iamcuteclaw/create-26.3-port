package com.simibubi.create.foundation.mixin;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;

import net.minecraft.world.level.block.state.BlockState;

/**
 * 临时调试用：在实际的旋转渲染入口打印轴向。
 *
 * 已确认（v4 抓到 5 万条日志）：
 * blockstate 完全正确 —— facing 有 up/west/north/down/east/south 六种且分布正常，
 * getRotationAxis 也返回对应的 y/x/z。所以问题在渲染层。
 *
 * 挂在 standardKineticRotationTransform（KineticBlockEntityRenderer 的静态方法），
 * 它是所有动力部件渲染旋转的共同入口：
 *   读 be.getBlockState().getBlock().getRotationAxis(...)
 *   -> kineticRotationTransform(buffer, be, axis, angle, light)
 *   -> buffer.rotateCentered(angle, Direction.get(POSITIVE, axis))
 *
 * 只打印马达，且去重（按 facing 只打一次），避免刷屏。
 *
 * 输出前缀 [CreateDebug]，排查完连同 create.mixins.json 注册项一并删除。
 */
@Mixin(KineticBlockEntityRenderer.class)
public class CreativeMotorDebugMixin {

	private static final Logger LOGGER = LoggerFactory.getLogger("CreateDebug");

	private static final java.util.Set<String> printed = new java.util.HashSet<>();

	// 目标签名（javap 核对）：
	// static CreateBuffer standardKineticRotationTransform(CreateBuffer, KineticBlockEntity, int)
	// 注意第一个参数是 CreateBuffer，第二个才是 KineticBlockEntity —— 写反会导致
	// InvalidInjectionException: Invalid descriptor。
	@Inject(method = "standardKineticRotationTransform", at = @At("HEAD"))
	private static void createDebug$logTransform(com.simibubi.create.foundation.render.CreateBuffer buffer,
													KineticBlockEntity be,
													int light,
													CallbackInfoReturnable<com.simibubi.create.foundation.render.CreateBuffer> cir) {
		if (!(be instanceof CreativeMotorBlockEntity))
			return;

		BlockState state = be.getBlockState();
		net.minecraft.core.Direction.Axis axis =
			((com.simibubi.create.content.kinetics.base.IRotate) state.getBlock()).getRotationAxis(state);

		String facing = "?";
		for (var prop : state.getProperties()) {
			if ("facing".equals(prop.getName()))
				facing = String.valueOf(state.getValue(prop));
		}

		if (printed.add(facing))
			LOGGER.info("[CreateDebug] ROT facing={} axis={} -> rotateDirection={} pos={}",
				facing, axis,
				net.minecraft.core.Direction.get(net.minecraft.core.Direction.AxisDirection.POSITIVE, axis),
				be.getBlockPos());
	}
}