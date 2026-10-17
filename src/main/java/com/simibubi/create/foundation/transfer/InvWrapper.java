package com.simibubi.create.foundation.transfer;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/**
 * Exposes a vanilla {@link Container} through the slot-oriented {@link IItemHandler} view.
 */
public class InvWrapper extends AbstractItemHandler implements IItemHandlerModifiable {
	private final Container inventory;

	public InvWrapper(Container inventory) {
		this.inventory = inventory;
	}

	protected Container getInventory() {
		return inventory;
	}

	@Override
	public int getSlots() {
		return inventory.getContainerSize();
	}

	@Override
	public ItemStack getStackInSlot(int slot) {
		return slot >= 0 && slot < getSlots() ? inventory.getItem(slot) : ItemStack.EMPTY;
	}

	@Override
	public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
		if (stack.isEmpty() || slot < 0 || slot >= getSlots() || !isItemValid(slot, stack))
			return stack;

		ItemStack existing = inventory.getItem(slot);
		int limit = Math.min(getSlotLimit(slot), stack.getMaxStackSize());

		if (!existing.isEmpty()) {
			if (!ItemStack.isSameItemSameComponents(stack, existing))
				return stack;
			limit -= existing.getCount();
		}
		if (limit <= 0)
			return stack;

		int inserted = Math.min(stack.getCount(), limit);
		if (!simulate) {
			if (existing.isEmpty())
				inventory.setItem(slot, stack.copyWithCount(inserted));
			else
				existing.grow(inserted);
			inventory.setChanged();
		}
		return inserted >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - inserted);
	}

	@Override
	public ItemStack extractItem(int slot, int amount, boolean simulate) {
		if (amount <= 0 || slot < 0 || slot >= getSlots())
			return ItemStack.EMPTY;

		ItemStack existing = inventory.getItem(slot);
		if (existing.isEmpty())
			return ItemStack.EMPTY;

		int extracted = Math.min(existing.getCount(), amount);
		if (!simulate) {
			inventory.removeItem(slot, extracted);
			inventory.setChanged();
		}
		return existing.copyWithCount(extracted);
	}

	@Override
	public int getSlotLimit(int slot) {
		return inventory.getMaxStackSize();
	}

	@Override
	public boolean isItemValid(int slot, ItemStack stack) {
		return inventory.canPlaceItem(slot, stack);
	}

	@Override
	public void setStackInSlot(int slot, ItemStack stack) {
		if (slot < 0 || slot >= getSlots())
			return;
		inventory.setItem(slot, stack);
		inventory.setChanged();
	}
}
