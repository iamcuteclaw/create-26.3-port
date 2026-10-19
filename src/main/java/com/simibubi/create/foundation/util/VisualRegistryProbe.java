package com.simibubi.create.foundation.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 临时排查：统计方块实体 Visualizer 的注册结果。
 *
 * <p>依据：{@code /flywheel debug info} 显示
 * {@code Client Level Visualization Manager → Block Entity Visuals: 0}
 * 且 {@code Meshes.Count = 0} —— 也就是 Create 的方块实体 Visual 一个都没被创建，
 * 因此 instancing 后端没有任何几何可画（这才是「构件全部不可见」的根因，
 * 与 frustum / shader 无关）。
 *
 * <p>需要区分两种情况：
 * <ol>
 *   <li>注册回调根本没跑 → Visualizer 注册数为 0</li>
 *   <li>注册跑了但 Flywheel 的 VisualManager 取不到 → 注册数 &gt; 0</li>
 * </ol>
 *
 * <p>排查完整个文件删掉即可。
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = "create", value = net.neoforged.api.distmarker.Dist.CLIENT)
public class VisualRegistryProbe {

	private static final Logger LOGGER = LoggerFactory.getLogger("CreateVisualProbe");

	private static int registered = 0;
	private static int failed = 0;
	private static int createdCount = 0;
	private static int createFailed = 0;

	public static void countUp(Object blockEntityType) {
		registered++;
		LOGGER.info("[CreateVisualProbe] visualizer applied #{} for {} (total={})",
			registered, name(blockEntityType), registered);
	}

	public static void failed(Object blockEntityType, Throwable t) {
		failed++;
		LOGGER.info("[CreateVisualProbe] visualizer FAILED #{} for {}: {}",
			failed, name(blockEntityType), t.toString());
	}

	/** 在客户端初始化结束时汇总一次，便于一眼看全。 */
	public static void created(Object type) {
		createdCount++;
		if (createdCount <= 3 || createdCount % 100 == 0)
			LOGGER.info("[CreateVisualProbe] visual created #{} for {}", createdCount, name(type));
	}

	/** Flywheel 请求创建 Visual 时抛了异常——这就是它自己吞掉的那一类。 */
	public static void createFailed(Object type, Object be, Throwable t) {
		createFailed++;
		LOGGER.info("[CreateVisualProbe] visual CREATE FAILED #{} for {} / be={}: {}",
			createFailed, name(type), be == null ? "null" : be.getClass().getSimpleName(), t.toString());
		java.util.Arrays.stream(t.getStackTrace())
			.limit(8)
			.forEach(sf -> LOGGER.info("[CreateVisualProbe]    at {}", sf));
	}

	public static void summary() {
		LOGGER.info("[CreateVisualProbe] SUMMARY applied={} failed={} created={} createFailed={}",
			registered, failed, createdCount, createFailed);
	}

	/** 客户端初始化结束时汇总（此时还看不到世界内的 Visual，计数必然为 0）。 */
	@net.neoforged.bus.api.SubscribeEvent
	public static void onClientSetup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) {
		summary();
	}

	/**
	 * 进入世界后再汇总一次 —— Visual 是进世界后才创建的，
	 * 只看clientSetup 那次的 created 计数会误判。
	 */
	@net.neoforged.bus.api.SubscribeEvent
	public static void onLevelLoad(net.neoforged.neoforge.event.level.LevelEvent.Load e) {
		summary();
	}

	private static String name(Object o) {
		try {
			return String.valueOf(o);
		} catch (Throwable t) {
			return "?";
		}
	}
}