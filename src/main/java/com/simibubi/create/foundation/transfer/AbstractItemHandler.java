package com.simibubi.create.foundation.transfer;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Base class for {@link IItemHandler}s that are a view over something else, rather than storage of their own.
 *
 * <p>Such handlers still have to answer {@link #asResourceHandler()} because capabilities are resource based now,
 * so a lazily created, shared {@link ItemHandlerResourceView} is provided once and cached. Sharing matters:
 * within one transaction every mutation of this handler must land in the same view's deferred state.
 */
public abstract class AbstractItemHandler implements IItemHandler {
	private ResourceHandler<ItemResource> resourceView;

	@Override
	public ResourceHandler<ItemResource> asResourceHandler() {
		if (resourceView == null)
			resourceView = ItemHandlerResourceView.of(this);
		return resourceView;
	}
}
