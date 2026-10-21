package com.simibubi.create.foundation.mixin.compat.flywheel;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.renderpearl.api.commands.RenderPass;

import com.simibubi.create.Create;
import com.simibubi.create.compat.flywheel.FlywheelDrawScope;
import com.simibubi.create.compat.vulkan.VulkanProbe;
import com.simibubi.create.compat.flywheel.FlywheelRenderContext;

import dev.engine_room.flywheel.api.backend.Backend;
import dev.engine_room.flywheel.api.backend.BackendManager;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.state.level.LevelRenderState;

/**
 * 重新接上 Flywheel 的渲染调度链，并把实例化绘制放进 26.3 的 FrameGraph 里。
 *
 * <h3>背景：两个上游断点</h3>
 * <ol>
 *   <li>Flywheel 1.0.6-mc26.3 的 {@code LevelRendererMixin} 没有注册进任何 mixin json
 *       （它 {@code @Shadow} 了 26.3 已删除的 {@code level} / {@code destructionProgress}
 *       字段）→ {@code renderDispatcher()} 无人调用 → {@code beginFrame} 不执行 →
 *       方块实体的 Visual 永远不会被创建。</li>
 *   <li>它的 {@code MinecraftMixin} 从 {@code Minecraft#lambda$new$4} post
 *       {@code EndClientResourceReloadEvent}，26.3 里该 lambda 已变成 {@code lambda$new$5}
 *       → 事件永不触发 → {@code chooseBackend()} 从未执行，后端一直停在 {@code flywheel:off}。</li>
 * </ol>
 * 两者分别由 {@code FlywheelReloadBridge} 和本类补上。
 *
 * <h3>绘制位置：只能用 pass 内部</h3>
 * 26.3 的 {@code LevelRenderer#render} 里，{@code submitFeatures}（字节码偏移 78）只负责
 * <b>收集</b>提交节点，真正的 GPU 绘制发生在 {@code FrameGraphBuilder.execute}
 * （偏移 794）所执行的 pass 中。实测踩过的位置：
 * <table>
 *   <tr><th>位置</th><th>结果</th></tr>
 *   <tr><td>{@code submitBlockEntities} HEAD</td><td>帧图还没执行，画完被覆盖 → 全不可见</td></tr>
 *   <tr><td>{@code render} RETURN</td><td>此时绑定的是 <b>0 号帧缓冲且 {@code depthBits=0}</b>
 *       （无深度附件）→ 没有任何遮挡效果</td></tr>
 *   <tr><td>{@code executeSolid} RETURN（本类采用）</td><td>pass 内部，FBO 带正确深度；
 *       但<b>pass 内不能上传纹理 / 分配 GPU 缓冲</b>，所以需要 pass 外的预热</td></tr>
 * </table>
 *
 * <p>因此每帧做两遍绘制：
 * <ol>
 *   <li>{@code render} HEAD —— 先在 pass 外画一遍「预热」，把材质纹理与网格缓冲都建好，
 *       结果会被随后的 pass 覆盖掉，属于纯副作用；</li>
 *   <li>{@code executeSolid} RETURN —— 真正绘制，此时纹理会命中缓存不再上传，
 *       且 {@link FlywheelDrawScope} 让 Flywheel 不重建 FBO、直接画在游戏绑好的带深度目标上。</li>
 * </ol>
 */
@Mixin(value = LevelRenderer.class, priority = 1001) // 与上游一致：排在 Sodium 之后
public abstract class LevelRendererFlywheelMixin {

	@Shadow
	@Final
	private RenderBuffers renderBuffers;

	@Shadow
	@Final
	private LevelRenderState levelRenderState;

	@Unique
	@Nullable
	private FlywheelRenderContext create$renderContext;

	@Unique
	private static boolean create$dispatchLogged;

	@Unique
	private static int create$timeLogCounter;

	@Unique
	@Nullable
	private RenderPass create$renderPass;

	@Inject(method = "render", at = @At("HEAD"))
	private void create$onStartLevelRender(CallbackInfo ci) {
		create$renderContext = null;
		create$renderPass = null;

		ClientLevel level = Minecraft.getInstance().level;
		if (level == null)
			return;

		// 先建 context：Vulkan 下 Flywheel manager 为 null，但探针仍需要模型矩阵。
		FlywheelRenderContext context = FlywheelRenderContext.create(
			(LevelRenderer) (Object) this, level, renderBuffers, levelRenderState);
		create$renderContext = context;

		// Vulkan 路线 D：顶点上传必须在 pass 之外完成
		VulkanProbe.prepareFrame(context);

		// TEMP 诊断：确认时间源是否前进（旋转 = flw_renderSeconds * speed）
		if (++create$timeLogCounter % 40 == 0) {
			Create.LOGGER.info("[time] gameTime={} partial={} animTicks={}",
				level.getGameTime(), levelRenderState.worldPartialTicks,
				net.createmod.catnip.api.client.animation.AnimationTickHolder.getTicks());
		}

		@Nullable
		VisualizationManager manager = VisualizationManager.get(level);
		if (manager == null)
			return;

		if (!create$dispatchLogged) {
			create$dispatchLogged = true;
			Create.LOGGER.info("[flywheel] render dispatcher is live on backend '{}'",
				Backend.REGISTRY.getIdOrThrow(BackendManager.currentBackend()));
		}

		manager.renderDispatcher().onStartLevelRender(context);

		// 预热：pass 内不能上传纹理 / 分配 GPU 缓冲，先在 pass 外跑一遍把缓存建起来。
		// 这一遍的绘制结果会被随后的 pass 覆盖，只是副作用。
		FlywheelDrawScope.setInsideFrameGraphPass(false);
		manager.renderDispatcher().afterSubmitEntities(context);
	}

	@Inject(method = "executeSolid", at = @At("HEAD"))
	private void create$captureRenderPass(ChunkSectionsToRender sections,
										  FeatureRenderDispatcher.PreparedFrame frame,
										  RenderPass pass, CallbackInfo ci) {
		create$renderPass = pass;
	}

	@Inject(method = "executeSolid", at = @At("RETURN"))
	private void create$afterSolidGeometry(CallbackInfo ci) {
		// Vulkan 探针：在主 pass 内、固体几何之后画（M1 验证用）
		if (create$renderPass != null && create$renderContext != null)
			VulkanProbe.draw(create$renderPass);

		FlywheelRenderContext context = create$renderContext;
		if (context == null)
			return;

		@Nullable
		VisualizationManager manager = VisualizationManager.get(context.level());
		if (manager == null)
			return;

		// 此刻在主 pass 内部：FBO 带正确深度、视口与 GL 状态都是游戏刚设置好的。
		// 让 Flywheel 不要自己重建 FBO（它会把深度附件丢掉），直接画在当前目标上。
		FlywheelDrawScope.setInsideFrameGraphPass(true);
		try {
			manager.renderDispatcher().afterSubmitEntities(context);
		} finally {
			FlywheelDrawScope.setInsideFrameGraphPass(false);
		}
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void create$onEndLevelRender(CallbackInfo ci) {
		create$renderContext = null;
	}

}
