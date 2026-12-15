package com.simibubi.create.foundation.transfer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.google.common.collect.MapMaker;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Presents a tank-oriented {@link IFluidHandler} as the transactional
 * {@link ResourceHandler}&lt;{@link FluidResource}&gt; that NeoForge's capability system expects.
 *
 * <p>Same design as {@link ItemHandlerResourceView}: the wrapped handler's {@code fill}/{@code drain}
 * take effect immediately and cannot be undone, so mutations are deferred in an ordered {@code pending}
 * list and replayed at <b>root commit</b>, reads fold {@code pending} on the fly (read-your-writes), and
 * an abort truncates back to the aborting depth's snapshot marker. Without this, any simulated probe
 * (NeoForge opens a transaction and aborts it) would permanently move real fluid — the fluid-side twin of
 * the mechanical arm bug (#1), and a likely contributor to the #4 ponder fluid glitches.
 *
 * <p>Views are shared per wrapped handler via {@link #of}, so all mutations of one handler inside a
 * single transaction land in the same {@code pending} list.
 */
public final class FluidHandlerResourceView implements ResourceHandler<FluidResource> {

	/** Identity-keyed, weakly-held cache; see {@link ItemHandlerResourceView}'s {@code CACHE}. */
	private static final Map<IFluidHandler, FluidHandlerResourceView> CACHE = new MapMaker()
		.weakKeys()
		.weakValues()
		.makeMap();

	/** {@return a shared transactional view over the given handler, or null when it is null} */
	public static @Nullable ResourceHandler<FluidResource> of(@Nullable IFluidHandler handler) {
		if (handler == null)
			return null;
		return CACHE.computeIfAbsent(handler, FluidHandlerResourceView::new);
	}

	private final IFluidHandler handler;
	private final Journal journal = new Journal();

	/** Deferred mutations, in application order; replayed for real at root commit. */
	private final List<Op> pending = new ArrayList<>();

	public FluidHandlerResourceView(IFluidHandler handler) {
		this.handler = handler;
	}

	/**
	 * {@return the Create-side handler backing this view}
	 *
	 * <p>26.3 的能力系统只认 {@link ResourceHandler}，Create 的 tank 仍以 {@link IFluidHandler} 表示，
	 * 所以两者之间架了这层视图。调用方若需要按具体 handler 类型做判断/强转
	 * （例如 {@code FluidTankBlock} 里对 {@code CreativeSmartFluidTank} 的特判），必须先拆回这一层。
	 */
	public IFluidHandler getHandler() {
		return handler;
	}

	@Override
	public int size() {
		return handler.getTanks();
	}

	@Override
	public FluidResource getResource(int index) {
		return FluidResource.of(getOverlayStack(index));
	}

	@Override
	public long getAmountAsLong(int index) {
		return getOverlayStack(index).getAmount();
	}

	@Override
	public long getCapacityAsLong(int index, FluidResource resource) {
		return handler.getTankCapacity(index);
	}

	@Override
	public boolean isValid(int index, FluidResource resource) {
		return !resource.isEmpty() && handler.isFluidValid(index, resource.toStack(1));
	}

	@Override
	public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
		if (resource.isEmpty() || amount <= 0 || index < 0 || index >= size() || !isValid(index, resource))
			return 0;

		FluidStack current = getOverlayStack(index);
		if (!current.isEmpty() && !FluidStack.isSameFluidSameComponents(current, resource.toStack(1)))
			return 0;
		int inserted = Math.min(amount, handler.getTankCapacity(index) - current.getAmount());
		if (inserted <= 0)
			return 0;

		journal.updateSnapshots(transaction);
		pending.add(new Op(index, resource.toStack(inserted), true));
		return inserted;
	}

	@Override
	public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
		if (resource.isEmpty() || amount <= 0 || index < 0 || index >= size())
			return 0;

		FluidStack current = getOverlayStack(index);
		if (current.isEmpty() || !FluidStack.isSameFluidSameComponents(current, resource.toStack(1)))
			return 0;
		int extracted = Math.min(current.getAmount(), amount);

		journal.updateSnapshots(transaction);
		pending.add(new Op(index, resource.toStack(extracted), false));
		return extracted;
	}

	// --- overlay reads ---

	/** {@return the tank's contents with every deferred mutation applied} */
	private FluidStack getOverlayStack(int index) {
		FluidStack base = handler.getFluidInTank(index);
		int inserted = 0;
		int removed = 0;
		FluidStack resource = null;
		for (Op op : pending) {
			if (op.slot != index)
				continue;
			if (resource == null)
				resource = op.stack;
			if (op.fill)
				inserted += op.stack.getAmount();
			else
				removed += op.stack.getAmount();
		}
		if (resource == null)
			return base;
		int amount = base.getAmount() - removed + inserted;
		if (amount <= 0)
			return FluidStack.EMPTY;
		FluidStack seed = base.isEmpty() ? resource : base;
		return seed.copyWithAmount(amount);
	}

	// --- deferred application ---

	private void apply(Op op) {
		if (op.fill)
			handler.fill(op.slot, op.stack, IFluidHandler.FluidAction.EXECUTE);
		else
			handler.drain(op.slot, op.stack, IFluidHandler.FluidAction.EXECUTE);
	}

	private record Op(int slot, FluidStack stack, boolean fill) {}

	/**
	 * Hooks the deferred mutations into the enclosing transaction; mirrors
	 * {@link ItemHandlerResourceView.Journal}.
	 */
	private class Journal extends SnapshotJournal<Integer> {
		@Override
		protected Integer createSnapshot() {
			return pending.size();
		}

		@Override
		protected void revertToSnapshot(Integer marker) {
			pending.subList(marker, pending.size()).clear();
		}

		@Override
		protected void onRootCommit(Integer marker) {
			List<Op> ops = new ArrayList<>(pending);
			pending.clear();
			for (Op op : ops)
				apply(op);
		}
	}
}
