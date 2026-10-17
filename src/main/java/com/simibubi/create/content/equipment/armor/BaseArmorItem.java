package com.simibubi.create.content.equipment.armor;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/**
 * Common base for Create's wearable equipment.
 *
 * <p>{@code ArmorItem} is gone in 26.3: everything that used to live in it (slot, durability, attribute
 * modifiers, enchantability, repair tag and the equipment asset) is now set on {@link Item.Properties} by
 * {@code humanoidArmor(material, type)}, and the worn texture is looked up from the
 * {@code assets/<namespace>/equipment/<name>.json} definition instead of an overridden method. What is left
 * here is the layer texture name, which Create's own layered backtank renderer still reads.
 */
public class BaseArmorItem extends Item {
	protected final Identifier textureLoc;

	public BaseArmorItem(Properties properties, Identifier textureLoc) {
		super(properties.stacksTo(1));
		this.textureLoc = textureLoc;
	}

	public Identifier getTextureLoc() {
		return textureLoc;
	}
}
