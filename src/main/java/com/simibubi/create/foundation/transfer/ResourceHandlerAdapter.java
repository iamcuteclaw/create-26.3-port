package com.simibubi.create.foundation.transfer;

import java.util.Objects;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Exposes any NeoForge {@link ResourceHandler} of {@link ItemResource}s through the slot-oriented
 * {@link IItemHandler} view used throughout Create.
 *
 * <p>This is a view, not a copy: reads and writes go straight through to the wrapped handler inside a
 * transaction, so a handler obtained from a block capability behaves exactly as it would for any other
 * mod talking to the new API.
 */
public final class ResourceHandlerAdapter implements IItemHandlerModifiable {
	private final ResourceHandler<ItemResource> handler;

	private ResourceHandlerAdapter(ResourceHandler<ItemResource> handler) {
		this.handler = handler;
	}

	/**
	 * Wraps the given handler, returning it unchanged when it already speaks the slot-oriented view.
	 */
	public static @Nullable IItemHandler wrap(@Nullable ResourceHandler<ItemResource> handler) {
		if (handler == null)
			return null;
		return handler instanceof IItemHandler slotView ? slotView : new ResourceHandlerAdapter(handler);
	}

	public static @NotNull IItemHandlerModifiable wrapModifiable(ResourceHandler<ItemResource> handler) {
		return handler instanceof IItemHandlerModifiable slotView ? slotView : new ResourceHandlerAdapter(handler);
	}

	@Override
	public ResourceHandler<ItemResource> asResourceHandler() {
		return handler;
	}

	@Override
	public int getSlots() {
		return handler.size();
	}

	@Override
	public @NotNull ItemStack getStackInSlot(int slot) {
		Objects.checkIndex(slot, getSlots());
		ItemResource resource = handler.getResource(slot);
		return resource.isEmpty() ? ItemStack.EMPTY : resource.toStack(handler.getAmountAsInt(slot));
	}

	@Override
	public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
		if (stack.isEmpty())
			return ItemStack.EMPTY;
		Objects.checkIndex(slot, getSlots());

		try (Transaction transaction = Transaction.openRoot()) {
			int inserted = handler.insert(slot, ItemResource.of(stack), stack.getCount(), transaction);
			if (!simulate)
				transaction.commit();
			return inserted >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - inserted);
		}
	}

	@Override
	public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
		if (amount <= 0)
			return ItemStack.EMPTY;
		Objects.checkIndex(slot, getSlots());

		ItemResource resource = handler.getResource(slot);
		if (resource.isEmpty())
			return ItemStack.EMPTY;

		try (Transaction transaction = Transaction.openRoot()) {
			int extracted = handler.extract(slot, resource, amount, transaction);
			if (!simulate)
				transaction.commit();
			return extracted <= 0 ? ItemStack.EMPTY : resource.toStack(extracted);
		}
	}

	@Override
	public int getSlotLimit(int slot) {
		if (slot < 0 || slot >= getSlots())
			return 0;
		return handler.getCapacityAsInt(slot, ItemResource.EMPTY);
	}

	@Override
	public boolean isItemValid(int slot, @NotNull ItemStack stack) {
		if (slot < 0 || slot >= getSlots() || stack.isEmpty())
			return false;
		return handler.isValid(slot, ItemResource.of(stack));
	}

	@Override
	public void setStackInSlot(int slot, @NotNull ItemStack stack) {
		Objects.checkIndex(slot, getSlots());

		try (Transaction transaction = Transaction.openRoot()) {
			ItemResource currentResource = handler.getResource(slot);
			if (!currentResource.isEmpty())
				handler.extract(slot, currentResource, handler.getAmountAsInt(slot), transaction);
			if (!stack.isEmpty())
				handler.insert(slot, ItemResource.of(stack), stack.getCount(), transaction);
			transaction.commit();
		}
	}
}
