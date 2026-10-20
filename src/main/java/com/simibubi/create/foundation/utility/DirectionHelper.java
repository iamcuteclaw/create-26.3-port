package com.simibubi.create.foundation.utility;

import net.minecraft.core.Direction;

/**
 * 方向判定的兼容工具。
 *
 * <p><b>为什么需要它</b>：26.3 删除了 {@code Direction.getNearest(double,double,double)}，
 * 只剩 {@code Direction.getApproximateNearest(...)}，而后者是**按点积/夹角**选方向，
 * 在两个分量**绝对值相等**时（正对角线）选出的方向与 1.21.1 的
 * {@code getNearest}（按最大分量 + 固定 tie-break）**不同**。
 * 例：偏移 (0,1,1) → 1.21.1 给 NORTH，26.3 给 UP。
 *
 * <p>旋转传播、齿轮啮合方向判定等对方向敏感的地方，方向差一格就会
 * 「旋转方向被算反 / 冲突检测失效」。这里保留 1.21.1 的原始语义。
 */
public class DirectionHelper {

	private DirectionHelper() {
	}

	/**
	 * 等价于 1.21.1 的 {@code Direction.getNearest(double,double,double)}。
	 *
	 * <p>原版实现（按绝对值最大的分量选方向，平局时按固定优先级）：
	 * <pre>
	 * ax &gt; ay ? (ax &gt; az ? EAST : (ay &gt; az ? NORTH : SOUTH))
	 *            : (ay &gt; az ? UP   : (ax &gt; az ? EAST : NORTH))
	 * </pre>
	 */
	public static Direction getNearest(double x, double y, double z) {
		double ax = Math.abs(x);
		double ay = Math.abs(y);
		double az = Math.abs(z);
		return ax > ay ? (ax > az ? Direction.EAST : (ay > az ? Direction.NORTH : Direction.SOUTH))
			: (ay > az ? Direction.UP : (ax > az ? Direction.EAST : Direction.NORTH));
	}
}
