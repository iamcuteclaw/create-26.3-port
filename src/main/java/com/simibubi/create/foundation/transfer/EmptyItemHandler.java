package com.simibubi.create.foundation.transfer;

import net.minecraft.world.item.ItemStack;

/**
 * An item handler with no slots: every insert is rejected and every extract is empty.
 */
public final class EmptyItemHandler extends AbstractItemHandler implements IItemHandlerModifiable {
	public static final EmptyItemHandler INSTANCE = new EmptyItemHandler();

	private EmptyItemHandler() {}

	@Override
	public int getSlots() {
		return 0;
	}

	@Override
	public ItemStack getStackInSlot(int slot) {
		return ItemStack.EMPTY;
	}

	@Override
	public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
		return stack;
	}

	@Override
	public ItemStack extractItem(int slot, int amount, boolean simulate) {
		return ItemStack.EMPTY;
	}

	@Override
	public int getSlotLimit(int slot) {
		return 0;
	}

	@Override
	public boolean isItemValid(int slot, ItemStack stack) {
		return false;
	}

	@Override
	public void setStackInSlot(int slot, ItemStack stack) {}
}
