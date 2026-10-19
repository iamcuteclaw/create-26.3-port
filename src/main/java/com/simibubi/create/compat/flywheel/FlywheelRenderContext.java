package com.simibubi.create.compat.flywheel;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import dev.engine_room.flywheel.api.backend.RenderContext;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;

/**
 * {@link RenderContext} 的最小实现，供 {@code LevelRendererFlywheelMixin} 驱动
 * Flywheel 的 {@code VisualizationManager.RenderDispatcher} 使用。
 *
 * <p>为什么不直接用 Flywheel 自带的 {@code RenderContextImpl}：
 * 它在 {@code dev.engine_room.flywheel.impl.event} 包里，而本项目的编译类路径只有
 * {@code flywheel-neoforge-api} 能力面（见 build.gradle 的 {@code requireCapability}），
 * impl 包不可直接引用。{@link RenderContext} 本身是 api 接口，自己实现一份即可，
 * 语义与上游 {@code RenderContextImpl#create} 完全一致：
 * {@code viewProjection = projection * modelView}。
 */
public record FlywheelRenderContext(LevelRenderer renderer, ClientLevel level, RenderBuffers buffers,
									Matrix4fc modelView, Matrix4fc projection, Matrix4fc viewProjection,
									CameraRenderState cameraRenderState, LevelRenderState levelRenderState,
									float partialTick) implements RenderContext {

	public static FlywheelRenderContext create(LevelRenderer renderer, ClientLevel level, RenderBuffers buffers,
											   LevelRenderState levelRenderState) {
		CameraRenderState cameraState = levelRenderState.cameraRenderState;
		Matrix4fc modelView = cameraState.viewRotationMatrix;
		Matrix4fc projection = cameraState.projectionMatrix;

		// 26.3: GameRenderer#renderLevel 会在自己的拷贝上叠加 view bob，
		// 所以 CameraRenderState#projectionMatrix 里存的就是未叠加 bob 的投影矩阵
		// —— 正好是上游需要的那个值。
		Matrix4f viewProjection = new Matrix4f(projection).mul(modelView);

		return new FlywheelRenderContext(renderer, level, buffers, modelView, projection, viewProjection,
			cameraState, levelRenderState, levelRenderState.worldPartialTicks);
	}
}
