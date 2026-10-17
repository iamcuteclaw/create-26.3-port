package com.simibubi.create.foundation.transfer;

import com.simibubi.create.foundation.transfer.ResourceHandlerAdapter;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Looks up the item capability of a block and hands it back through the slot-oriented {@link IItemHandler} view.
 *
 * <p>NeoForge's item capability yields a {@link ResourceHandler} of {@link ItemResource}s; every Create call site
 * wants the older slot view, so the lookup and the adaptation are folded into one call here instead of being
 * repeated (and occasionally forgotten) at each site.
 */
public final class ItemHandlerCapability {
	private ItemHandlerCapability() {}

	/** {@return the item handler of a block, or {@code null} if it exposes none} */
	public static @Nullable IItemHandler get(BlockGetter level, BlockPos pos, @Nullable Direction side) {
		ResourceHandler<ItemResource> handler = ResourceHandlerAdapter.wrap(level.getCapability(Capabilities.Item.BLOCK, pos, side));
		return handler == null ? null : ResourceHandlerAdapter.wrap(handler);
	}

	/** {@return the item handler of a block, or {@code null} if it exposes none} */
	public static @Nullable IItemHandler get(BlockGetter level, BlockPos pos, BlockState state,
		@Nullable BlockEntity blockEntity, @Nullable Direction side) {
		ResourceHandler<ItemResource> handler =
			ResourceHandlerAdapter.wrap(level.getCapability(Capabilities.Item.BLOCK, pos, state, blockEntity, side));
		return handler == null ? null : ResourceHandlerAdapter.wrap(handler);
	}
}
