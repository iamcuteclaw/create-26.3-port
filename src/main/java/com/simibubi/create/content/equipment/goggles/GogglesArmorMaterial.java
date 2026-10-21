package com.simibubi.create.content.equipment.goggles;

import java.util.Map;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;

/**
 * 工程师护目镜的护甲材质。
 *
 * <p><b>为什么要单独一个类</b>：护目镜的物品注册发生在 {@code AllItems} 的静态初始化里，
 * 如果这里直接用 {@code AllArmorMaterials.GOGGLES}，就会形成类初始化循环：
 * <pre>
 * AllItems(静态初始化) → GOGGLES.register() → AllArmorMaterials(类初始化)
 *   → AllSoundEvents(类初始化) → AllItems.SUPER_GLUE  ← 此刻还是 null ⇒ NPE
 * </pre>
 * （{@code SUPER_GLUE} 声明在 {@code GOGGLES} 之后，所以那一瞬间拿不到。）
 *
 * <p>本类只依赖原版 {@code SoundEvents} / {@code ItemTags}，不碰
 * {@code AllSoundEvents}、不碰 {@code AllItems}，因此可以安全地在注册期使用。
 */
public class GogglesArmorMaterial {

	public static final ArmorMaterial GOGGLES = new ArmorMaterial(
		/* durability */ 0,
		Map.of(ArmorType.BOOTS, 0, ArmorType.LEGGINGS, 0, ArmorType.CHESTPLATE, 0, ArmorType.HELMET, 0,
			ArmorType.BODY, 0),
		// 26.3 的 Item.Properties#humanoidArmor 会走 Enchantable，
		// 而 Enchantable 强制要求附魔值 **为正**（0 会抛
		// "Enchantment value must be positive, but was 0"）⇒ 这里用最小值 1。
		/* enchantmentValue */ 1,
		SoundEvents.ARMOR_EQUIP_LEATHER,
		0.0F,
		0.0F,
		ItemTags.REPAIRS_LEATHER_ARMOR,
		ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath("create", "goggles")));

	private GogglesArmorMaterial() {}
}
