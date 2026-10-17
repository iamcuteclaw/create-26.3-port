package com.simibubi.create.foundation.transfer;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Slot-oriented view over a {@link ResourceHandler} of {@link ItemResource}s.
 *
 * <p>NeoForge moved its item transfer API to {@code ResourceHandler<ItemResource>}, where every mutation
 * has to happen inside a {@link net.neoforged.neoforge.transfer.transaction.Transaction} and amounts are
 * expressed as {@code long}. Create's machinery is written entirely around the older slot/stack shaped API
 * (read a stack, try to insert a stack, get a leftover back), which maps poorly onto that interface at the
 * call sites. This interface keeps that shape, while remaining a thin view: every implementation is backed
 * by a real {@code ResourceHandler}, so capabilities and cross-mod transfer keep working through
 * {@link #asResourceHandler()}.
 */
public interface IItemHandler {
	/** The number of slots in this handler. */
	int getSlots();

	/** The contents of the given slot. May be {@link ItemStack#EMPTY}, never {@code null}. */
	ItemStack getStackInSlot(int slot);

	/**
	 * Inserts up to {@code stack.getCount()} items of the given stack into the slot.
	 *
	 * @return the remainder that did not fit
	 */
	ItemStack insertItem(int slot, ItemStack stack, boolean simulate);

	/**
	 * Extracts up to {@code amount} items from the given slot.
	 *
	 * @return the extracted stack, may be empty
	 */
	ItemStack extractItem(int slot, int amount, boolean simulate);

	/** The maximum amount the given slot accepts, ignoring what is currently in it. */
	int getSlotLimit(int slot);

	/** Whether the given stack may be placed in the given slot, ignoring what is currently in it. */
	boolean isItemValid(int slot, ItemStack stack);

	/**
	 * The underlying resource handler. Mutations performed through it are visible through this view
	 * and vice versa, since implementations share the same backing storage.
	 */
	ResourceHandler<ItemResource> asResourceHandler();
}
