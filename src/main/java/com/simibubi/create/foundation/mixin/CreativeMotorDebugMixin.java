package com.simibubi.create.foundation.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;

import net.minecraft.world.level.block.state.BlockState;

/**
 * 临时调试用：打印 CreativeMotor 的 getRotationAxis 实际返回。
 *
 * 前两版都失败：
 * <ul>
 *   <li>挂 getStateForPlacement —— mixin 已 Mixing 但零输出（该方法未被调用）</li>
 *   <li>挂 KineticBlockEntityRenderer#renderSafe —— 同样零输出
 *       （马达由 Flywheel Visual 接管渲染，不走 BER 路径）</li>
 * </ul>
 * getRotationAxis 是纯函数，任何代码路径（放置、旋转计算、应力检查）只要
 * 用到轴就必定经过，且 Create 的传动系统每tick 都在调。
 *
 * 输出前缀 [CreateDebug]，排查完连同 create.mixins.json 注册项一并删除。
 */
@Mixin(CreativeMotorBlock.class)
public class CreativeMotorDebugMixin {

	@Inject(method = "getRotationAxis", at = @At("RETURN"))
	private void createDebug$logRotationAxis(BlockState state,
											CallbackInfoReturnable<net.minecraft.core.Direction.Axis> cir) {
		String facing = "?";
		for (var prop : state.getProperties()) {
			if ("facing".equals(prop.getName()))
				facing = String.valueOf(state.getValue(prop));
		}
		System.out.println("[CreateDebug] rotationAxis state=" + state
			+ " facing=" + facing
			+ " => " + cir.getReturnValue());
	}
}