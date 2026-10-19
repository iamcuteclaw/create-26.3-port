package com.simibubi.create.foundation.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;

import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 临时调试用：在渲染入口打印创造马达的实际状态与轴向。
 *
 * 上一版挂在 getStateForPlacement 上没抓到输出（mixin 已确认 Mixing 成功，
 * 但该方法在 26.3 的放置流程里可能已不被调用）。改挂 renderSafe ——
 * 只要方块在屏幕上渲染就必定经过。
 *
 * 输出前缀 [CreateDebug]，排查完连同 create.mixins.json 注册项一并删除。
 */
@Mixin(KineticBlockEntityRenderer.class)
public class CreativeMotorRenderDebugMixin {

	private static boolean createDebug$printed = false;

	@Inject(method = "renderSafe", at = @At("HEAD"))
	private static void createDebug$logRender(KineticBlockEntity be, float partialTick, PoseStack ms,
											  DeferredBufferSource buffers, int light, int overlay,
											  CallbackInfo ci) {
		if (!(be instanceof CreativeMotorBlockEntity) || createDebug$printed)
			return;
		createDebug$printed = true;

		BlockState state = be.getBlockState();
		StringBuilder sb = new StringBuilder();
		sb.append("[CreateDebug] render pos=").append(be.getBlockPos());
		sb.append(" props=").append(state.getProperties());
		sb.append(" rotationAxis=").append(KineticBlockEntityRenderer.getRotationAxisOf(be));
		System.out.println(sb);
	}
}