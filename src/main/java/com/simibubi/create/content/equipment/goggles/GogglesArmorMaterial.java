package com.simibubi.create.content.equipment.goggles;

import java.util.Map;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

/**
 * 工程师护目镜的护甲材质。
 *
 * <p>26.3 的佩戴外观走**装备资源**体系：
 * {@code ArmorMaterial.assetId} → {@code assets/create/equipment/goggles.json}
 * → {@code assets/create/textures/entity/equipment/humanoid/goggles.png}（64×32 人形层，
 * 头部正面 8×8 纹素）。由 vanilla 的护甲层渲染器贴在脸上，位置不用自己算。
 *
 * <p><b>为什么单独一个类</b>：护目镜的物品注册发生在 {@code AllItems} 的静态初始化里，
 * 若这里引用 {@code AllArmorMaterials}，会形成类初始化循环
 * （AllItems → AllArmorMaterials → AllSoundEvents → AllItems.SUPER_GLUE，
 * 而 SUPER_GLUE 声明在 GOGGLES 之后，此刻还是 null）。
 * 本类只依赖原版 {@code SoundEvents} / {@code ItemTags}，不碰那两个类。
 */
public class GogglesArmorMaterial {

	public static final ArmorMaterial GOGGLES = new ArmorMaterial(
		/* durability */ 0,
		Map.of(ArmorType.BOOTS, 0, ArmorType.LEGGINGS, 0, ArmorType.CHESTPLATE, 0, ArmorType.HELMET, 0,
			ArmorType.BODY, 0),
		// 26.3 的 humanoidArmor 会走 Enchantable，而它要求附魔值**为正**（0 会抛
		// "Enchantment value must be positive, but was 0"）⇒ 用最小正值 1。
		/* enchantmentValue */ 1,
		SoundEvents.ARMOR_EQUIP_LEATHER,
		0.0F,
		0.0F,
		ItemTags.REPAIRS_LEATHER_ARMOR,
		ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath("create", "goggles")));

	private GogglesArmorMaterial() {}
}
