package com.simibubi.create.foundation.mixin.compat.vulkan;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * 读取 vanilla 的管线注册表，用来抄「与主渲染目标匹配的颜色目标状态」。
 * 26.3 里这个字段是 private static，且没有公开的查询入口。
 */
@Mixin(RenderPipelines.class)
public interface RenderPipelinesAccessor {

	@Accessor("PIPELINES_BY_LOCATION")
	static Map<Identifier, com.mojang.renderpearl.api.pipeline.RenderPipeline> create$pipelinesByLocation() {
		throw new AssertionError();
	}
}
