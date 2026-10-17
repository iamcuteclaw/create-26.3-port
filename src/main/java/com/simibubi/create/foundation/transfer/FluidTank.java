package com.simibubi.create.foundation.transfer;

import org.jetbrains.annotations.Nullable;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * A single-tank fluid storage.
 *
 * <p>Serves the same role on the fluid side that {@link ItemStackHandler} serves for items: it offers the
 * tank-oriented {@link IFluidHandler} shape Create is written against, while genuinely implementing the
 * transactional {@link ResourceHandler} contract so it can be registered as a capability and be driven by
 * other mods through the new API.
 */
public class FluidTank extends SnapshotJournal<FluidStack> implements IFluidHandler, ResourceHandler<FluidResource> {
	protected FluidStack fluidStack;
	protected int capacity;

	public FluidTank(int capacity) {
		this(FluidStack.EMPTY, capacity);
	}

	public FluidTank(FluidStack fluidStack, int capacity) {
		this.fluidStack = fluidStack;
		this.capacity = capacity;
	}

	public FluidTank setCapacity(int capacity) {
		this.capacity = capacity;
		return this;
	}

	public int getCapacity() {
		return capacity;
	}

	public FluidStack getFluid() {
		return fluidStack;
	}

	public int getFluidAmount() {
		return fluidStack.getAmount();
	}

	public void setFluid(FluidStack stack) {
		fluidStack = stack;
		onContentsChanged();
	}

	public boolean isFluidValid(FluidStack stack) {
		return true;
	}

	protected void onContentsChanged() {}

	// --- tank view ---

	@Override
	public int getTanks() {
		return 1;
	}

	@Override
	public FluidStack getFluidInTank(int tank) {
		return tank == 0 ? fluidStack : FluidStack.EMPTY;
	}

	@Override
	public int getTankCapacity(int tank) {
		return tank == 0 ? capacity : 0;
	}

	@Override
	public boolean isFluidValid(int tank, FluidStack stack) {
		return tank == 0 && isFluidValid(stack);
	}

	@Override
	public int fill(FluidStack resource, FluidAction action) {
		return fill(0, resource, action);
	}

	@Override
	public int fill(int tank, FluidStack resource, FluidAction action) {
		if (tank != 0 || resource.isEmpty())
			return 0;
		try (Transaction transaction = Transaction.openRoot()) {
			int inserted = insert(0, FluidResource.of(resource), resource.getAmount(), transaction);
			if (action.execute())
				transaction.commit();
			return inserted;
		}
	}

	@Override
	public FluidStack drain(FluidStack resource, FluidAction action) {
		return drain(0, resource, action);
	}

	@Override
	public FluidStack drain(int maxDrain, FluidAction action) {
		if (maxDrain <= 0 || fluidStack.isEmpty())
			return FluidStack.EMPTY;
		FluidStack present = fluidStack.copy();
		try (Transaction transaction = Transaction.openRoot()) {
			int drained = extract(0, FluidResource.of(present), maxDrain, transaction);
			if (action.execute())
				transaction.commit();
			return drained <= 0 ? FluidStack.EMPTY : present.copyWithAmount(drained);
		}
	}

	@Override
	public FluidStack drain(int tank, FluidStack resource, FluidAction action) {
		if (tank != 0 || resource.isEmpty() || !FluidStack.isSameFluidSameComponents(fluidStack, resource))
			return FluidStack.EMPTY;
		FluidStack present = fluidStack.copy();
		try (Transaction transaction = Transaction.openRoot()) {
			int drained = extract(0, FluidResource.of(present), resource.getAmount(), transaction);
			if (action.execute())
				transaction.commit();
			return drained <= 0 ? FluidStack.EMPTY : present.copyWithAmount(drained);
		}
	}

	@Override
	public ResourceHandler<FluidResource> asResourceHandler() {
		return this;
	}

	// --- transactional resource view ---

	@Override
	public int size() {
		return 1;
	}

	@Override
	public FluidResource getResource(int index) {
		return FluidResource.of(fluidStack);
	}

	@Override
	public long getAmountAsLong(int index) {
		return fluidStack.getAmount();
	}

	@Override
	public long getCapacityAsLong(int index, FluidResource resource) {
		if (resource.isEmpty() || isValid(index, resource))
			return capacity;
		return 0;
	}

	@Override
	public boolean isValid(int index, FluidResource resource) {
		return !resource.isEmpty() && isFluidValid(resource.toStack(1));
	}

	@Override
	public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
		if (index != 0 || resource.isEmpty() || amount <= 0)
			return 0;
		if (!fluidStack.isEmpty() && !resource.matches(fluidStack))
			return 0;
		if (!isFluidValid(resource.toStack(1)))
			return 0;

		int inserted = Math.min(amount, capacity - fluidStack.getAmount());
		if (inserted <= 0)
			return 0;

		updateSnapshots(transaction);
		if (fluidStack.isEmpty())
			fluidStack = resource.toStack(inserted);
		else
			fluidStack.grow(inserted);
		onContentsChanged();
		return inserted;
	}

	@Override
	public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
		if (index != 0 || resource.isEmpty() || amount <= 0 || fluidStack.isEmpty())
			return 0;
		if (!resource.matches(fluidStack))
			return 0;

		int extracted = Math.min(amount, fluidStack.getAmount());
		if (extracted <= 0)
			return 0;

		updateSnapshots(transaction);
		fluidStack = extracted >= fluidStack.getAmount() ? FluidStack.EMPTY
			: fluidStack.copyWithAmount(fluidStack.getAmount() - extracted);
		onContentsChanged();
		return extracted;
	}

	// --- snapshot journal ---

	@Override
	protected FluidStack createSnapshot() {
		return fluidStack.copy();
	}

	@Override
	protected void revertToSnapshot(@Nullable FluidStack snapshot) {
		fluidStack = snapshot == null ? FluidStack.EMPTY : snapshot;
	}

	@Override
	protected void onRootCommit(FluidStack originalState) {
		if (!FluidStack.isSameFluidSameComponents(originalState, fluidStack)
			|| originalState.getAmount() != fluidStack.getAmount())
			onContentsChanged();
	}
}
