package com.simibubi.create.content.equipment.tool;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;

/**
 * Tool materials for Create's own tools.
 *
 * <p>26.3 replaced the {@code Tier} interface with the {@link ToolMaterial} record, whose values are ordinary
 * constants rather than registry objects. Cardboard is deliberately feeble: it barely holds an edge, which is
 * the whole point of the joke.
 */
public class AllToolMaterials {

	public static final ToolMaterial CARDBOARD = new ToolMaterial(
		BlockTags.INCORRECT_FOR_WOODEN_TOOL,
		/* durability */ 59,
		/* speed */ 2.0F,
		/* attackDamageBonus */ 0.0F,
		/* enchantmentValue */ 15,
		/* repairItems */ net.minecraft.tags.ItemTags.WOODEN_TOOL_MATERIALS);

	private AllToolMaterials() {}
}
