package com.simibubi.create.foundation.mixin.compat.flywheel;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.simibubi.create.Create;


/**
 * TEMPORARY PROBE：判断 instancing「没画出来」到底是
 * ① 没有 draw call / 没有实例（→ 问题在视觉对象或实例数据），还是
 * ② 有 draw call 但结果被覆盖/清掉（→ 问题在绘制时机/渲染目标）。
 */
@Mixin(targets = "dev.engine_room.flywheel.backend.engine.instancing.InstancedDrawManager", remap = false)
public abstract class InstancedDrawManagerProbeMixin {

	@Shadow
	private List<?> draws;

	private static int create$frames;

	@Inject(method = "render", at = @At("RETURN"))
	private void create$logDraws(CallbackInfo ci) {
		if (++create$frames % 120 == 0) {
			Create.LOGGER.info("[flywheel-probe] instanced draw calls this frame: {}", draws.size());
		}
	}
}
