package com.simibubi.create.foundation.transfer;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Presents a slot-oriented {@link IItemHandler} as the transactional {@link ResourceHandler} that NeoForge
 * capabilities and other mods expect.
 *
 * <p>Views over foreign storage (a vanilla {@code Container}, a player inventory, a combination of handlers)
 * have no journal of their own, so a rolled back transaction cannot be undone through them. They are only ever
 * used where the caller commits, which keeps this limitation from being observable in practice.
 */
public final class ItemHandlerResourceView implements ResourceHandler<ItemResource> {
	private final IItemHandler handler;

	public ItemHandlerResourceView(IItemHandler handler) {
		this.handler = handler;
	}

	/** null 安全的工厂：能力提供者允许用 null 表示「不支持」。 */
	public static ResourceHandler<ItemResource> of(@org.jetbrains.annotations.Nullable IItemHandler handler) {
		return handler == null ? null : new ItemHandlerResourceView(handler);
	}

	@Override
	public int size() {
		return handler.getSlots();
	}

	@Override
	public ItemResource getResource(int index) {
		return ItemResource.of(handler.getStackInSlot(index));
	}

	@Override
	public long getAmountAsLong(int index) {
		return handler.getStackInSlot(index)
			.getCount();
	}

	@Override
	public long getCapacityAsLong(int index, ItemResource resource) {
		if (resource.isEmpty())
			return handler.getSlotLimit(index);
		if (!isValid(index, resource))
			return 0;
		return Math.min(handler.getSlotLimit(index), resource.getMaxStackSize());
	}

	@Override
	public boolean isValid(int index, ItemResource resource) {
		return !resource.isEmpty() && handler.isItemValid(index, resource.toStack(1));
	}

	@Override
	public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
		if (resource.isEmpty() || amount <= 0)
			return 0;
		ItemStack attempted = resource.toStack(amount);
		ItemStack remainder = handler.insertItem(index, attempted, false);
		return amount - remainder.getCount();
	}

	@Override
	public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
		if (resource.isEmpty() || amount <= 0)
			return 0;
		return handler.extractItem(index, amount, false)
			.getCount();
	}
}
