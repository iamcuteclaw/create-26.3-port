package com.simibubi.create.content.kinetics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * TEMP：#4/#7「旋转方向冲突时构件不掉落」的诊断日志。
 * 通过系统属性 {@code -Dcreate.debug.kineticConflict=true} 打开。
 */
public class KineticConflictDebug {

	// TEMP：诊断开关，**默认关闭**（避免污染正常日志）。
	// 需要时用 JVM 参数打开：-Dcreate.debug.kineticConflict=true
	public static final boolean enabled = Boolean.parseBoolean(
		System.getProperty("create.debug.kineticConflict", "false"));

	private static final java.util.Set<String> LOGGED = java.util.concurrent.ConcurrentHashMap.newKeySet();

	/** 每类方块只打一次，避免刷屏。 */
	public static boolean logOnce(String tag, Object key) {
		return LOGGED.add(tag + ":" + key);
	}

	private static final Logger LOG = LoggerFactory.getLogger("Create/KineticConflict");

	private static boolean bannerPrinted;

	public static void log(String tag, String msg) {
		if (!bannerPrinted) {
			bannerPrinted = true;
			LOG.info("[kinetic-conflict-debug] 诊断日志已开启（只打印关键时刻）");
		}
		LOG.info("[{}] {}", tag, msg);
	}
}
