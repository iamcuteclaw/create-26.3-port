package com.simibubi.create.foundation.mixin.compat.flywheel;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.simibubi.create.compat.flywheel.FlywheelDrawScope;

/**
 * 在 FrameGraph 的 pass 内部绘制时，阻止 Flywheel 自己重建/绑定帧缓冲。
 *
 * <p>原因：{@code TextureBinder#bindRenderTarget} 只有在
 * {@code RenderTarget#getDepthTexture()} 恰好是 {@code FrameBufferAttachment} 时才把深度挂进
 * FBO，否则静默丢掉深度附件 —— 而没有深度就没有遮挡（实测 {@code depthBits=0}）。
 * 主 pass 内部游戏已经绑好了带深度的目标，沿用它即可。
 *
 * <p>pass 之外（预热绘制）不做拦截：那时 Flywheel 绑什么无所谓，绘制结果会被随后的 pass 清掉。
 */
@Mixin(targets = "dev.engine_room.flywheel.backend.engine.TextureBinder", remap = false)
public abstract class FlywheelTextureBinderMixin {

	@Inject(method = "bindRenderTarget", at = @At("HEAD"), cancellable = true)
	private static void create$keepGameFramebuffer(CallbackInfo ci) {
		if (FlywheelDrawScope.isInsideFrameGraphPass())
			ci.cancel();
	}
}
