package com.simibubi.create.foundation.mixin.compat.vulkan;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 读取当前 RenderPass 的颜色附件数量。
 * renderpearl 在 {@code setPipeline} 时会校验
 * 「管线声明的颜色目标数 == pass 的颜色附件数」，不匹配直接抛
 * IllegalStateException；这个数量只能从 pass 本身拿。
 */
@Mixin(targets = "com.mojang.renderpearl.frontend.FrontendRenderPass", remap = false)
public interface FrontendRenderPassAccessor {

	@Accessor("colorAttachments")
	List<?> create$colorAttachments();
}
