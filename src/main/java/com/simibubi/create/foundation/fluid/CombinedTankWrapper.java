package com.simibubi.create.foundation.fluid;

import com.simibubi.create.foundation.transfer.CombinedInvWrapper;
import com.simibubi.create.foundation.transfer.EmptyFluidHandler;
import com.simibubi.create.foundation.transfer.IFluidHandler.FluidAction;
import java.util.Objects;
import net.createmod.catnip.api.data.Iterate;
import net.neoforged.neoforge.fluids.FluidStack;
import com.simibubi.create.foundation.transfer.IFluidHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Combines multiple IFluidHandlers into one interface (See CombinedInvWrapper
 * for items)
 */
public class CombinedTankWrapper implements IFluidHandler {

	protected final IFluidHandler[] itemHandler;
	protected final int[] baseIndex;
	protected final int tankCount;
	protected boolean enforceVariety;
	private final ResourceHandler<FluidResource> resourceHandler = new ResourceHandler<>() {
		@Override
		public int size() {
			return tankCount;
		}

		@Override
		public FluidResource getResource(int tank) {
			Objects.checkIndex(tank, tankCount);
			return FluidResource.of(getFluidInTank(tank));
		}

		@Override
		public long getAmountAsLong(int tank) {
			Objects.checkIndex(tank, tankCount);
			return getFluidInTank(tank).getAmount();
		}

		@Override
		public long getCapacityAsLong(int tank, FluidResource resource) {
			Objects.checkIndex(tank, tankCount);
			return getTankCapacity(tank);
		}

		@Override
		public boolean isValid(int tank, FluidResource resource) {
			Objects.checkIndex(tank, tankCount);
			return !resource.isEmpty() && isFluidValid(tank, resource.toStack(1));
		}

		@Override
		public int insert(int tank, FluidResource resource, int amount, TransactionContext transaction) {
			Objects.checkIndex(tank, tankCount);
			return getHandlerFromIndex(getIndexForSlot(tank)).asResourceHandler()
				.insert(getSlotFromIndex(tank, getIndexForSlot(tank)), resource, amount, transaction);
		}

		@Override
		public int extract(int tank, FluidResource resource, int amount, TransactionContext transaction) {
			Objects.checkIndex(tank, tankCount);
			return getHandlerFromIndex(getIndexForSlot(tank)).asResourceHandler()
				.extract(getSlotFromIndex(tank, getIndexForSlot(tank)), resource, amount, transaction);
		}
	};

	public CombinedTankWrapper(IFluidHandler... fluidHandlers) {
		this.itemHandler = fluidHandlers;
		this.baseIndex = new int[fluidHandlers.length];
		int index = 0;
		for (int i = 0; i < fluidHandlers.length; i++) {
			index += fluidHandlers[i].getTanks();
			baseIndex[i] = index;
		}
		this.tankCount = index;
	}

	@Override
	public ResourceHandler<FluidResource> asResourceHandler() {
		return resourceHandler;
	}

	public CombinedTankWrapper enforceVariety() {
		enforceVariety = true;
		return this;
	}

	@Override
	public int getTanks() {
		return tankCount;
	}

	@Override
	public FluidStack getFluidInTank(int tank) {
		int index = getIndexForSlot(tank);
		IFluidHandler handler = getHandlerFromIndex(index);
		tank = getSlotFromIndex(tank, index);
		return handler.getFluidInTank(tank);
	}

	@Override
	public int getTankCapacity(int tank) {
		int index = getIndexForSlot(tank);
		IFluidHandler handler = getHandlerFromIndex(index);
		int localSlot = getSlotFromIndex(tank, index);
		return handler.getTankCapacity(localSlot);
	}

	@Override
	public boolean isFluidValid(int tank, FluidStack stack) {
		int index = getIndexForSlot(tank);
		IFluidHandler handler = getHandlerFromIndex(index);
		int localSlot = getSlotFromIndex(tank, index);
		return handler.isFluidValid(localSlot, stack);
	}

	@Override
	public int fill(int tank, FluidStack resource, FluidAction action) {
		int index = getIndexForSlot(tank);
		return getHandlerFromIndex(index).fill(getSlotFromIndex(tank, index), resource, action);
	}

	@Override
	public int fill(FluidStack resource, FluidAction action) {
		if (resource.isEmpty())
			return 0;

		int filled = 0;
		resource = resource.copy();

		boolean fittingHandlerFound = false;
		Outer: for (boolean searchPass : Iterate.trueAndFalse) {
			for (IFluidHandler iFluidHandler : itemHandler) {

				for (int i = 0; i < iFluidHandler.getTanks(); i++)
					if (searchPass && FluidStack.isSameFluidSameComponents(iFluidHandler.getFluidInTank(i), resource))
						fittingHandlerFound = true;

				if (searchPass && !fittingHandlerFound)
					continue;

				int filledIntoCurrent = iFluidHandler.fill(resource, action);
				resource.shrink(filledIntoCurrent);
				filled += filledIntoCurrent;

				if (resource.isEmpty())
					break Outer;
				if (fittingHandlerFound && (enforceVariety || filledIntoCurrent != 0))
					break Outer;
			}
		}

		return filled;
	}

	@Override
	public FluidStack drain(FluidStack resource, FluidAction action) {
		if (resource.isEmpty())
			return resource;

		FluidStack drained = FluidStack.EMPTY;
		resource = resource.copy();

		for (IFluidHandler iFluidHandler : itemHandler) {
			FluidStack drainedFromCurrent = iFluidHandler.drain(resource, action);
			int amount = drainedFromCurrent.getAmount();
			resource.shrink(amount);

			if (!drainedFromCurrent.isEmpty() && (drained.isEmpty() || FluidStack.isSameFluidSameComponents(drainedFromCurrent, drained)))
				drained = new FluidStack(drainedFromCurrent.getFluid(), amount + drained.getAmount(),
					drainedFromCurrent.getComponentsPatch());
			if (resource.isEmpty())
				break;
		}

		return drained;
	}

	@Override
	public FluidStack drain(int maxDrain, FluidAction action) {
		FluidStack drained = FluidStack.EMPTY;

		for (IFluidHandler iFluidHandler : itemHandler) {
			FluidStack drainedFromCurrent = iFluidHandler.drain(maxDrain, action);
			int amount = drainedFromCurrent.getAmount();
			maxDrain -= amount;

			if (!drainedFromCurrent.isEmpty() && (drained.isEmpty() || FluidStack.isSameFluidSameComponents(drainedFromCurrent, drained)))
				drained = new FluidStack(drainedFromCurrent.getFluid(), amount + drained.getAmount(),
					drainedFromCurrent.getComponentsPatch());
			if (maxDrain == 0)
				break;
		}

		return drained;
	}

	@Override
	public FluidStack drain(int tank, FluidStack resource, FluidAction action) {
		int index = getIndexForSlot(tank);
		return getHandlerFromIndex(index).drain(getSlotFromIndex(tank, index), resource, action);
	}

	protected int getIndexForSlot(int slot) {
		if (slot < 0)
			return -1;
		for (int i = 0; i < baseIndex.length; i++)
			if (slot - baseIndex[i] < 0)
				return i;
		return -1;
	}

	protected IFluidHandler getHandlerFromIndex(int index) {
		if (index < 0 || index >= itemHandler.length)
			return EmptyFluidHandler.INSTANCE;
		return itemHandler[index];
	}

	protected int getSlotFromIndex(int slot, int index) {
		if (index <= 0 || index >= baseIndex.length)
			return slot;
		return slot - baseIndex[index - 1];
	}
}
