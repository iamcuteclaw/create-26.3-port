package com.simibubi.create.compat.flywheel;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.engine_room.flywheel.api.backend.RenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.util.Mth;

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
 *
 * <h3>26.3 的视角晃动（view bob）</h3>
 * 26.3 把 bob 烘进了 <b>投影矩阵</b>而不是模型矩阵：{@code GameRenderer#renderLevel} 会复制
 * {@code CameraRenderState#projectionMatrix}，再左乘 {@code bobHurt × bobView} 的位姿，然后交给
 * {@code LevelRenderer#render}。{@code CameraRenderState#projectionMatrix} 本身是<b>未叠加 bob</b> 的。
 * 如果 Flywheel 直接用它，实例化几何体就不会跟着视角晃动 → 玩家走路时构件相对地形"抖动"。
 * 因此这里必须复刻同样的 bob 并乘进投影。
 */
public record FlywheelRenderContext(LevelRenderer renderer, ClientLevel level, RenderBuffers buffers,
									Matrix4fc modelView, Matrix4fc projection, Matrix4fc viewProjection,
									CameraRenderState cameraRenderState, LevelRenderState levelRenderState,
									float partialTick) implements RenderContext {

	public static FlywheelRenderContext create(LevelRenderer renderer, ClientLevel level, RenderBuffers buffers,
											   LevelRenderState levelRenderState) {
		CameraRenderState cameraState = levelRenderState.cameraRenderState;
		Matrix4fc modelView = cameraState.viewRotationMatrix;

		// 复刻 GameRenderer#renderLevel 的世界投影：projectionMatrix * bobHurt * bobView。
		// 26.3 的 view bob 叠加在投影矩阵上（不是模型矩阵），所以必须自己乘进去，
		// 否则 Flywheel 实例化几何体不跟视角晃动，走路时会与地形错位/抖动。
		Matrix4f projection = new Matrix4f(cameraState.projectionMatrix);
		PoseStack bob = new PoseStack();
		bobHurt(cameraState, bob);
		if (Minecraft.getInstance().options.bobView().get())
			bobView(cameraState, bob);
		projection.mul(bob.last().pose());

		Matrix4f viewProjection = new Matrix4f(projection).mul(modelView);

		return new FlywheelRenderContext(renderer, level, buffers, modelView, projection, viewProjection,
			cameraState, levelRenderState, levelRenderState.worldPartialTicks);
	}

	/** 与 {@code GameRenderer#bobHurt} 逐行一致（受伤/濒死时的屏幕倾斜）。 */
	private static void bobHurt(CameraRenderState cam, PoseStack ms) {
		var e = cam.entityRenderState;
		if (!e.isLiving)
			return;
		float hurtTime = e.hurtTime;
		if (e.isDeadOrDying) {
			float deathTime = Math.min(e.deathTime, 20.0f);
			ms.rotateDegrees(Axis.ZP, 40.0f - 8000.0f / (deathTime + 200.0f));
		}
		if (hurtTime < 0)
			return;
		if (e.preventFlinch)
			return;
		hurtTime /= (float) e.hurtDuration;
		hurtTime = Mth.sin(hurtTime * hurtTime * hurtTime * hurtTime * (float) Math.PI);
		float hurtDir = e.hurtDir;
		ms.rotateDegrees(Axis.YP, -hurtDir);
		float tilt = -hurtTime * 14.0f * Minecraft.getInstance().options.damageTiltStrength().get().floatValue();
		ms.rotateDegrees(Axis.ZP, tilt);
		ms.rotateDegrees(Axis.YP, hurtDir);
	}

	/** 与 {@code GameRenderer#bobView} 逐行一致（走路时的上下左右摆动）。 */
	private static void bobView(CameraRenderState cam, PoseStack ms) {
		var e = cam.entityRenderState;
		if (!e.isPlayer)
			return;
		float walk = e.backwardsInterpolatedWalkDistance;
		float bob = e.bob;
		float pi = (float) Math.PI;
		ms.translate(
			Mth.sin(walk * pi) * bob * 0.5f,
			-Math.abs(Mth.cos(walk * pi) * bob),
			0.0f);
		ms.rotateDegrees(Axis.ZP, Mth.sin(walk * pi) * bob * 3.0f);
		ms.rotateDegrees(Axis.XP, Math.abs(Mth.cos(walk * pi - 0.2f) * bob) * 5.0f);
	}
}
