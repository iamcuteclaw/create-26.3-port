package com.simibubi.create.foundation.mixin;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;

import net.minecraft.world.level.block.state.BlockState;

/**
 * 临时调试用：打印 CreativeMotor 的 getRotationAxis 实际返回。
 *
 * 三版失败记录：
 * <ul>
 *   <li>v1 getStateForPlacement —— Mixing 成功但零输出</li>
 *   <li>v2 KineticBlockEntityRenderer#renderSafe —— Mixing 成功但零输出
 *       （马达由 Flywheel Visual 渲染，不走 BER）</li>
 *   <li>v3 getRotationAxis + System.out —— Mixing 成功但零输出</li>
 * </ul>
 *
 * v4 改动：
 * <ul>
 *   <li>改用 slf4j Logger（Create 自己的日志系统），System.out 可能被吞</li>
 *   <li>加 @Inject 到 HEAD + RETURN 两处，能区分「方法没被调」还是「注入没生效」</li>
 *   <li>同时注入 DirectionalKineticBlock#getPreferredFacing（父类，判定入口）</li>
 * </ul>
 *
 * 输出前缀 [CreateDebug]，排查完连同 create.mixins.json 注册项一并删除。
 */
@Mixin(CreativeMotorBlock.class)
public class CreativeMotorDebugMixin {

	private static final Logger LOGGER = LoggerFactory.getLogger("CreateDebug");

	private static boolean printed = false;

	@Inject(method = "getRotationAxis", at = @At("HEAD"))
	private void createDebug$axisHead(BlockState state, CallbackInfoReturnable<net.minecraft.core.Direction.Axis> cir) {
		LOGGER.info("[CreateDebug] >>> getRotationAxis CALLED state={}", state);
	}

	@Inject(method = "getRotationAxis", at = @At("RETURN"))
	private void createDebug$axisReturn(BlockState state, CallbackInfoReturnable<net.minecraft.core.Direction.Axis> cir) {
		String facing = "?";
		for (var prop : state.getProperties()) {
			if ("facing".equals(prop.getName()))
				facing = String.valueOf(state.getValue(prop));
		}
		if (!printed) {
			printed = true;
			LOGGER.info("[CreateDebug] ROTATION AXIS facing={} => {}", facing, cir.getReturnValue());
		}
	}
}