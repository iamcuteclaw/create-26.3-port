package com.simibubi.create.foundation.transfer;

import net.minecraft.world.item.ItemStack;

/**
 * A fluid handler that belongs to an item, and can therefore expose the item it operates on.
 */
public interface IFluidHandlerItem extends IFluidHandler {
	/** The item stack this handler describes. The container item of a bucket, for example. */
	ItemStack getContainer();
}
