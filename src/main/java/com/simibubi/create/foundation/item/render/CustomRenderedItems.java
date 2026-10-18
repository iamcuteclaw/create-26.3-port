package com.simibubi.create.foundation.item.render;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

/**
 * 记录「哪些物品使用 Create 自己的 {@link CustomRenderedItemModelRenderer}」。
 * <p>
 * 1.21 时代这里是靠 {@code IClientItemExtensions#getCustomRenderer()} 回查的；26.3 删掉了那个方法，
 * 于是改成在 {@code Item#initializeClient} 里直接登记「物品 → 渲染器」的映射。
 */
public class CustomRenderedItems {

	private static final Map<Item, Supplier<CustomRenderedItemModelRenderer>> ITEMS = new IdentityHashMap<>();

	private CustomRenderedItems() {}

	/**
	 * Track an item that uses a subclass of {@link CustomRenderedItemModelRenderer} as its custom renderer
	 * to automatically wrap its model with {@link CustomRenderedItemModel}.
	 * @param item     The item that should have its model swapped.
	 * @param renderer The renderer that draws it.
	 */
	public static void register(Item item, CustomRenderedItemModelRenderer renderer) {
		register(item, () -> renderer);
	}

	/**
	 * mc26.3: prefer this overload. Renderer classes are client-only, so they must not be instantiated
	 * while items are being constructed on the server - the supplier is resolved during
	 * {@code RegisterClientExtensionsEvent} instead.
	 */
	public static void register(Item item, Supplier<CustomRenderedItemModelRenderer> renderer) {
		ITEMS.put(item, renderer);
	}

	public static CustomRenderedItemModelRenderer get(Item item) {
		Supplier<CustomRenderedItemModelRenderer> supplier = ITEMS.get(item);
		return supplier == null ? null : supplier.get();
	}

	/**
	 * This method must not be called before item registration is finished!
	 */
	public static void forEach(BiConsumer<Item, CustomRenderedItemModelRenderer> consumer) {
		ITEMS.forEach((item, supplier) -> {
			if (!BuiltInRegistries.ITEM.containsValue(item))
				return;
			CustomRenderedItemModelRenderer renderer = supplier.get();
			if (renderer != null)
				consumer.accept(item, renderer);
		});
	}

}
