package com.simibubi.create.foundation.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorRenderer;
import com.simibubi.create.foundation.debug.RenderProbe;
import com.simibubi.create.foundation.render.CreateBuffer;

import net.minecraft.world.level.block.state.BlockState;

/**
 * 临时调试探针 1/4：CreativeMotorRenderer#getRotatedModel
 *
 * 回答：马达渲染时拿到的是哪个方块状态、产出什么 buffer。
 * 若这里的 state 已正确但画面仍错，说明错在下游的变换链。
 */
@Mixin(CreativeMotorRenderer.class)
public class CreativeMotorProbeMixin {

	@Inject(method = "getRotatedModel", at = @At("RETURN"))
	private void creativeMotorProbe$rotatedModel(CreativeMotorBlockEntity be, BlockState state,
													CallbackInfoReturnable<CreateBuffer> cir) {
		RenderProbe.once("P1-getRotatedModel", be.getBlockPos().toShortString(),
			"state=" + state + " facings=[" + RenderProbe.describeFacings(state) + "]");
	}
}