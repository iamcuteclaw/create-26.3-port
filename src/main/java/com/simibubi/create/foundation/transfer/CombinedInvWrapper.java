package com.simibubi.create.foundation.transfer;

import net.minecraft.world.item.ItemStack;

/**
 * Presents several item handlers as one continuous slot range.
 *
 * <p>Subclasses may override {@link #getIndexForSlot(int)} and {@link #getSlotFromIndex(int, int)} to replace the
 * default linear scan with their own lookup.
 */
public class CombinedInvWrapper extends AbstractItemHandler implements IItemHandlerModifiable {
	protected final IItemHandlerModifiable[] itemHandler;
	protected final int[] baseIndex;
	protected final int slotCount;

	public CombinedInvWrapper(IItemHandlerModifiable... itemHandler) {
		this.itemHandler = itemHandler;
		this.baseIndex = new int[itemHandler.length];
		int index = 0;
		for (int i = 0; i < itemHandler.length; i++) {
			index += itemHandler[i].getSlots();
			baseIndex[i] = index;
		}
		this.slotCount = index;
	}

	/** {@return the handler index holding the given slot, or -1 if the slot is out of range} */
	protected int getIndexForSlot(int slot) {
		if (slot < 0)
			return -1;
		for (int i = 0; i < baseIndex.length; i++)
			if (slot - baseIndex[i] < 0)
				return i;
		return -1;
	}

	protected IItemHandlerModifiable getHandlerFromIndex(int index) {
		if (index < 0 || index >= itemHandler.length)
			return (IItemHandlerModifiable) EmptyItemHandler.INSTANCE;
		return itemHandler[index];
	}

	/** {@return the slot within its own handler} */
	protected int getSlotFromIndex(int slot, int index) {
		if (index <= 0 || index >= baseIndex.length)
			return slot;
		return slot - baseIndex[index - 1];
	}

	@Override
	public int getSlots() {
		return slotCount;
	}

	@Override
	public ItemStack getStackInSlot(int slot) {
		int index = getIndexForSlot(slot);
		if (index < 0)
			return ItemStack.EMPTY;
		return getHandlerFromIndex(index).getStackInSlot(getSlotFromIndex(slot, index));
	}

	@Override
	public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
		int index = getIndexForSlot(slot);
		if (index < 0)
			return stack;
		return getHandlerFromIndex(index).insertItem(getSlotFromIndex(slot, index), stack, simulate);
	}

	@Override
	public ItemStack extractItem(int slot, int amount, boolean simulate) {
		int index = getIndexForSlot(slot);
		if (index < 0)
			return ItemStack.EMPTY;
		return getHandlerFromIndex(index).extractItem(getSlotFromIndex(slot, index), amount, simulate);
	}

	@Override
	public int getSlotLimit(int slot) {
		int index = getIndexForSlot(slot);
		if (index < 0)
			return 0;
		return getHandlerFromIndex(index).getSlotLimit(getSlotFromIndex(slot, index));
	}

	@Override
	public boolean isItemValid(int slot, ItemStack stack) {
		int index = getIndexForSlot(slot);
		if (index < 0)
			return false;
		return getHandlerFromIndex(index).isItemValid(getSlotFromIndex(slot, index), stack);
	}

	@Override
	public void setStackInSlot(int slot, ItemStack stack) {
		int index = getIndexForSlot(slot);
		if (index < 0)
			return;
		getHandlerFromIndex(index).setStackInSlot(getSlotFromIndex(slot, index), stack);
	}
}
