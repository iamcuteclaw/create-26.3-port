package com.simibubi.create.foundation.transfer;

import java.util.List;

import org.jetbrains.annotations.NotNull;

import com.mojang.serialization.DynamicOps;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * Slot-oriented helpers on top of {@link IItemHandler}.
 *
 * <p>Also hosts the item-list NBT helpers that the codebase previously relied on from catnip, so that item
 * storage serialization is defined in exactly one place.
 */
public final class ItemHandlerHelper {
	private ItemHandlerHelper() {}

	/** Inserts into the first slot that accepts the stack, returning the remainder. */
	public static @NotNull ItemStack insertItem(IItemHandler handler, @NotNull ItemStack stack, boolean simulate) {
		if (stack.isEmpty())
			return ItemStack.EMPTY;

		for (int slot = 0; slot < handler.getSlots(); slot++) {
			stack = handler.insertItem(slot, stack, simulate);
			if (stack.isEmpty())
				return ItemStack.EMPTY;
		}
		return stack;
	}

	/** Inserts into all slots, distributing the stack, returning the remainder. */
	public static @NotNull ItemStack insertItemStacked(IItemHandler handler, @NotNull ItemStack stack,
		boolean simulate) {
		return insertItem(handler, stack, simulate);
	}

	/** Extracts up to {@code amount} items from the first non-empty slot. */
	public static @NotNull ItemStack extractItem(IItemHandler handler, int amount, boolean simulate) {
		for (int slot = 0; slot < handler.getSlots(); slot++) {
			ItemStack extracted = handler.extractItem(slot, amount, simulate);
			if (!extracted.isEmpty())
				return extracted;
		}
		return ItemStack.EMPTY;
	}

	public static int calcRedstoneFromInventory(IItemHandler handler) {
		int slots = handler.getSlots();
		if (slots == 0)
			return 0;

		float filled = 0;
		for (int slot = 0; slot < slots; slot++) {
			ItemStack stack = handler.getStackInSlot(slot);
			if (stack.isEmpty())
				continue;
			int limit = Math.min(handler.getSlotLimit(slot), stack.getMaxStackSize());
			if (limit <= 0)
				continue;
			filled += (float) stack.getCount() / limit;
		}

		return Math.round(filled / slots * 14.0F) + (filled > 0 ? 1 : 0);
	}

	public static @NotNull ItemStack copyStackWithSize(@NotNull ItemStack stack, int size) {
		return size <= 0 ? ItemStack.EMPTY : stack.copyWithCount(size);
	}

	public static @NotNull ItemStackTemplate templateOf(@NotNull ItemStack stack) {
		return ItemStackTemplate.fromNonEmptyStack(stack);
	}

	// --- item list NBT ---

	public static @NotNull ListTag writeItemList(List<ItemStack> items, HolderLookup.Provider registries) {
		ListTag out = new ListTag();
		RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
		for (ItemStack stack : items)
			out.add(encode(stack, ops));
		return out;
	}

	public static @NotNull NonNullList<ItemStack> readItemList(ListTag tag, HolderLookup.Provider registries) {
		RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
		NonNullList<ItemStack> out = NonNullList.withSize(tag.size(), ItemStack.EMPTY);
		for (int i = 0; i < tag.size(); i++)
			out.set(i, decode(tag.get(i), ops));
		return out;
	}

	private static Tag encode(ItemStack stack, DynamicOps<Tag> ops) {
		return ItemStack.OPTIONAL_CODEC.encodeStart(ops, stack)
			.getOrThrow();
	}

	private static ItemStack decode(Tag tag, DynamicOps<Tag> ops) {
		return ItemStack.OPTIONAL_CODEC.parse(ops, tag)
			.result()
			.orElse(ItemStack.EMPTY);
	}
}
