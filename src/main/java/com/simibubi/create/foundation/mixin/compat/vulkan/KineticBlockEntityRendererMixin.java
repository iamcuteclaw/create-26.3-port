package com.simibubi.create.foundation.mixin.compat.vulkan;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.compat.vulkan.VulkanProbe;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.render.DeferredBufferSource;

/**
 * Vulkan 路径的「接管」开关。
 *
 * <p>Create 的 BER 开头就有 {@code if (VisualizationManager.supportsVisualization(level)) return;} ——
 * OpenGL 路径下 Flywheel 接管渲染，BER 自动让位。但 Vulkan 下 Flywheel 关闭（没有 Vulkan 后端），
 * {@code supportsVisualization} 为 false，BER 会照常绘制，于是我们的实例化渲染和 BER 的渲染
 * <b>叠在一起</b>：双重绘制 → 边缘割裂/空隙 + 出现"测试用的橙色模型"。
 *
 * <p>这里让 BER 对「已经被 Vulkan 路径接管」的方块实体让位。
 */
@Mixin(KineticBlockEntityRenderer.class)
public class KineticBlockEntityRendererMixin {

	@Inject(method = "renderSafe", at = @At("HEAD"), cancellable = true)
	private void create$yieldToVulkanPath(KineticBlockEntity be, float partialTicks, PoseStack ms,
										 DeferredBufferSource buffer, int light, int overlay, CallbackInfo ci) {
		if (VulkanProbe.handles(be))
			ci.cancel();
	}
}
