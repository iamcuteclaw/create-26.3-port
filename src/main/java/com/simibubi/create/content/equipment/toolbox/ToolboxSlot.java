package com.simibubi.create.content.equipment.toolbox;

import net.minecraft.world.item.ItemStack;
import com.simibubi.create.foundation.transfer.IItemHandler;
import com.simibubi.create.foundation.transfer.SlotItemHandler;

public class ToolboxSlot extends SlotItemHandler {

	private ToolboxMenu toolboxMenu;
	private boolean isVisible;
	private final IItemHandler itemHandler;

	public ToolboxSlot(ToolboxMenu menu, IItemHandler itemHandler, int index, int xPosition, int yPosition, boolean isVisible) {
		super(itemHandler, index, xPosition, yPosition);
		this.toolboxMenu = menu;
		this.isVisible = isVisible;
		this.itemHandler = itemHandler;
	}

	@Override
	public boolean isActive() {
		return !toolboxMenu.renderPass && super.isActive() && isVisible;
	}
	
	@Override
	public int getMaxStackSize(ItemStack stack) {
		ItemStack maxAdd = stack.copy();
		int maxInput = stack.getMaxStackSize();
		maxAdd.setCount(maxInput);

		// mc26.3: SlotItemHandler keeps its handler/index private; use the index from Slot#getSlotIndex().
		IItemHandler handler = this.itemHandler;
		int slot = this.getSlotIndex();
		ItemStack currentStack = handler.getStackInSlot(slot);
		ItemStack remainder = handler.insertItem(slot, maxAdd, true);
		int current = currentStack.getCount();
		int added = maxInput - remainder.getCount();
		return current + added;
	}

}
