package com.simibubi.create.foundation.transfer;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A menu slot backed by an {@link IItemHandler} instead of a {@link Container}.
 */
public class SlotItemHandler extends Slot {
	private static final Container EMPTY_CONTAINER = new Container() {
		@Override
		public int getContainerSize() {
			return 0;
		}

		@Override
		public boolean isEmpty() {
			return true;
		}

		@Override
		public ItemStack getItem(int slot) {
			return ItemStack.EMPTY;
		}

		@Override
		public ItemStack removeItem(int slot, int amount) {
			return ItemStack.EMPTY;
		}

		@Override
		public ItemStack removeItemNoUpdate(int slot) {
			return ItemStack.EMPTY;
		}

		@Override
		public void setItem(int slot, ItemStack stack) {}

		@Override
		public void setChanged() {}

		@Override
		public boolean stillValid(Player player) {
			return true;
		}
	};

	private final IItemHandler itemHandler;
	private final int index;

	public SlotItemHandler(IItemHandler itemHandler, int index, int xPosition, int yPosition) {
		super(EMPTY_CONTAINER, index, xPosition, yPosition);
		this.itemHandler = itemHandler;
		this.index = index;
	}

	@Override
	public boolean mayPlace(ItemStack stack) {
		return itemHandler.isItemValid(index, stack);
	}

	@Override
	public ItemStack getItem() {
		return itemHandler.getStackInSlot(index);
	}

	@Override
	public void set(ItemStack stack) {
		if (itemHandler instanceof IItemHandlerModifiable modifiable)
			modifiable.setStackInSlot(index, stack);
		setChanged();
	}

	@Override
	public void setChanged() {
		super.setChanged();
	}

	@Override
	public int getMaxStackSize() {
		return itemHandler.getSlotLimit(index);
	}

	@Override
	public int getMaxStackSize(ItemStack stack) {
		return Math.min(getMaxStackSize(), stack.getMaxStackSize());
	}

	@Override
	public ItemStack remove(int amount) {
		return itemHandler.extractItem(index, amount, false);
	}

	@Override
	public boolean isSameInventory(Slot other) {
		return other instanceof SlotItemHandler slotItemHandler && slotItemHandler.itemHandler == itemHandler;
	}
}
