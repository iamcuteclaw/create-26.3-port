package com.simibubi.create.foundation.transfer;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A menu slot backed by an {@link IItemHandler} instead of a {@link net.minecraft.world.Container}.
 */
public class SlotItemHandler extends Slot {
	// 26.3: Container gained several abstract methods (startOpen/stopOpen, SlotProvider, ...), so the
	// old hand-rolled anonymous Container no longer compiles. SimpleContainer(0) is the empty equivalent.
	private static final SimpleContainer EMPTY_CONTAINER = new SimpleContainer(0);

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
