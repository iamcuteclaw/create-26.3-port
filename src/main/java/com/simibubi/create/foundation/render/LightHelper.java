package com.simibubi.create.foundation.render;

import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;

/// 26.3 删除了 {@code LevelRenderer.getLightColor(BlockAndTintGetter, BlockState, BlockPos)}。
/// 这里按原版语义复刻：自发光方块直接全亮，否则取天空光与方块光（含方块自身发光）打包。
public final class LightHelper {

	private LightHelper() {
	}

	public static int getLightColor(BlockAndLightGetter level, BlockPos pos) {
		return getLightColor(level, level.getBlockState(pos), pos);
	}

	public static int getLightColor(BlockAndLightGetter level, BlockState state, BlockPos pos) {
		if (state.emissiveRendering())
			return LightCoordsUtil.FULL_BRIGHT;
		int sky = level.getBrightness(LightLayer.SKY, pos);
		int block = Math.max(level.getBrightness(LightLayer.BLOCK, pos), state.getLightEmission(level, pos));
		return LightCoordsUtil.pack(block, sky);
	}
}
