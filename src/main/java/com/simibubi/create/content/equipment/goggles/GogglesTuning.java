package com.simibubi.create.content.equipment.goggles;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;

import com.simibubi.create.Create;

import net.neoforged.fml.loading.FMLPaths;

/**
 * 护目镜在头部槽位里的**实时调参**（开发用，免重编译）。
 *
 * <p>头部槽位里，vanilla 把物品放在头顶上方；护目镜的模型（{@code models/block/goggles.json}）
 * 本身是一个 8×8×8 单位的方块（= 玩家头的大小）+ 前面一片镜片。也就是说
 * 「模型方块正好罩住头」就是正确姿态，剩下的只是平移量。
 *
 * <p>平移量受 vanilla 头部物品变换（缩放/旋转/平移）影响，靠猜常数很���，
 * 所以这里做成**外部文件**：改完 {@code config/create-goggles-tune.properties}，
 * 下一秒（重新渲染时）就生效，不用重启游戏、更不用重新编译。
 *
 * <p>文件格式（缺省用内置值）：
 * <pre>
 * offsetX = -0.3   # 向右为正
 * offsetY = 0.5    # 向上为正
 * offsetZ = 0.4    # 向后为正
 * rotateY = 0      # 绕 Y 额外旋转（度）
 * </pre>
 */
public class GogglesTuning {

	public static final float DEFAULT_X = -0.3f;
	public static final float DEFAULT_Y = 0.5f;
	public static final float DEFAULT_Z = 0.4f;
	public static final float DEFAULT_ROTATE_Y = 0f;

	private static final File FILE = new File(FMLPaths.CONFIGDIR.get().toString(), "create-goggles-tune.properties");

	private static long lastCheck;
	private static float x = DEFAULT_X;
	private static float y = DEFAULT_Y;
	private static float z = DEFAULT_Z;
	private static float rotateY = DEFAULT_ROTATE_Y;
	private static String lastRaw = "";

	/** 每帧调用：文件有变化就重新读（最多每秒一次）。 */
	public static void poll() {
		long now = System.currentTimeMillis();
		if (now - lastCheck < 1000)
			return;
		lastCheck = now;
		if (!FILE.exists())
			return;
		Properties props = new Properties();
		try (FileInputStream in = new FileInputStream(FILE)) {
			props.load(in);
		} catch (IOException e) {
			return;
		}
		String raw = props.toString();
		if (raw.equals(lastRaw))
			return;
		lastRaw = raw;
		x = read(props, "offsetX", DEFAULT_X);
		y = read(props, "offsetY", DEFAULT_Y);
		z = read(props, "offsetZ", DEFAULT_Z);
		rotateY = read(props, "rotateY", DEFAULT_ROTATE_Y);
		Create.LOGGER.info("[goggles] tuning updated: x={} y={} z={} rotateY={}", x, y, z, rotateY);
	}

	private static float read(Properties props, String key, float fallback) {
		try {
			String v = props.getProperty(key);
			return v == null ? fallback : Float.parseFloat(v.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	public static float x() {
		return x;
	}

	public static float y() {
		return y;
	}

	public static float z() {
		return z;
	}

	public static float rotateY() {
		return rotateY;
	}
}
