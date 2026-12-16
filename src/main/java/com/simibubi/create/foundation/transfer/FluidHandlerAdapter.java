package com.simibubi.create.foundation.transfer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Exposes any NeoForge {@link ResourceHandler} of {@link FluidResource}s through the tank-oriented
 * {@link IFluidHandler} view used throughout Create, and provides the capability lookups that return it.
 */
public class FluidHandlerAdapter implements IFluidHandler {
	private final ResourceHandler<FluidResource> handler;

	private FluidHandlerAdapter(ResourceHandler<FluidResource> handler) {
		this.handler = handler;
	}

	/** Wraps the given handler, returning it unchanged when it already speaks the tank-oriented view. */
	public static @Nullable IFluidHandler wrap(@Nullable ResourceHandler<FluidResource> handler) {
		if (handler == null)
			return null;
		// 26.3: Create 自己的 tank 通过 FluidHandlerResourceView 暴露成 ResourceHandler。
		// 这里必须先拆回真正的 IFluidHandler，否则调用方对具体类型的 instanceof/强转（例如
		// FluidTankBlock 里对 CreativeSmartFluidTank 的判断）会永远失败——创造流体储罐因此填不进液体。
		if (handler instanceof FluidHandlerResourceView view)
			return view.getHandler();
		return handler instanceof IFluidHandler tankView ? tankView : new FluidHandlerAdapter(handler);
	}

	/** {@return the fluid handler for one item, with any replacement available via {@link IFluidHandlerItem#getContainer()}} */
	public static @Nullable IFluidHandlerItem getItem(ItemStack stack) {
		if (stack.isEmpty())
			return null;

		// Buckets replace the item in the slot when filled or emptied.
		ItemStacksResourceHandler slot = new ItemStacksResourceHandler(1);
		slot.set(0, ItemResource.of(stack), 1);
		ItemAccess access = ItemAccess.forHandlerIndexStrict(slot, 0).oneByOne();
		ResourceHandler<FluidResource> handler = access.getCapability(Capabilities.Fluid.ITEM);
		return handler == null ? null : new ItemAdapter(handler, access);
	}

	@Override
	public ResourceHandler<FluidResource> asResourceHandler() {
		return handler;
	}

	@Override
	public int getTanks() {
		return handler.size();
	}

	@Override
	public FluidStack getFluidInTank(int tank) {
		if (tank < 0 || tank >= getTanks())
			return FluidStack.EMPTY;
		FluidResource resource = handler.getResource(tank);
		return resource.isEmpty() ? FluidStack.EMPTY : resource.toStack(handler.getAmountAsInt(tank));
	}

	@Override
	public int getTankCapacity(int tank) {
		if (tank < 0 || tank >= getTanks())
			return 0;
		return handler.getCapacityAsInt(tank, FluidResource.EMPTY);
	}

	@Override
	public boolean isFluidValid(int tank, FluidStack stack) {
		return tank >= 0 && tank < getTanks() && !stack.isEmpty() && handler.isValid(tank, FluidResource.of(stack));
	}

	@Override
	public int fill(FluidStack resource, FluidAction action) {
		if (resource.isEmpty())
			return 0;

		try (Transaction transaction = Transaction.openRoot()) {
			int inserted = 0;
			for (int tank = 0; tank < getTanks() && inserted < resource.getAmount(); tank++)
				inserted += handler.insert(tank, FluidResource.of(resource), resource.getAmount() - inserted,
					transaction);
			if (action.execute())
				transaction.commit();
			return inserted;
		}
	}

	@Override
	public int fill(int tank, FluidStack resource, FluidAction action) {
		if (resource.isEmpty() || tank < 0 || tank >= getTanks())
			return 0;

		try (Transaction transaction = Transaction.openRoot()) {
			int inserted = handler.insert(tank, FluidResource.of(resource), resource.getAmount(), transaction);
			if (action.execute())
				transaction.commit();
			return inserted;
		}
	}

	@Override
	public FluidStack drain(FluidStack resource, FluidAction action) {
		if (resource.isEmpty())
			return FluidStack.EMPTY;

		try (Transaction transaction = Transaction.openRoot()) {
			int drained = 0;
			for (int tank = 0; tank < getTanks() && drained < resource.getAmount(); tank++)
				drained += handler.extract(tank, FluidResource.of(resource), resource.getAmount() - drained,
					transaction);
			if (action.execute())
				transaction.commit();
			return drained <= 0 ? FluidStack.EMPTY : resource.copyWithAmount(drained);
		}
	}

	@Override
	public FluidStack drain(int maxDrain, FluidAction action) {
		if (maxDrain <= 0)
			return FluidStack.EMPTY;

		try (Transaction transaction = Transaction.openRoot()) {
			int drained = 0;
			FluidStack prototype = FluidStack.EMPTY;
			for (int tank = 0; tank < getTanks() && drained < maxDrain; tank++) {
				FluidResource resource = handler.getResource(tank);
				if (resource.isEmpty())
					continue;
				if (prototype.isEmpty())
					prototype = resource.toStack(1);
				drained += handler.extract(tank, resource, maxDrain - drained, transaction);
			}
			if (action.execute())
				transaction.commit();
			return drained <= 0 ? FluidStack.EMPTY : prototype.copyWithAmount(drained);
		}
	}

	@Override
	public FluidStack drain(int tank, FluidStack resource, FluidAction action) {
		if (resource.isEmpty() || tank < 0 || tank >= getTanks())
			return FluidStack.EMPTY;

		try (Transaction transaction = Transaction.openRoot()) {
			int drained = handler.extract(tank, FluidResource.of(resource), resource.getAmount(), transaction);
			if (action.execute())
				transaction.commit();
			return drained <= 0 ? FluidStack.EMPTY : resource.copyWithAmount(drained);
		}
	}

	/** {@return the fluid handler of a block, or {@code null} if it exposes none} */
	public static @Nullable IFluidHandler get(Level level, BlockPos pos, @Nullable Direction side) {
		return wrap(level.getCapability(Capabilities.Fluid.BLOCK, pos, side));
	}

	/** {@return the fluid handler of a block, or {@code null} if it exposes none} */
	public static @Nullable IFluidHandler get(Level level, BlockPos pos, BlockState state,
		@Nullable BlockEntity blockEntity, @Nullable Direction side) {
		return wrap(level.getCapability(Capabilities.Fluid.BLOCK, pos, state, blockEntity, side));
	}

	private static final class ItemAdapter extends FluidHandlerAdapter implements IFluidHandlerItem {
		private final ItemAccess access;

		private ItemAdapter(ResourceHandler<FluidResource> handler, ItemAccess access) {
			super(handler);
			this.access = access;
		}

		@Override
		public ItemStack getContainer() {
			return access.getResource().toStack(access.getAmount());
		}
	}
}
