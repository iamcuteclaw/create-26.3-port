package com.simibubi.create.compat.farmersdelight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

import net.minecraft.world.level.block.state.BlockState;

public class FarmersDelightCompat {

	// mc26.3: Farmer's Delight has no 26.3 build, so the compat module is compiled without its
	// classes; the rich soil block is matched by registry id instead of ModBlocks.RICH_SOIL.
	private static final Identifier RICH_SOIL = Identifier.fromNamespaceAndPath("farmersdelight", "rich_soil");

	public static boolean shouldHarvestMushroom(Level world, BlockPos pos, BlockState state) {
		return !RICH_SOIL.equals(BuiltInRegistries.BLOCK.getKey(world.getBlockState(pos.below()).getBlock()));
	}
}
