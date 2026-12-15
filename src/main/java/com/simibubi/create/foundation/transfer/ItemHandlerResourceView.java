package com.simibubi.create.foundation.transfer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.google.common.collect.MapMaker;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Presents a slot-oriented {@link IItemHandler} as the transactional {@link ResourceHandler} that
 * NeoForge's capability system expects.
 *
 * <p>The wrapped handler speaks the legacy simulate/execute dialect: a {@code simulate=false} call takes
 * effect <b>immediately</b> and cannot be undone. Naively forwarding {@code insert}/{@code extract} with
 * EXECUTE would break NeoForge's transaction contract — a simulated operation (NeoForge opens a
 * transaction and aborts it) would permanently consume the resource. That exact sequence is how the
 * mechanical arm's probe extraction used to delete items off belts and depots (#1): the arm simulated an
 * extraction to measure availability, the item vanished for real, the follow-up real extraction came up
 * empty and the arm froze in {@code SEARCH_OUTPUTS} forever.
 *
 * <p>The fix defers every mutation: operations are parked in an ordered {@code pending} list and replayed
 * against the real handler at <b>root commit</b> — the only point where the whole transaction stack is
 * unwound and the wrapped handler's write methods (which open root transactions of their own) are safe to
 * call. Reads fold {@code pending} on the fly, so callers observe their own writes inside the
 * transaction. An abort truncates {@code pending} back to the aborting depth's snapshot marker, so
 * aborted work (simulated probes above all) never touches real storage at all.
 *
 * <p>Views must be shared per wrapped handler (see {@link #of}): within one transaction, all mutations of
 * the same handler have to land in the same {@code pending} list. All machinery runs on the thread owning
 * the transaction (NeoForge's {@code TransactionManager} is thread-local), matching Create's main-thread
 * usage.
 */
public final class ItemHandlerResourceView implements ResourceHandler<ItemResource> {

	/**
	 * Identity-keyed, weakly-held cache so every capability query for the same handler hands out the same
	 * view. Weak on both ends: keys die with their BE, values stay alive only while their holder (the
	 * capability cache) references them.
	 */
	private static final Map<IItemHandler, ItemHandlerResourceView> CACHE = new MapMaker()
		.weakKeys()
		.weakValues()
		.makeMap();

	/**
	 * {@return a shared transactional view over the given handler, or null when it is null}
	 *
	 * <p>{@code ItemStackHandler} (and subclasses) already implement the transactional contract natively
	 * and are returned as-is.
	 */
	public static @Nullable ResourceHandler<ItemResource> of(@Nullable IItemHandler handler) {
		if (handler == null)
			return null;
		if (handler instanceof ItemStackHandler stacks)
			return stacks;
		return CACHE.computeIfAbsent(handler, ItemHandlerResourceView::new);
	}

	private final IItemHandler handler;
	private final Journal journal = new Journal();

	/** Deferred mutations, in application order; replayed for real at root commit. */
	private final List<Op> pending = new ArrayList<>();

	private ItemHandlerResourceView(IItemHandler handler) {
		this.handler = handler;
	}

	/** {@return the handler backing this view} */
	public IItemHandler getHandler() {
		return handler;
	}

	@Override
	public int size() {
		return handler.getSlots();
	}

	@Override
	public ItemResource getResource(int index) {
		return ItemResource.of(getOverlayStack(index));
	}

	@Override
	public long getAmountAsLong(int index) {
		return getOverlayStack(index).getCount();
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
		if (resource.isEmpty() || amount <= 0 || index < 0 || index >= size() || !isValid(index, resource))
			return 0;

		ItemStack current = getOverlayStack(index);
		if (!current.isEmpty() && !resource.matches(current))
			return 0;
		int limit = Math.min(handler.getSlotLimit(index), resource.getMaxStackSize());
		int inserted = Math.min(amount, limit - current.getCount());
		if (inserted <= 0)
			return 0;

		journal.updateSnapshots(transaction);
		pending.add(new Op(index, resource.toStack(inserted), true));
		return inserted;
	}

	@Override
	public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
		if (resource.isEmpty() || amount <= 0 || index < 0 || index >= size())
			return 0;

		ItemStack current = getOverlayStack(index);
		if (current.isEmpty() || !resource.matches(current))
			return 0;
		int extracted = Math.min(current.getCount(), amount);

		journal.updateSnapshots(transaction);
		pending.add(new Op(index, resource.toStack(extracted), false));
		return extracted;
	}

	// --- overlay reads ---

	/** {@return the slot's contents with every deferred mutation applied} */
	private ItemStack getOverlayStack(int index) {
		ItemStack base = handler.getStackInSlot(index);
		int inserted = 0;
		int removed = 0;
		ItemStack resource = null;
		for (Op op : pending) {
			if (op.slot != index)
				continue;
			if (resource == null)
				resource = op.stack;
			if (op.insert)
				inserted += op.stack.getCount();
			else
				removed += op.stack.getCount();
		}
		if (resource == null)
			return base;
		int count = base.getCount() - removed + inserted;
		if (count <= 0)
			return ItemStack.EMPTY;
		ItemStack seed = base.isEmpty() ? resource : base;
		return seed.copyWithCount(count);
	}

	// --- deferred application ---

	private void apply(Op op) {
		if (op.insert)
			handler.insertItem(op.slot, op.stack.copy(), false);
		else
			handler.extractItem(op.slot, op.stack.getCount(), false);
	}

	private record Op(int slot, ItemStack stack, boolean insert) {}

	/**
	 * Hooks the deferred mutations into the enclosing transaction: an abort truncates {@code pending} back
	 * to the aborting depth's marker, a root commit replays everything that survived.
	 */
	private class Journal extends SnapshotJournal<Integer> {
		@Override
		protected Integer createSnapshot() {
			return pending.size();
		}

		@Override
		protected void revertToSnapshot(Integer marker) {
			// Abort — including an outer abort rolling up work from transactions that committed into
			// it: drop everything recorded after the snapshot was taken.
			pending.subList(marker, pending.size()).clear();
		}

		@Override
		protected void onRootCommit(Integer marker) {
			// Root commit: the transaction stack is fully unwound, so the wrapped handler's write
			// methods (which open root transactions of their own) are safe to call now. pending holds
			// exactly the ops of transactions that committed into this root, in application order.
			List<Op> ops = new ArrayList<>(pending);
			pending.clear();
			for (Op op : ops)
				apply(op);
		}
	}
}
