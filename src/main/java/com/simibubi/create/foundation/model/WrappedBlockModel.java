package com.simibubi.create.foundation.model;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Base class for every Create model that decorates another model.
 * <p>
 * 26.3 deleted <code>BakedModel</code> and its NeoForge wrapper. The nearest equivalent is
 * {@link BlockStateModel}: a baked, per-{@link BlockState} object that only has to produce
 * {@link BlockStateModelPart}s. World context (needed by connected textures and copycats) arrives through
 * {@link #collectParts(BlockAndTintGetter, BlockPos, BlockState, RandomSource, List)}.
 */
public abstract class WrappedBlockModel implements BlockStateModel {

	protected final BlockStateModel original;

	protected WrappedBlockModel(BlockStateModel original) {
		this.original = original;
	}

	public BlockStateModel getOriginal() {
		return original;
	}

	@Override
	public void collectParts(RandomSource random, List<BlockStateModelPart> output) {
		original.collectParts(random, output);
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> output) {
		original.collectParts(level, pos, state, random, output);
	}

	@Override
	public Material.Baked particleMaterial() {
		return original.particleMaterial();
	}

	@Override
	public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
		return original.particleMaterial(level, pos, state);
	}

	@Override
	public int materialFlags() {
		return original.materialFlags();
	}

	@Override
	public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
		return original.materialFlags(level, pos, state);
	}

	/** Collects the original's parts into a fresh list. */
	protected List<BlockStateModelPart> collectOriginal(BlockAndTintGetter level, BlockPos pos, BlockState state,
		RandomSource random) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		original.collectParts(level, pos, state, random, parts);
		return parts;
	}

	protected List<BlockStateModelPart> collectOriginal(RandomSource random) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		original.collectParts(random, parts);
		return parts;
	}

}
