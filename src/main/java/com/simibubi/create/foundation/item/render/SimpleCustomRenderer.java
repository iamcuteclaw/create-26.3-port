package com.simibubi.create.foundation.item.render;

import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * 26.3 删除了 {@code IClientItemExtensions#getCustomRenderer()}，所以这里不再负责「取回渲染器」，
 * 只保留 {@code initializeClient} 需要的注册入口——真正的渲染器存在 {@link CustomRenderedItems} 里。
 */
public class SimpleCustomRenderer implements IClientItemExtensions {

	protected final CustomRenderedItemModelRenderer renderer;

	protected SimpleCustomRenderer(CustomRenderedItemModelRenderer renderer) {
		this.renderer = renderer;
	}

	public static SimpleCustomRenderer create(Item item, CustomRenderedItemModelRenderer renderer) {
		CustomRenderedItems.register(item, renderer);
		return new SimpleCustomRenderer(renderer);
	}

	public CustomRenderedItemModelRenderer getRenderer() {
		return renderer;
	}

}
