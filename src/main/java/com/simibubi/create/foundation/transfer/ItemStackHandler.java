package com.simibubi.create.foundation.transfer;

import java.util.Objects;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * A plain, mutable, slot-indexed item storage.
 *
 * <p>This is the slot-oriented counterpart of {@link net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler}
 * and implements both shapes at once: the legacy {@link IItemHandlerModifiable} view used throughout Create,
 * and the transactional {@link ResourceHandler} contract NeoForge's capabilities expect. Both views share the
 * same backing list, so a change made through either one is immediately visible through the other.
 *
 * <p>Mutations that arrive through the legacy view open their own root transaction and either commit or abort it,
 * which gives the old {@code simulate} flag its exact former meaning: a simulated transfer is rolled back.
 */
public class ItemStackHandler extends SnapshotJournal<NonNullList<ItemStack>>
		implements IItemHandlerModifiable, ResourceHandler<ItemResource> {

	protected NonNullList<ItemStack> stacks;

	public ItemStackHandler() {
		this(1);
	}

	public ItemStackHandler(int size) {
		this.stacks = NonNullList.withSize(size, ItemStack.EMPTY);
	}

	public ItemStackHandler(NonNullList<ItemStack> stacks) {
		this.stacks = stacks;
	}

	public void setSize(int size) {
		NonNullList<ItemStack> resized = NonNullList.withSize(size, ItemStack.EMPTY);
		for (int i = 0; i < Math.min(size, stacks.size()); i++)
			resized.set(i, stacks.get(i));
		stacks = resized;
	}

	public NonNullList<ItemStack> getStacks() {
		return stacks;
	}

	protected int getStackLimit(int slot, ItemStack stack) {
		return Math.min(getSlotLimit(slot), stack.getMaxStackSize());
	}

	protected void onContentsChanged(int slot) {}

	// --- legacy slot view ---

	@Override
	public int getSlots() {
		return stacks.size();
	}

	@Override
	public @NotNull ItemStack getStackInSlot(int slot) {
		return slot >= 0 && slot < stacks.size() ? stacks.get(slot) : ItemStack.EMPTY;
	}

	@Override
	public void setStackInSlot(int slot, @NotNull ItemStack stack) {
		Objects.checkIndex(slot, stacks.size());
		stacks.set(slot, stack);
		onContentsChanged(slot);
	}

	@Override
	public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
		if (stack.isEmpty())
			return ItemStack.EMPTY;
		if (!isItemValid(slot, stack))
			return stack;

		try (Transaction transaction = Transaction.openRoot()) {
			int inserted = insert(slot, ItemResource.of(stack), stack.getCount(), transaction);
			if (!simulate)
				transaction.commit();
			return inserted >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - inserted);
		}
	}

	@Override
	public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
		if (amount <= 0 || slot < 0 || slot >= stacks.size())
			return ItemStack.EMPTY;
		ItemResource resource = getResource(slot);
		if (resource.isEmpty())
			return ItemStack.EMPTY;

		try (Transaction transaction = Transaction.openRoot()) {
			int extracted = extract(slot, resource, amount, transaction);
			if (!simulate)
				transaction.commit();
			return extracted <= 0 ? ItemStack.EMPTY : resource.toStack(extracted);
		}
	}

	@Override
	public int getSlotLimit(int slot) {
		return Item.ABSOLUTE_MAX_STACK_SIZE;
	}

	@Override
	public boolean isItemValid(int slot, @NotNull ItemStack stack) {
		return true;
	}

	@Override
	public ResourceHandler<ItemResource> asResourceHandler() {
		return this;
	}

	// --- transactional resource view ---

	@Override
	public int size() {
		return getSlots();
	}

	@Override
	public ItemResource getResource(int index) {
		return ItemResource.of(getStackInSlot(index));
	}

	@Override
	public long getAmountAsLong(int index) {
		return getStackInSlot(index)
			.getCount();
	}

	@Override
	public long getCapacityAsLong(int index, ItemResource resource) {
		if (resource.isEmpty())
			return getSlotLimit(index);
		if (!isValid(index, resource))
			return 0;
		return Math.min(getSlotLimit(index), resource.getMaxStackSize());
	}

	@Override
	public boolean isValid(int index, ItemResource resource) {
		return !resource.isEmpty() && isItemValid(index, resource.toStack(1));
	}

	@Override
	public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
		Objects.checkIndex(index, size());
		if (resource.isEmpty() || amount <= 0 || !isItemValid(index, resource.toStack(1)))
			return 0;

		ItemStack current = stacks.get(index);
		if (!current.isEmpty() && !resource.matches(current))
			return 0;

		int limit = getStackLimit(index, current.isEmpty() ? resource.toStack(1) : current);
		int inserted = Math.min(amount, limit - current.getCount());
		if (inserted <= 0)
			return 0;

		updateSnapshots(transaction);
		if (current.isEmpty())
			stacks.set(index, resource.toStack(inserted));
		else
			stacks.get(index)
				.grow(inserted);
		onContentsChanged(index);
		return inserted;
	}

	@Override
	public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
		Objects.checkIndex(index, size());
		if (resource.isEmpty() || amount <= 0)
			return 0;

		ItemStack current = stacks.get(index);
		if (current.isEmpty() || !resource.matches(current))
			return 0;

		int extracted = Math.min(current.getCount(), amount);
		if (extracted <= 0)
			return 0;

		updateSnapshots(transaction);
		ItemStack remaining = current.copyWithCount(current.getCount() - extracted);
		stacks.set(index, remaining);
		onContentsChanged(index);
		return extracted;
	}

	// --- snapshot journal ---

	@Override
	protected NonNullList<ItemStack> createSnapshot() {
		NonNullList<ItemStack> copy = NonNullList.withSize(stacks.size(), ItemStack.EMPTY);
		for (int i = 0; i < stacks.size(); i++)
			copy.set(i, stacks.get(i)
				.copy());
		return copy;
	}

	@Override
	protected void revertToSnapshot(@Nullable NonNullList<ItemStack> snapshot) {
		if (snapshot == null)
			return;
		stacks = snapshot;
	}

	@Override
	protected void onRootCommit(NonNullList<ItemStack> originalState) {
		for (int i = 0; i < Math.min(originalState.size(), stacks.size()); i++)
			if (!ItemStack.matches(originalState.get(i), stacks.get(i)))
				onContentsChanged(i);
	}

	// --- serialization ---

	public CompoundTag serializeNBT(@NotNull HolderLookup.Provider registries) {
		CompoundTag tag = new CompoundTag();
		tag.put("Items", ItemHandlerHelper.writeItemList(stacks, registries));
		return tag;
	}

	public void deserializeNBT(@NotNull HolderLookup.Provider registries, @NotNull CompoundTag nbt) {
		NonNullList<ItemStack> loaded = ItemHandlerHelper.readItemList(nbt.getListOrEmpty("Items"), registries);
		if (loaded.size() != stacks.size()) {
			NonNullList<ItemStack> resized = NonNullList.withSize(stacks.size(), ItemStack.EMPTY);
			for (int i = 0; i < Math.min(loaded.size(), resized.size()); i++)
				resized.set(i, loaded.get(i));
			loaded = resized;
		}
		stacks = loaded;
	}
}
