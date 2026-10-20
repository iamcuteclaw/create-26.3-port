package com.simibubi.create.content.kinetics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * TEMP：#4/#7「旋转方向冲突时构件不掉落」的诊断日志。
 * 通过系统属性 {@code -Dcreate.debug.kineticConflict=true} 打开。
 */
public class KineticConflictDebug {

	public static final boolean enabled =
		Boolean.parseBoolean(System.getProperty("create.debug.kineticConflict", "false"));

	private static final Logger LOG = LoggerFactory.getLogger("Create/KineticConflict");

	public static void log(String tag, String msg) {
		LOG.info("[{}] {}", tag, msg);
	}
}
