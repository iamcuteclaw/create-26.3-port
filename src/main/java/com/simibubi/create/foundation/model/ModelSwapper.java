package com.simibubi.create.foundation.model;

import java.util.Map;

import com.simibubi.create.foundation.block.render.CustomBlockModels;
import com.simibubi.create.foundation.item.render.CustomItemModels;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModel;
import com.simibubi.create.foundation.item.render.CustomRenderedItems;

import net.createmod.catnip.api.registry.RegisteredObjectsHelper;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * Applies Create's model decorators after baking.
 * <p>
 * 26.3 keys baked block models by {@link BlockState} (not {@code ModelResourceLocation}) and item models by
 * {@link Identifier}. There is no longer a single mutable "model registry" map, so each side is patched on
 * its own map from {@link ModelEvent.ModifyBakingResult}.
 */
public class ModelSwapper {

	protected CustomBlockModels customBlockModels = new CustomBlockModels();
	protected CustomItemModels customItemModels = new CustomItemModels();

	public CustomBlockModels getCustomBlockModels() {
		return customBlockModels;
	}

	public CustomItemModels getCustomItemModels() {
		return customItemModels;
	}

	public void onModelBake(ModelEvent.ModifyBakingResult event) {
		Map<BlockState, BlockStateModel> blockModels = event.getBakingResult()
			.blockStateModels();
		customBlockModels.forEach((block, factory) -> swapBlockModels(blockModels, block, factory));

		Map<Identifier, ItemModel> itemModels = event.getBakingResult()
			.itemStackModels();
		customItemModels.forEach((item, func) -> swapItemModel(itemModels, item, func));
		CustomRenderedItems.forEach(
			(item, renderer) -> swapItemModel(itemModels, item, model -> new CustomRenderedItemModel(model, renderer)));
	}

	public void registerListeners(IEventBus modEventBus) {
		modEventBus.addListener(this::onModelBake);
	}

	public static void swapBlockModels(Map<BlockState, BlockStateModel> modelRegistry, Block block,
		CustomBlockModels.ModelFactory factory) {
		for (BlockState state : block.getStateDefinition()
			.getPossibleStates()) {
			BlockStateModel original = modelRegistry.get(state);
			if (original == null)
				continue;
			modelRegistry.put(state, factory.create(state, original));
		}
	}

	public static <T extends ItemModel> void swapItemModel(Map<Identifier, ItemModel> modelRegistry, Item item,
		java.util.function.Function<ItemModel, T> factory) {
		Identifier location = RegisteredObjectsHelper.getKeyOrThrow(item);
		ItemModel original = modelRegistry.get(location);
		if (original == null)
			return;
		modelRegistry.put(location, factory.apply(original));
	}

}
