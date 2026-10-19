package com.simibubi.create.foundation.mixin.client;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 判定某个方块的「方块本体」是否由 {@code BlockEntityRenderer} / Flywheel visual 绘制，
 * 从而需要让区块渲染器跳过它。
 * <p>
 * 清单来自 1.21.1 上游返回 {@code RenderShape.ENTITYBLOCK_ANIMATED} 的方块
 * （mc26.3 删掉该枚举值后，移植时被降级成了 {@code RenderShape.MODEL}，
 * 导致区块渲染与 BER 各画一遍）。
 * <p>
 * 用类型判断而非注册表 {@code Set}，一是滑门有多个注册变体（andesite/brass/copper…），
 * 二是避免在 mixin 静态初始化时触碰 {@code AllBlocks} 的注册顺序。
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