package com.simibubi.create.foundation.item.render;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

/**
 * 记录「哪些物品使用 Create 自己的 {@link CustomRenderedItemModelRenderer}」。
 * <p>
 * 1.21 时代这里是靠 {@code IClientItemExtensions#getCustomRenderer()} 回查的；26.3 删掉了那个方法，
 * 于是改成在 {@code Item#initializeClient} 里直接登记「物品 → 渲染器」的映射。
 */
public class CustomRenderedItems {

	private static final Map<Item, CustomRenderedItemModelRenderer> ITEMS = new IdentityHashMap<>();

	private CustomRenderedItems() {}

	/**
	 * Track an item that uses a subclass of {@link CustomRenderedItemModelRenderer} as its custom renderer
	 * to automatically wrap its model with {@link CustomRenderedItemModel}.
	 * @param item     The item that should have its model swapped.
	 * @param renderer The renderer that draws it.
	 */
	public static void register(Item item, CustomRenderedItemModelRenderer renderer) {
		ITEMS.put(item, renderer);
	}

	public static CustomRenderedItemModelRenderer get(Item item) {
		return ITEMS.get(item);
	}

	/**
	 * This method must not be called before item registration is finished!
	 */
	public static void forEach(BiConsumer<Item, CustomRenderedItemModelRenderer> consumer) {
		ITEMS.forEach((item, renderer) -> {
			if (!BuiltInRegistries.ITEM.containsValue(item))
				return;
			consumer.accept(item, renderer);
		});
	}

}
