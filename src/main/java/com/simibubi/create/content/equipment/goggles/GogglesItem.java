package com.simibubi.create.content.equipment.goggles;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import com.simibubi.create.AllItems;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

public class GogglesItem extends Item {
	private static final List<Predicate<Player>> IS_WEARING_PREDICATES = new ArrayList<>();

	static {
		addIsWearingPredicate(player -> AllItems.GOGGLES.isIn(player.getItemBySlot(EquipmentSlot.HEAD)));
	}

	public GogglesItem(Properties properties) {
		// ⚠️ 这里**不能**再调 properties.equippable(EquipmentSlot.HEAD)：
		// 26.3 里 `equippable(slot)` 与 `humanoidArmor(material, type)` 写的是**同一个**
		// 组件 `DataComponents.EQUIPPABLE`：
		//   equippable(slot)  → Equippable.builder(slot).build()               （没有 asset！）
		//   humanoidArmor(..) → Equippable.builder(slot).setAsset(...).setEquipSound(...)
		// 而 properties 是**先**构造好、再传进构造函数的 ⇒ 构造函数里再写一次
		// equippable(HEAD) 会把带 asset 的组件**覆盖掉** ⇒ 装备资源丢失，
		// 护目镜就退化成"头顶浮着一个物品图标"。
		// 槽位由 ArmorType.HELMET 决定（HEAD），这里什么都不用加。
		super(properties);
	}

	public static boolean isWearingGoggles(Player player) {
		for (Predicate<Player> predicate : IS_WEARING_PREDICATES) {
			if (predicate.test(player)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Use this method to add custom entry points to the goggles overlay, e.g. custom
	 * armor, handheld alternatives, etc.
	 */
	public static synchronized void addIsWearingPredicate(Predicate<Player> predicate) {
		IS_WEARING_PREDICATES.add(predicate);
	}
}
