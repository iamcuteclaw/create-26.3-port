package com.simibubi.create.foundation.debug;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 临时调试总控开关 —— 排查「创造马达旋向」用。
 *
 * <h3>为什么单独抽一个类</h3>
 * 探针分散在 Create / Flywheel / Catnip 多个包里，每个 mixin 都要 import 它。
 * 排查结束后<b>只需删除本文件 + 探针 mixin 文件 + create.mixins.json 里的注册项</b>，
 * 不必去每个探针里逐个删 import 和代码。
 *
 * <h3>怎么用</h3>
 * 开启：把 {@link #ENABLED} 改成 true（默认已为true）
 * 关闭：改回 false —— 探针会立刻静默，几乎零开销
 * 全删：删掉本文件、所有 *RenderProbe.java、create.mixins.json 里的注册项
 *
 * <h3>去重</h3>
 * 每个探针用 {@link #once} 按 key 去重，避免一帧几万条把日志刷爆。
 */
public final class RenderProbe {

	/** 总开关。排查结束后置 false 即可让所有探针静默。 */
	public static boolean ENABLED = true;

	private static final Logger LOGGER = LoggerFactory.getLogger("RenderProbe");

	/** 已打印过的 key，避免刷屏。 */
	private static final Set<String> PRINTED = ConcurrentHashMap.newKeySet();

	/**
	 * 每个探针打一次（按 key 去重）。
	 *
	 * @param probeName 探针名，便于区分是哪个环节
	 * @param key       去重键（通常是「方块 id + 朝向」这类稳定标识）
	 * @param msg       要打印的内容
	 */
	public static void once(String probeName, String key, String msg) {
		if (!ENABLED)
			return;
		if (!PRINTED.add(probeName + "|" + key))
			return;
		LOGGER.info("[{}] {}", probeName, msg);
	}

	/**
	 * 每次都打（用于变化量大的探针，比如逐帧矩阵）。
	 * 调用方需自行做去重或限流。
	 */
	public static void log(String probeName, String msg) {
		if (!ENABLED)
			return;
		LOGGER.info("[{}] {}", probeName, msg);
	}

	/**
	 * 打印方块状态里所有「值为 Direction」的属性，用于确认方向属性的真实取值。
	 * 26.3 里BlockStateProperties 包名变了，按属性名与类型判断更稳妥。
	 */
	public static String describeFacings(net.minecraft.world.level.block.state.BlockState state) {
		StringBuilder sb = new StringBuilder();
		for (var prop : state.getProperties()) {
			if (prop.getValueClass() == net.minecraft.core.Direction.class)
				sb.append(prop.getName()).append('=').append(state.getValue(prop)).append(' ');
		}
		return sb.length() == 0 ? "(no direction property)" : sb.toString().trim();
	}
}