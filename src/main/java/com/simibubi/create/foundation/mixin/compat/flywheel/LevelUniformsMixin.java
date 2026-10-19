package com.simibubi.create.foundation.mixin.compat.flywheel;

import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import dev.engine_room.flywheel.api.backend.RenderContext;
import net.minecraft.client.renderer.state.level.SkyRenderState;

/**
 * 兜住 Flywheel {@code LevelUniforms} 里对 {@code SkyRenderState#skyColor} 的空指针。
 *
 * <h3>症状</h3>
 * 后端切到 {@code flywheel:instancing} 后，第一帧就在
 * {@code afterSubmitEntities → EngineImpl#render → Uniforms#update → LevelUniforms#update}
 * 抛 {@code NullPointerException: Cannot invoke "org.joml.Vector3fc.x()" because "skyColor" is null}，
 * Flywheel 捕获后打印 {@code [flywheel/backend/] Falling back} 并放弃整个引擎。
 *
 * <h3>原因</h3>
 * {@code SkyRenderState#skyColor} 在 26.3 是 {@code public Vector3fc}（线性色，来自
 * {@code EnvironmentAttributes.SKY_COLOR}），只在天空真正被提取/绘制的那一帧才有值。
 * Flywheel 在 {@code submitBlockEntities} 阶段读取它，那一帧可能还是 {@code null}。
 *
 * <h3>做法</h3>
 * 用 {@code @Redirect} 只拦截那一处 {@code GETFIELD}，null 时返回一个日光默认值。
 * <b>不改写原版的 {@code SkyRenderState}</b>，避免影响后续原版天空绘制对 null 的判断语义。
 */
@Mixin(targets = "dev.engine_room.flywheel.backend.engine.uniform.LevelUniforms", remap = false)
public abstract class LevelUniformsMixin {

	/** 白天晴空的近似线性天空色，仅在原版还没填值时使用。 */
	private static final Vector3fc CREATE$FALLBACK_SKY_COLOR = new Vector3f(0.62f, 0.73f, 1.0f);

	@Redirect(
		method = "update(Ldev/engine_room/flywheel/api/backend/RenderContext;)V",
		at = @At(
			value = "FIELD",
			opcode = org.objectweb.asm.Opcodes.GETFIELD,
			target = "Lnet/minecraft/client/renderer/state/level/SkyRenderState;skyColor:Lorg/joml/Vector3fc;"))
	private static Vector3fc create$fallbackSkyColor(SkyRenderState skyRenderState) {
		Vector3fc skyColor = skyRenderState.skyColor;
		return skyColor != null ? skyColor : CREATE$FALLBACK_SKY_COLOR;
	}
}
