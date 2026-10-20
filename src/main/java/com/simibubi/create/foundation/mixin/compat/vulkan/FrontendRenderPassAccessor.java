package com.simibubi.create.foundation.mixin.compat.vulkan;

import java.util.List;
import java.util.Optional;

import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import com.mojang.renderpearl.api.commands.RenderPassDescriptor;

/**
 * 读取当前 RenderPass 的颜色附件。
 *
 * <p>renderpearl 在 {@code setPipeline} 时会校验
 * 「管线声明的颜色目标数 == pass 的颜色附件数」，不匹配直接抛
 * {@code IllegalStateException}；而 Vulkan 还要求管线颜色目标<b>格式</b>与附件一致。
 * 附件对象是 record，带 {@code textureView()}，可以直接读出真实格式。
 */
@Mixin(targets = "com.mojang.renderpearl.frontend.FrontendRenderPass", remap = false)
public interface FrontendRenderPassAccessor {

	@Accessor("colorAttachments")
	List<RenderPassDescriptor.Attachment<Optional<Vector4fc>>> create$colorAttachments();
}
