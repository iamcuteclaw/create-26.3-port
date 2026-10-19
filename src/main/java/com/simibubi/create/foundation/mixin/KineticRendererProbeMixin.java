package com.simibubi.create.foundation.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.foundation.debug.RenderProbe;

import net.minecraft.world.level.block.state.BlockState;

/**
 * 临时调试探针 2/4：KineticBlockEntityRenderer
 * — getRenderedBlockState（确认渲染用真实状态）与
 * — standardKineticRotationTransform（确认旋转轴与方向）
 */
@Mixin(KineticBlockEntityRenderer.class)
public class KineticRendererProbeMixin {

	@Inject(method = "getRenderedBlockState", at = @At("RETURN"))
	private void kineticProbe$renderedState(KineticBlockEntity be,
											CallbackInfoReturnable<BlockState> cir) {
		if (!(be instanceof CreativeMotorBlockEntity))
			return;
		BlockState s = cir.getReturnValue();
		RenderProbe.once("P2-renderedState", be.getBlockPos().toShortString(),
			"rendered=" + s + " isRealState=" + (s == be.getBlockState())
				+ " facings=[" + RenderProbe.describeFacings(s) + "]");
	}

	// 目标签名（javap 核对）：
	// static CreateBuffer standardKineticRotationTransform(CreateBuffer, KineticBlockEntity, int)
	@Inject(method = "standardKineticRotationTransform", at = @At("HEAD"))
	private static void kineticProbe$rotationTransform(
			com.simibubi.create.foundation.render.CreateBuffer buffer,
			KineticBlockEntity be, int light,
			CallbackInfoReturnable<com.simibubi.create.foundation.render.CreateBuffer> cir) {
		if (!(be instanceof CreativeMotorBlockEntity))
			return;
		BlockState state = be.getBlockState();
		net.minecraft.core.Direction.Axis axis =
			((com.simibubi.create.content.kinetics.base.IRotate) state.getBlock()).getRotationAxis(state);

		RenderProbe.once("P3-rotationTransform", be.getBlockPos().toShortString(),
			"axis=" + axis
				+ " facings=[" + RenderProbe.describeFacings(state) + "]"
				+ " -> Direction(POSITIVE,axis)=" + net.minecraft.core.Direction.get(
					net.minecraft.core.Direction.AxisDirection.POSITIVE, axis));
	}
}