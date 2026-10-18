package com.simibubi.create.foundation.utility;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.component.DamageResistant;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.ItemStack;

/**
 * 26.3 removed the boolean {@code DataComponents#FIRE_RESISTANT}; fire immunity is now expressed
 * through {@code DataComponents#DAMAGE_RESISTANT}, which holds the set of damage types the item
 * ignores. Create used the old flag to decide whether diving gear survives lava, so this helper
 * re-expresses that check against the new component.
 */
public class FireResistanceHelper {
	private static final ResourceKey<DamageType>[] FIRE_TYPES =
		new ResourceKey[] { DamageTypes.IN_FIRE, DamageTypes.ON_FIRE, DamageTypes.LAVA };

	private FireResistanceHelper() {
	}

	public static boolean isFireResistant(ItemStack stack) {
		DamageResistant resistant = stack.get(DataComponents.DAMAGE_RESISTANT);
		if (resistant == null)
			return false;

		for (ResourceKey<DamageType> key : FIRE_TYPES) {
			var holder = BuiltInRegistries.DAMAGE_TYPE.get(key);
			if (holder.isPresent() && resistant.types()
				.contains(holder.get())) {
				return true;
			}
		}
		return false;
	}
}