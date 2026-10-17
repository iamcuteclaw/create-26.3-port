package com.simibubi.create.foundation.transfer;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * A fluid handler with no tanks: every fill and drain is rejected.
 */
public final class EmptyFluidHandler implements IFluidHandler {
	public static final EmptyFluidHandler INSTANCE = new EmptyFluidHandler();

	private EmptyFluidHandler() {}

	@Override
	public int getTanks() {
		return 0;
	}

	@Override
	public FluidStack getFluidInTank(int tank) {
		return FluidStack.EMPTY;
	}

	@Override
	public int getTankCapacity(int tank) {
		return 0;
	}

	@Override
	public boolean isFluidValid(int tank, FluidStack stack) {
		return false;
	}

	@Override
	public int fill(FluidStack resource, FluidAction action) {
		return 0;
	}

	@Override
	public int fill(int tank, FluidStack resource, FluidAction action) {
		return 0;
	}

	@Override
	public FluidStack drain(FluidStack resource, FluidAction action) {
		return FluidStack.EMPTY;
	}

	@Override
	public FluidStack drain(int maxDrain, FluidAction action) {
		return FluidStack.EMPTY;
	}

	@Override
	public FluidStack drain(int tank, FluidStack resource, FluidAction action) {
		return FluidStack.EMPTY;
	}

	@Override
	public ResourceHandler<FluidResource> asResourceHandler() {
		return new ResourceHandler<>() {
			@Override
			public int size() {
				return 0;
			}

			@Override
			public FluidResource getResource(int index) {
				throw new IndexOutOfBoundsException(index);
			}

			@Override
			public long getAmountAsLong(int index) {
				throw new IndexOutOfBoundsException(index);
			}

			@Override
			public long getCapacityAsLong(int index, FluidResource resource) {
				return 0;
			}

			@Override
			public boolean isValid(int index, FluidResource resource) {
				return false;
			}

			@Override
			public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
				return 0;
			}

			@Override
			public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
				return 0;
			}

			@Override
			public int insert(FluidResource resource, int amount, TransactionContext transaction) {
				return 0;
			}

			@Override
			public int extract(FluidResource resource, int amount, TransactionContext transaction) {
				return 0;
			}
		};
	}
}
