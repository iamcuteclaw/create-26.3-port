package com.simibubi.create.content.equipment.armor;

import java.util.Map;

import com.google.common.collect.Maps;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.Create;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

/**
 * Armour materials for Create's wearable equipment.
 *
 * <p>26.3 turned {@code ArmorMaterial} into a plain record that is carried by each item instead of being
 * registered into a registry, so these are ordinary constants now. The {@code durability} value is a
 * multiplier over {@link ArmorType}'s per-slot unit, exactly like the old {@code Type.getDurability(int)},
 * and the {@link EquipmentAsset} key points at the equipment definition and layer textures under
 * {@code assets/create/equipment/}.
 */
public class AllArmorMaterials {

	public static final ArmorMaterial COPPER = new ArmorMaterial(
		/* durability */ 7,
		defense(1, 3, 4, 2, 4),
		/* enchantmentValue */ 7,
		AllSoundEvents.COPPER_ARMOR_EQUIP.getMainEventHolder(),
		0.0F,
		0.0F,
		ItemTags.REPAIRS_COPPER_ARMOR,
		asset("copper_diving"));

	public static final ArmorMaterial CARDBOARD = new ArmorMaterial(
		4,
		defense(1, 1, 1, 1, 2),
		4,
		SoundEvents.ARMOR_EQUIP_LEATHER,
		0.0F,
		0.0F,
		ItemTags.REPAIRS_LEATHER_ARMOR,
		asset("cardboard"));

	/**
	 * 工程师护目镜。
	 *
	 * <p>上游 1.21.1 用的是老机制（{@code Equipable} + 直接把物品模型画在头盔槽），
	 * 26.3 改成独立的装备资源（equipment json + 人形护甲层贴图），所以这里要显式给一份材质。
	 * 护目镜不可损坏、无护甲值，护甲层贴图是
	 * {@code assets/create/textures/entity/equipment/humanoid/goggles.png}（脸部区域）。
	 */
	public static final ArmorMaterial GOGGLES = new ArmorMaterial(
		0,
		defense(0, 0, 0, 0, 0),
		0,
		SoundEvents.ARMOR_EQUIP_LEATHER,
		0.0F,
		0.0F,
		ItemTags.REPAIRS_LEATHER_ARMOR,
		asset("goggles"));

	public static final ArmorMaterial NETHERITE_DIVING = new ArmorMaterial(
		37,
		defense(3, 6, 8, 3, 19),
		15,
		SoundEvents.ARMOR_EQUIP_NETHERITE,
		3.0F,
		0.1F,
		ItemTags.REPAIRS_NETHERITE_ARMOR,
		asset("netherite_diving"));

	private static Map<ArmorType, Integer> defense(int boots, int leggings, int chestplate, int helmet, int body) {
		return Maps.newEnumMap(Map.of(
			ArmorType.BOOTS, boots,
			ArmorType.LEGGINGS, leggings,
			ArmorType.CHESTPLATE, chestplate,
			ArmorType.HELMET, helmet,
			ArmorType.BODY, body));
	}

	private static ResourceKey<EquipmentAsset> asset(String name) {
		Identifier id = Create.asResource(name);
		return ResourceKey.create(EquipmentAssets.ROOT_ID, id);
	}
}
