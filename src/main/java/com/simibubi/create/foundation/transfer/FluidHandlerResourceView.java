package com.simibubi.create.foundation.transfer;

import org.jetbrains.annotations.Nullable;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * 把 tank 风格的 {@link IFluidHandler} 呈现为 NeoForge 能力系统要求的
 * {@link ResourceHandler}&lt;{@link FluidResource}&gt;。
 * <p>
 * 与 {@link ItemHandlerResourceView} 同源：视图不持有自己的日志，回滚是通过「只在前台提交后使用」
 * 来规避的。
 */
public final class FluidHandlerResourceView implements ResourceHandler<FluidResource> {

	private final IFluidHandler handler;

	public FluidHandlerResourceView(IFluidHandler handler) {
		this.handler = handler;
	}

	/** null 安全的工厂：能力提供者允许用 null 表示「不支持」。 */
	public static ResourceHandler<FluidResource> of(@Nullable IFluidHandler handler) {
		return handler == null ? null : new FluidHandlerResourceView(handler);
	}

	@Override
	public int size() {
		return handler.getTanks();
	}

	@Override
	public FluidResource getResource(int index) {
		return FluidResource.of(handler.getFluidInTank(index));
	}

	@Override
	public long getAmountAsLong(int index) {
		return handler.getFluidInTank(index)
			.getAmount();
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
		if (resource.isEmpty() || amount <= 0)
			return 0;
		FluidStack stack = resource.toStack(amount);
		return handler.fill(index, stack, IFluidHandler.FluidAction.EXECUTE);
	}

	@Override
	public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
		if (resource.isEmpty() || amount <= 0)
			return 0;
		FluidStack drained = handler.drain(index, resource.toStack(amount), IFluidHandler.FluidAction.EXECUTE);
		return drained.getAmount();
	}

}
