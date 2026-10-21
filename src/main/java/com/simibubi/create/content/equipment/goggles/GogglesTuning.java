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
 * <p>护目镜的方块模型（{@code models/block/goggles.json}）本身是
 * 「一个 8×8×8 单位的方块（= 玩家头的大小，贴紫色绑带贴图）+ 前面一片黄铜镜片」，
 * 也就是它天生就是给**头部槽位**设计的。上游 1.21.1 用
 * {@code ItemTransforms.HEAD_TRANSFORM}（rotateZ 180° + scale 0.5）把它摆到头上；
 * 26.3 换成了新的物品渲染管线，头部槽位的变换与 1.21.1 不同
 * （物品被放在头顶上方、缩放也不是 0.5），所以要自己补偿。
 *
 * <p>与其猜常数，不如让用户实时调：改 {@code config/create-goggles-tune.properties}，
 * 1 秒内生效，不用重启游戏、不用重新编译。
 *
 * <p>文件格式（缺省用内置值，即用户实测调好的那组）：
 * <pre>
 * scale   = 1.65   # 缩放
 * offsetX = 0.30   # 沿模型自身 +X 方向平移
 * offsetY = 0.50   # 沿 +Y
 * offsetZ = 0.35   # 沿 +Z
 * rotateY = 0      # 绕 Y 额外旋转（度）
 * </pre>
 */
public class GogglesTuning {

	// 这组值是**用户实测调出来的**（26.3 头部槽位的物品变换与 1.21.1 差异很大，
	// 没法靠推算，只能实测）。scale 1.65 ⇒ 26.3 的头部物品本身已经被缩小过，
	// 我们要反向放大回「头的尺寸」。
	public static final float DEFAULT_SCALE = 1.65f;
	public static final float DEFAULT_X = 0.30f;
	public static final float DEFAULT_Y = 0.50f;
	public static final float DEFAULT_Z = 0.35f;
	public static final float DEFAULT_ROTATE_Y = 0f;

	private static final File FILE = new File(FMLPaths.CONFIGDIR.get().toString(), "create-goggles-tune.properties");

	private static long lastCheck;
	private static float scale = DEFAULT_SCALE;
	private static float x = DEFAULT_X;
	private static float y = DEFAULT_Y;
	private static float z = DEFAULT_Z;
	private static float rotateY = DEFAULT_ROTATE_Y;
	private static String lastRaw = "";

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
		scale = read(props, "scale", DEFAULT_SCALE);
		x = read(props, "offsetX", DEFAULT_X);
		y = read(props, "offsetY", DEFAULT_Y);
		z = read(props, "offsetZ", DEFAULT_Z);
		rotateY = read(props, "rotateY", DEFAULT_ROTATE_Y);
		Create.LOGGER.info("[goggles] tuning: scale={} x={} y={} z={} rotateY={}", scale, x, y, z, rotateY);
	}

	private static float read(Properties props, String key, float fallback) {
		try {
			String v = props.getProperty(key);
			return v == null ? fallback : Float.parseFloat(v.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	public static float scale() {
		return scale;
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
