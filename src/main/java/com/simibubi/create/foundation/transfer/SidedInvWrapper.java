package com.simibubi.create.foundation.transfer;

import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;

/**
 * Exposes a container with the slot restrictions a specific side imposes.
 *
 * <p>Plain containers have no per-side rules and behave exactly like {@link InvWrapper}; worldy containers get
 * their access checked, so a hopper pointing at a furnace slot the furnace does not expose is refused.
 */
public class SidedInvWrapper extends InvWrapper {
	private final Direction side;

	public SidedInvWrapper(Container container, Direction side) {
		super(container);
		this.side = side;
	}

	private WorldlyContainer worldly() {
		return getInventory() instanceof WorldlyContainer container ? container : null;
	}

	@Override
	public boolean isItemValid(int slot, ItemStack stack) {
		WorldlyContainer container = worldly();
		if (container != null && !container.canPlaceItemThroughFace(slot, stack, side))
			return false;
		return super.isItemValid(slot, stack);
	}

	@Override
	public ItemStack extractItem(int slot, int amount, boolean simulate) {
		WorldlyContainer container = worldly();
		if (container != null && !container.canTakeItemThroughFace(slot, container.getItem(slot), side))
			return ItemStack.EMPTY;
		return super.extractItem(slot, amount, simulate);
	}
}
