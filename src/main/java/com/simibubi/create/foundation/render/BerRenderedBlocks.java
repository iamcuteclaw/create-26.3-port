package com.simibubi.create.foundation.render;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 判定某个方块的「方块本体」是否由 {@code BlockEntityRenderer} / Flywheel visual 绘制，
 * 从而需要让区块渲染器跳过它。
 * <p>
 * mc26.3 删除了 {@code RenderShape.ENTITYBLOCK_ANIMATED}（只剩 {@code INVISIBLE} /
 * {@code MODEL}）。1.21.1 上游有一批方块返回 {@code ENTITYBLOCK_ANIMATED}，语义是
 * 「方块本体<b>不</b>参与区块渲染，但方块本身仍要存在（碰撞、光照、结构）」——
 * 因为它们的可见几何完全由 BER / Flywheel visual 绘制。
 * <p>
 * 移植时这批方块被降级成了 {@code RenderShape.MODEL}，于是区块渲染器把静态本体也画一遍，
 * 与 BER 画的旋转部件叠加（用户观察到的「构件在旋转，但方块化建模还留着」）。
 * <p>
 * 也不能简单改成 {@code RenderShape.INVISIBLE}：26.3 里 {@code INVISIBLE} 还会影响
 * {@code Entity} 的落地判定、Breeze / Warden / Sniffer 的刷怪 AI、{@code BrushItem}
 * 的粒子。
 * <p>
 * <b>注意</b>：本类必须放在 {@code foundation.render} 而不是 {@code foundation.mixin.*} ——
 * mixin 包内的普通辅助类不能被注入代码直接引用，运行时抛
 * {@code IllegalClassLoadError: ... is in a defined mixin package}。
 */
public final class BerRenderedBlocks {

	private BerRenderedBlocks() {}

	public static boolean bodyRenderedByBer(BlockState state) {
		Block block = state.getBlock();

		// 上游无条件返回 ENTITYBLOCK_ANIMATED
		if (block instanceof com.simibubi.create.content.kinetics.crank.HandCrankBlock
			|| block instanceof com.simibubi.create.content.kinetics.crusher.CrushingWheelBlock
			|| block instanceof com.simibubi.create.content.kinetics.flywheel.FlywheelBlock
			|| block instanceof com.simibubi.create.content.kinetics.gantry.GantryShaftBlock
			|| block instanceof com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlock
			|| block instanceof com.simibubi.create.content.kinetics.turntable.TurntableBlock
			|| block instanceof com.simibubi.create.content.kinetics.waterwheel.LargeWaterWheelBlock
			|| block instanceof com.simibubi.create.content.trains.track.FakeTrackBlock)
			return true;

		// 上游为 CASING ? MODEL : ENTITYBLOCK_ANIMATED —— 只有无外壳态由 BER 画
		if (block instanceof com.simibubi.create.content.kinetics.belt.BeltBlock)
			return !state.getValue(com.simibubi.create.content.kinetics.belt.BeltBlock.CASING);

		// 上游为 VISIBLE ? MODEL : ENTITYBLOCK_ANIMATED —— 只有隐藏态不画本体
		if (block instanceof com.simibubi.create.content.decoration.slidingDoor.SlidingDoorBlock)
			return !state.getValue(com.simibubi.create.content.decoration.slidingDoor.SlidingDoorBlock.VISIBLE);

		return false;
	}
}
