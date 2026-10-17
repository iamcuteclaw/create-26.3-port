package com.simibubi.create.foundation.block.render;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BiFunction;

import com.google.common.collect.Multimap;
import com.google.common.collect.MultimapBuilder;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;
import com.tterrag.registrate.util.nullness.NonNullFunction;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Registry of model factories that decorate a block's baked model.
 * <p>
 * 26.3 bakes one {@link BlockStateModel} per {@link BlockState}, so a factory also receives the state it is
 * being applied to — state-dependent models (belts, tracks, copycats) can no longer inspect the state when
 * quads are queried.
 */
public class CustomBlockModels {

	/** Factory that decorates the baked model of a single block state. */
	@FunctionalInterface
	public interface ModelFactory {
		BlockStateModel create(BlockState state, BlockStateModel original);
	}

	private final Multimap<Identifier, ModelFactory> modelFuncs = MultimapBuilder.hashKeys().arrayListValues().build();
	private final Map<Block, ModelFactory> finalModelFuncs = new IdentityHashMap<>();
	private boolean funcsLoaded = false;

	public void register(Identifier block, ModelFactory func) {
		modelFuncs.put(block, func);
	}

	/** Convenience overload for the (very common) state-independent case. */
	public void register(Identifier block, NonNullFunction<BlockStateModel, ? extends BlockStateModel> func) {
		register(block, (state, model) -> func.apply(model));
	}

	public void forEach(NonNullBiConsumer<Block, ModelFactory> consumer) {
		loadEntriesIfMissing();
		finalModelFuncs.forEach(consumer);
	}

	private void loadEntriesIfMissing() {
		if (!funcsLoaded) {
			loadEntries();
			funcsLoaded = true;
		}
	}

	private void loadEntries() {
		finalModelFuncs.clear();
		modelFuncs.asMap().forEach((location, funcList) -> {
			Block block = BuiltInRegistries.BLOCK.getValue(location);
			if (block == Blocks.AIR) {
				return;
			}

			ModelFactory finalFunc = null;
			for (ModelFactory func : funcList) {
				if (finalFunc == null) {
					finalFunc = func;
				} else {
					ModelFactory previous = finalFunc;
					ModelFactory next = func;
					finalFunc = (state, model) -> next.create(state, previous.create(state, model));
				}
			}

			finalModelFuncs.put(block, finalFunc);
		});
	}

	/** Helper for call sites that build a two-argument factory inline. */
	public static ModelFactory factory(BiFunction<BlockState, BlockStateModel, BlockStateModel> func) {
		return func::apply;
	}

}
