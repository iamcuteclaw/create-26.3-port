package com.simibubi.create.foundation.transfer;

import net.minecraft.world.level.material.Fluid;
import com.simibubi.create.foundation.transfer.EmptyFluidHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Tank-oriented view over a {@link ResourceHandler} of {@link FluidResource}s.
 *
 * <p>The counterpart of {@link IItemHandler} on the fluid side: NeoForge's fluid capability now speaks in
 * resources, amounts and transactions, while Create's pipe and tank machinery is written around "fill this
 * stack, drain that much, tell me the resulting stack". {@link FluidAction} keeps the former simulate/execute
 * flag working, and is translated into a transaction that is either committed or rolled back.
 */
public interface IFluidHandler {
	enum FluidAction {
		SIMULATE, EXECUTE;

		public boolean simulate() {
			return this == SIMULATE;
		}

		public boolean execute() {
			return this == EXECUTE;
		}
	}

	/** The number of tanks in this handler. */
	int getTanks();

	/** The contents of the given tank. May be {@link FluidStack#EMPTY}, never {@code null}. */
	FluidStack getFluidInTank(int tank);

	/** The capacity of the given tank in mB. */
	int getTankCapacity(int tank);

	/** Whether the given tank accepts the given fluid, ignoring what is currently in it. */
	default boolean isFluidValid(int tank, FluidStack stack) {
		return true;
	}

	/** Fills any tank, returning the amount accepted. */
	int fill(FluidStack resource, FluidAction action);

	/** Fills the given tank, returning the amount accepted. */
	int fill(int tank, FluidStack resource, FluidAction action);

	/** Drains the given fluid from any tank, returning what was drained. */
	FluidStack drain(FluidStack resource, FluidAction action);

	/** Drains up to the given amount from any tank, returning what was drained. */
	FluidStack drain(int maxDrain, FluidAction action);

	/** Drains the given fluid from the given tank, returning what was drained. */
	FluidStack drain(int tank, FluidStack resource, FluidAction action);

	/** {@return whether every tank is empty} */
	default boolean isEmpty() {
		for (int tank = 0; tank < getTanks(); tank++)
			if (!getFluidInTank(tank).isEmpty())
				return false;
		return true;
	}

	/** The underlying resource handler, sharing the same backing storage. */
	ResourceHandler<FluidResource> asResourceHandler();

	/** {@return a handler that never accepts or provides anything} */
	static IFluidHandler empty() {
		return EmptyFluidHandler.INSTANCE;
	}

	/** Convenience for the very common "is this the same fluid" check. */
	static boolean matches(FluidStack a, FluidStack b) {
		return FluidStack.isSameFluidSameComponents(a, b);
	}

	/** Convenience for {@link Fluid} identity checks without allocating a stack. */
	static boolean isFluid(FluidStack stack, Fluid fluid) {
		return !stack.isEmpty() && stack.getFluid() == fluid;
	}
}
