package com.simibubi.create.foundation.mixin;

import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.foundation.debug.RenderProbe;
import com.simibubi.create.foundation.render.CreateBuffer;

import net.minecraft.core.Direction;

/**
 * 临时调试探针 3/4：CreateBuffer#rotate(float, Direction)
 *
 * 这是所有旋转真正落到矩阵上的地方，也是最可疑的一环 ——
 * 24.3 期间这里被改过（附近有注释说「PoseStack.rotateAround 的中心参数是反的」
 * 曾修过旋转中心 bug）。
 *
 * 打印实际送进 Quaternionf.rotateAxis 的向量：若 Direction=west 打印出 (1,0,0)，
 * 就说明 axisVec 把 west 映射成了 +X（即方向取反的真实发生点）。
 */
@Mixin(CreateBuffer.class)
public class CreateBufferProbeMixin {

	@Inject(method = "rotate(FLnet/minecraft/core/Direction;)Lcom/simibubi/create/foundation/render/CreateBuffer;",
		at = @At("RETURN"))
	private void createBufferProbe$rotate(float radians, Direction axis,
											CallbackInfoReturnable<CreateBuffer> cir) {
		RenderProbe.once("P4-bufferRotate", "dir=" + axis,
			"Direction=" + axis
				+ " step=" + axis.getStepX() + "," + axis.getStepY() + "," + axis.getStepZ()
				+ " radians=" + radians
				+ " -> axisVec=(" + axis.getStepX() + ", " + axis.getStepY() + ", " + axis.getStepZ() + ")");
	}

	@Inject(method = "axisVec", at = @At("RETURN"))
	private static void createBufferProbe$axisVec(Direction direction,
													CallbackInfoReturnable<org.joml.Vector3fc> cir) {
		org.joml.Vector3fc v = cir.getReturnValue();
		RenderProbe.once("P5-axisVec", "dir=" + direction,
			"Direction=" + direction + " -> axisVec=(" + v.x() + ", " + v.y() + ", " + v.z() + ")");
	}
}