package com.simibubi.create.compat.flywheel;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import net.neoforged.fml.ModLoader;

import dev.engine_room.flywheel.api.backend.BackendManager;
import dev.engine_room.flywheel.api.event.EndClientResourceReloadEvent;
import net.minecraft.client.Minecraft;

/**
 * 让 Flywheel 的后端选择逻辑真正被执行。
 *
 * <h3>问题</h3>
 * {@code BackendManagerImpl#chooseBackend()} 只在 {@code onEndClientResourceReload} /
 * {@code onReloadLevelRenderer} 里被调用，而这两个方法的唯一触发源是
 * {@link EndClientResourceReloadEvent} —— 该事件在 26.3 里由 Flywheel 自己的
 * {@code MinecraftMixin} 从 {@code Minecraft} 的<b>两个编译器生成的 lambda</b>
 * （{@code lambda$new$4} 与 {@code lambda$reloadResourcePacks$0}）里 post 出来。
 *
 * <p>实测（{@code -Dcreate.flywheel.forceOn=true}，进世界后日志）：
 * <pre>
 * [flywheel] render#1 backendOn=false backend=flywheel:off supports=false manager=null
 * </pre>
 * 且全程<b>没有</b> {@code "Flywheel backend fell back from ... to ..."} 警告。
 * {@code chooseBackend} 里只要执行过就一定会 print 那行 warn（除非首选后端本身就受支持并被选中）——
 * 两种情况下 {@code backend} 都不可能停留在初始值 {@code OFF_BACKEND}。
 * 所以结论是：<b>{@code chooseBackend()} 从未被调用</b>，即那两个 lambda 注入没有落到
 * 真正的「reload 完成」回调上（lambda 编号是编译器产物，26.3 重排后极易失配）。
 *
 * <h3>做法</h3>
 * {@code EndClientResourceReloadEvent} 属于 flywheel-api，本项目可以直接构造并投递。
 * 用「资源重载完成 → 下一个 client tick 投递一次」的方式补上：
 * <ul>
 *   <li>放在 tick 而不是 reload 监听器里，是为了保证<b>所有</b> reload 监听器（尤其是
 *       Flywheel 自己的 {@code FlwProgramsReloader} 着色器编译）都跑完
 *       —— 否则 {@code InstancingPrograms.allLoaded()} 还是 false，会把 instancing 判成不支持；</li>
 *   <li>投递到 mod 事件总线（{@code IModBusEvent}），与上游完全一致。</li>
 * </ul>
 *
 * <p>投递是幂等的：{@code chooseBackend()} 每次重算一遍，{@code resetAll()} 重建管理器，
 * 与上游「每次重载都做一次」的语义相同。
 */
public final class FlywheelReloadBridge {

	/**
	 * 有新的资源重载完成，需要重新选择后端。
	 * <p>初始值故意为 {@code false}：启动时的第一次重载同样会走到
	 * {@link #requestBackendRechoose()}，不需要额外提前触发。
	 */
	private static final AtomicBoolean PENDING = new AtomicBoolean(false);

	/**
	 * 重载是异步的，重载监听器跑完时 Flywheel 的着色器编译可能还没结束
	 * （{@code InstancingPrograms.allLoaded()} 仍为 false，会被判成「不支持」并回落到 off）。
	 * 因此在后端真正打开之前每 tick 重试，最多 {@value #MAX_ATTEMPTS} 次（约 3 秒），
	 * 避免配置本来就想用 off 时无限空转。
	 */
	private static final int MAX_ATTEMPTS = 60;

	private static int attempts;

	private static boolean initialReloadSeen;

	private FlywheelReloadBridge() {
	}

	/** 资源重载监听器里调用；真正的投递推迟到下一个 client tick。 */
	public static void requestBackendRechoose() {
		attempts = 0;
		PENDING.set(true);
	}

	/** 每个 client tick 末尾调用。 */
	public static void onClientTick() {
		if (!PENDING.get())
			return;

		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.getResourceManager() == null)
			return;

		boolean initialReload = !initialReloadSeen;
		ModLoader.postEvent(
			new EndClientResourceReloadEvent(minecraft, minecraft.getResourceManager(), initialReload, Optional.empty()));
		initialReloadSeen = true;

		attempts++;
		// 非 OpenGL（Vulkan）下 FL instancing 永远不可能支持（Flywheel 只有 GL 后端），
		// 再重试只会每 tick 刷一条 "backend fell back ... to 'flywheel:off'" 的 warn，
		// 所以一次就够。OpenGL 下才需要重试，等它的着色器编译完。
		if (BackendManager.isBackendOn() || attempts >= MAX_ATTEMPTS || !isOpenGlDevice())
			PENDING.set(false);
	}

	private static boolean isOpenGlDevice() {
		try {
			String name = com.mojang.blaze3d.systems.RenderSystem.getDevice()
				.getDeviceInfo()
				.backendName();
			return name != null && name.toLowerCase(java.util.Locale.ROOT)
				.contains("opengl");
		} catch (Throwable t) {
			return true; // 判定不出来时按 OpenGL 处理，保持原有重试行为
		}
	}
}
