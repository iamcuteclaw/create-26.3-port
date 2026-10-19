package com.simibubi.create.foundation.mixin.compat.flywheel;

import java.util.SortedSet;
import java.util.TreeSet;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.simibubi.create.Create;
import com.simibubi.create.compat.flywheel.FlywheelRenderContext;

import dev.engine_room.flywheel.api.backend.Backend;
import dev.engine_room.flywheel.api.backend.BackendManager;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.state.level.BlockBreakingRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.server.level.BlockDestructionProgress;

/**
 * 重新接上 Flywheel 的渲染调度链。
 *
 * <h3>问题</h3>
 * Flywheel 1.0.6-mc26.3 里 {@code dev.engine_room.flywheel.impl.mixin.LevelRendererMixin}
 * 存在并且已经为 26.3 重写过（注入 {@code LevelRenderer#render} 与 {@code submitFeatures}），
 * 但它<b>没有注册在任何一个 mixin json 里</b>（{@code flywheel.impl.mixins.json} 的 client
 * 列表里只有 {@code visualmanage.*} 三项 + 若干无关项）。
 *
 * <p>原因是该 mixin 用 {@code @Shadow} 引用了两个 26.3 已经<b>删除</b>的字段：
 * <ul>
 *   <li>{@code LevelRenderer#level}（{@code ClientLevel}）</li>
 *   <li>{@code LevelRenderer#destructionProgress}（{@code Long2ObjectMap<SortedSet<BlockDestructionProgress>>}）</li>
 * </ul>
 * {@code javap -p net.minecraft.client.renderer.LevelRenderer} 共 42 个字段，两者均不存在。
 * 注册它必然触发 {@code MixinApplyError}，所以被摘掉了 —— 但摘掉之后
 * <b>{@code VisualizationManager#renderDispatcher()} 就再没有任何调用者</b>。
 *
 * <h3>后果（正是我们观测到的现象）</h3>
 * <ol>
 *   <li>{@code VisualizationManagerImpl#beginFrame} 永不执行 → {@code frameFlag} 永不举起
 *       → {@code framePlan} 永不执行 → <b>方块实体的 Visual 一个都不会被创建</b>
 *       （{@code created=0}），因为 {@code queueAdd} 进去的队列只在 framePlan 里被消费；</li>
 *   <li>{@code engine.render(ctx)} 永不执行 → 即使创建出来也画不出来。</li>
 * </ol>
 * 这与「69/69 Visualizer 注册成功、后端也选中了 instancing，但 {@code /flywheel debug}
 * 显示 0 个 visual、所有运动构件消失」完全吻合。
 *
 * <h3>本 mixin 做什么</h3>
 * 用 26.3 里实际存在的数据源复刻上游那三处调度调用，不依赖任何已删除的字段：
 * <table>
 *   <tr><th>上游调用</th><th>本 mixin 的挂点</th><th>数据来源</th></tr>
 *   <tr><td>{@code onStartLevelRender}</td><td>{@code LevelRenderer#render} HEAD</td>
 *       <td>{@code Minecraft#level} + {@code @Shadow levelRenderState}</td></tr>
 *   <tr><td>{@code afterSubmitEntities}</td><td>{@code submitBlockEntities} HEAD</td><td>同上</td></tr>
 *   <tr><td>{@code beforeSubmitCrumbling}</td><td>{@code submitBlockDestroyAnimation} HEAD</td>
 *       <td>用 {@code LevelRenderState#blockBreakingRenderStates} 现场合成</td></tr>
 * </table>
 *
 * <p>26.3 把方块破坏动画的进度从 {@code LevelRenderer#destructionProgress} 迁到了
 * {@code LevelRenderState#blockBreakingRenderStates}（{@code BlockPos} + {@code progress} 的 record），
 * 所以这里按上游的 {@code Long2ObjectMap<SortedSet<BlockDestructionProgress>>} 形状现场重建。
 *
 * <h3>注意</h3>
 * 一旦上游 Flywheel 修复了自己的 json 并注册了它自己的 {@code LevelRendererMixin}，
 * 本 mixin 必须移除，否则一帧会调度两次（{@code beginFrame} 被调两次 → frameFlag 语义错乱）。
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

	@Inject(method = "render", at = @At("HEAD"))
	private void create$onStartLevelRender(CallbackInfo ci) {
		create$renderContext = null;

		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;
		if (level == null)
			return;

		VisualizationManager manager = VisualizationManager.get(level);
		if (manager == null)
			return;

		FlywheelRenderContext context = FlywheelRenderContext.create(
			(LevelRenderer) (Object) this, level, renderBuffers, levelRenderState);
		create$renderContext = context;

		if (!create$dispatchLogged) {
			create$dispatchLogged = true;
			Create.LOGGER.info("[flywheel] render dispatcher is live on backend '{}'",
				Backend.REGISTRY.getIdOrThrow(BackendManager.currentBackend()));
		}

		manager.renderDispatcher().onStartLevelRender(context);
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void create$onEndLevelRender(CallbackInfo ci) {
		create$renderContext = null;
	}

	@Inject(method = "submitBlockEntities", at = @At("HEAD"))
	private void create$afterSubmitEntities(CallbackInfo ci) {
		FlywheelRenderContext context = create$renderContext;
		if (context == null)
			return;

		VisualizationManager manager = VisualizationManager.get(context.level());
		if (manager == null)
			return;

		manager.renderDispatcher().afterSubmitEntities(context);
	}

	@Inject(method = "submitBlockDestroyAnimation", at = @At("HEAD"))
	private void create$beforeSubmitCrumbling(CallbackInfo ci) {
		FlywheelRenderContext context = create$renderContext;
		if (context == null)
			return;

		VisualizationManager manager = VisualizationManager.get(context.level());
		if (manager == null)
			return;

		manager.renderDispatcher().beforeSubmitCrumbling(context, create$buildDestructionProgress());
	}

	/**
	 * 26.3 用 {@code LevelRenderState#blockBreakingRenderStates} 取代了
	 * {@code LevelRenderer#destructionProgress}，这里按上游要的形状现场还原。
	 */
	@Unique
	private Long2ObjectMap<SortedSet<BlockDestructionProgress>> create$buildDestructionProgress() {
		if (levelRenderState.blockBreakingRenderStates.isEmpty())
			return new Long2ObjectOpenHashMap<>();

		Long2ObjectMap<SortedSet<BlockDestructionProgress>> progress = new Long2ObjectOpenHashMap<>();
		for (BlockBreakingRenderState state : levelRenderState.blockBreakingRenderStates) {
			BlockDestructionProgress entry = new BlockDestructionProgress(0, state.blockPos());
			entry.setProgress(state.progress());

			SortedSet<BlockDestructionProgress> set = new TreeSet<>();
			set.add(entry);
			progress.put(state.blockPos().asLong(), set);
		}
		return progress;
	}
}
