package com.simibubi.create.foundation.transfer;

import net.neoforged.neoforge.fluids.FluidStack;

/**
 * A single-tank view, the shape Create's multi-block tank machinery is written against.
 *
 * <p>NeoForge dropped its own {@code IFluidTank} together with the old fluid capability, so this keeps the
 * familiar {@code getFluid}/{@code getFluidAmount}/{@code getCapacity} trio alive on top of the transactional
 * {@link IFluidHandler} replacement. Everything that already implements a one-tank handler can implement this
 * without any extra work, since the indexed accessors collapse onto the singular ones.
 */
public interface IFluidTank extends IFluidHandler {

	/** The contents of this tank. May be {@link FluidStack#EMPTY}, never {@code null}. */
	FluidStack getFluid();

	/** The amount of fluid currently held, in mB. */
	int getFluidAmount();

	/** The maximum amount this tank can hold, in mB. */
	int getCapacity();

	@Override
	default int getTanks() {
		return 1;
	}

	@Override
	default FluidStack getFluidInTank(int tank) {
		return getFluid();
	}

	@Override
	default int getTankCapacity(int tank) {
		return getCapacity();
	}
}
