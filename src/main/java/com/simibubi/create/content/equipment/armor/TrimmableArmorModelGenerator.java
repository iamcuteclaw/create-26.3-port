package com.simibubi.create.content.equipment.armor;

import com.simibubi.create.Create;
import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.generators.RegistrateItemModelGenerator;

import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.world.item.Item;

/**
 * Cardboard armour used to bake one extra trimmed item model per trim material, because 1.21 selected the
 * trim look through an item-model predicate.
 *
 * <p>26.3 draws trims on the equipment layer instead, so the item model is a plain flat sprite again and
 * this is just a named alias for the standard generator.
 */
public class TrimmableArmorModelGenerator {

	public static void generate(DataGenContext<Item, ? extends Item> c, RegistrateItemModelGenerator p) {
		p.generateFlatItem(c.get(), new Material(Create.asResource("item/" + c.getName())));
	}
}
