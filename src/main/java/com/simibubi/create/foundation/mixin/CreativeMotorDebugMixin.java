package com.simibubi.create.foundation.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 临时调试用：打印 CreativeMotor（创造马达）的实际状态与轴向判定。
 *
 * 现象（用户报告）：放置后旋转轴被「强制横过来」，但该绕哪轴仍绕哪轴。
 * 需要确认到底是 blockstate 的 FACING 被写错，还是渲染层变换出错。
 *
 * 诊断要点：
 * <ul>
 *   <li>{@code [CreateDebug] place} —— getStateForPlacement 最终写入了什么 FACING</li>
 *   <li>{@code [CreateDebug] axis} —— getRotationAxis 从 FACING 推出来的轴</li>
 *   <li>{@code [CreateDebug] neighbour} —— 相邻 IRotate 方块的轴，用于对比</li>
 * </ul>
 * 排查完请连同 create.mixins.json 的注册项一起删除。
 */
@Mixin(CreativeMotorBlock.class)
public class CreativeMotorDebugMixin {

	@Inject(method = "getStateForPlacement", at = @At("RETURN"))
	private static void createDebug$logPlacement(net.minecraft.world.item.context.BlockPlaceContext context,
												CallbackInfoReturnable<BlockState> cir) {
		BlockState result = cir.getReturnValue();
		if (result == null)
			return;

		Direction facing = result.getValue(CreativeMotorBlock.FACING);
		CreativeMotorBlock self = (CreativeMotorBlock) result.getBlock();
		net.minecraft.core.Direction.Axis rotationAxis = self.getRotationAxis(result);

		StringBuilder sb = new StringBuilder();
		sb.append("[CreateDebug] place pos=").append(context.getClickedPos());
		sb.append(" clickedFace=").append(context.getClickedFace());
		sb.append(" placementDir=").append(context.getNearestLookingDirection());
		sb.append(" playerYaw=").append(context.getPlayer() != null ? context.getPlayer().getYRot() : "n/a");
		sb.append(" => FACING=").append(facing);
		sb.append(" axis=").append(rotationAxis);
		sb.append(" horizontalOnly=").append(rotationAxis != net.minecraft.core.Direction.Axis.Y);

		System.out.println(sb);
	}

	@Inject(method = "getRotationAxis", at = @At("RETURN"))
	private static void createDebug$logRotationAxis(BlockState state,
													CallbackInfoReturnable<Direction.Axis> cir) {
		System.out.println("[CreateDebug] axis state=" + state
			+ " FACING=" + state.getValue(CreativeMotorBlock.FACING)
			+ " => " + cir.getReturnValue());
	}
}