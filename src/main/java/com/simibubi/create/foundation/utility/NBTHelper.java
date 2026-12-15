package com.simibubi.create.foundation.utility;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Create's NBT helpers.
 *
 * <p>Several helpers that lived on catnip's {@code NBTHelper} were dropped alongside the move to codecs, but Create
 * still calls them from well over a hundred places. Rather than rewrite every call site — which risks changing the
 * on-disk format of existing worlds — the removed helpers are restored here on top of the codec API.
 *
 * <p>Subclassing catnip's helper keeps the surviving methods ({@code readBlockPos}, {@code writeCompoundList},
 * {@code getINBT}, …) reachable through this name, so a file only needs one import either way.
 */
public class NBTHelper extends net.createmod.catnip.api.nbt.NBTHelper {
	/** Stores an enum constant by its lower-cased name, which is the format older Create saves used. */
	public static <T extends Enum<T>> void writeEnum(CompoundTag nbt, String key, T value) {
		nbt.putString(key, value.name()
			.toLowerCase(Locale.ROOT));
	}

	/**
	 * Reads an enum constant by name, falling back to the first constant when the tag is absent or unknown.
	 *
	 * <p>The comparison is case-insensitive so that both the lower-cased names written by {@link #writeEnum} and the
	 * upper-cased names written by some older call sites keep loading.
	 */
	public static <T extends Enum<T>> T readEnum(CompoundTag nbt, String key, Class<T> enumClass) {
		String name = nbt.getStringOr(key, "");
		T[] constants = enumClass.getEnumConstants();
		for (T constant : constants) {
			if (constant.name()
				.equalsIgnoreCase(name))
				return constant;
		}
		return constants.length == 0 ? null : constants[0];
	}

	public static <T extends Enum<T>> void writeEnum(net.minecraft.world.level.storage.ValueOutput nbt, String key, T value) {
		nbt.putString(key, value.name()
			.toLowerCase(Locale.ROOT));
	}

	public static <T extends Enum<T>> T readEnum(net.minecraft.world.level.storage.ValueInput nbt, String key,
		Class<T> enumClass) {
		String name = nbt.getStringOr(key, "");
		T[] constants = enumClass.getEnumConstants();
		for (T constant : constants) {
			if (constant.name()
				.equalsIgnoreCase(name))
				return constant;
		}
		return constants.length == 0 ? null : constants[0];
	}

	public static void writeResourceLocation(CompoundTag nbt, String key, Identifier location) {
		nbt.putString(key, location.toString());
	}

	public static Identifier readResourceLocation(CompoundTag nbt, String key) {
		return Identifier.parse(nbt.getStringOr(key, ""));
	}

	/**
	 * Serialises a list of stacks, keeping one entry per element so that index-based access survives a round trip.
	 */
	public static ListTag writeItemList(Iterable<ItemStack> stacks, HolderLookup.Provider registries) {
		DynamicOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
		ListTag list = new ListTag();
		for (ItemStack stack : stacks)
			list.add(ItemStack.OPTIONAL_CODEC.encodeStart(ops, stack)
				.getOrThrow());
		return list;
	}

	public static List<ItemStack> readItemList(ListTag list, HolderLookup.Provider registries) {
		DynamicOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
		List<ItemStack> stacks = new ArrayList<>(list.size());
		for (Tag tag : list)
			stacks.add(ItemStack.OPTIONAL_CODEC.parse(ops, tag)
				.result()
				.orElse(ItemStack.EMPTY));
		return stacks;
	}

	/**
	 * Serialises a text component to the JSON string form that is stored in NBT, replacing the removed
	 * {@code Component.Serializer#toJson}.
	 */
	public static String componentToJson(Component component, HolderLookup.Provider registries) {
		DynamicOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
		return ComponentSerialization.CODEC.encodeStart(ops, component)
			.getOrThrow()
			.toString();
	}

	/** Counterpart of {@link #componentToJson}; malformed input yields an empty literal instead of throwing. */
	public static Component componentFromJson(String json, HolderLookup.Provider registries) {
		DynamicOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
		try {
			return ComponentSerialization.CODEC.parse(ops, JsonParser.parseString(json))
				.result()
				.orElse(Component.empty());
		} catch (Exception e) {
			return Component.empty();
		}
	}

	/** 单个物品栈写入 NBT，替代被移除的 {@code ItemStack#saveOptional}。 */
	public static CompoundTag writeStack(HolderLookup.Provider registries, ItemStack stack) {
		DynamicOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
		return (CompoundTag) ItemStack.OPTIONAL_CODEC.encodeStart(ops, stack)
			.getOrThrow();
	}

	/** 单个物品栈读取，替代被移除的 {@code ItemStack#parseOptional}。 */
	public static ItemStack readStack(HolderLookup.Provider registries, Tag tag) {
		DynamicOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
		return ItemStack.OPTIONAL_CODEC.parse(ops, tag)
			.result()
			.orElse(ItemStack.EMPTY);
	}

	/** 单个流体栈写入 NBT，替代被移除的 {@code FluidStack#saveOptional}。 */
	public static CompoundTag writeFluidStack(HolderLookup.Provider registries, FluidStack stack) {
		DynamicOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
		return (CompoundTag) FluidStack.OPTIONAL_CODEC.encodeStart(ops, stack)
			.getOrThrow();
	}

	/** 单个流体栈读取，替代被移除的 {@code FluidStack#parseOptional}。 */
	public static FluidStack readFluidStack(HolderLookup.Provider registries, Tag tag) {
		DynamicOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
		// 旧 ponder schematic（1.21.1 及更早）的 FluidStack 用 {FluidName: "...", Amount: n} 存，
		// 26.3 的 FluidStack.OPTIONAL_CODEC 读 {id: "...", Amount: n} — 没有 FluidName 键，
		// 读出来全是 EMPTY（表现：Ponder 里储罐的水/熔岩不渲染；巧克力没事是因为
		// 场景运行时 modifyBlockEntity 直接灌的，不走 NBT）。读前归一化。
		Tag toParse = tag;
		if (tag instanceof CompoundTag compound && compound.contains("FluidName") && !compound.contains("id"))
			toParse = normalizeLegacyFluidStack(compound);
		return FluidStack.OPTIONAL_CODEC.parse(ops, toParse)
			.result()
			.orElse(FluidStack.EMPTY);
	}

	/**
	 * 把旧格式的 {@code {FluidName: "minecraft:water", Amount: n}} 改写成
	 * {@code {id: "minecraft:water", Amount: n}}。{@code minecraft:empty}
	 * 返回空 tag（OPTIONAL_CODEC 解析为 EMPTY）。
	 */
	public static CompoundTag normalizeLegacyFluidStack(CompoundTag legacy) {
		CompoundTag fixed = legacy.copy();
		String fluidName = fixed.getString("FluidName")
			.orElse("");
		fixed.remove("FluidName");
		if (fluidName.isEmpty() || fluidName.equals("minecraft:empty"))
			return new CompoundTag();
		fixed.putString("id", fluidName);
		// 1.21.1 的 FluidStack NBT 用 "Amount"，26.3 的 codec 读小写 "amount" ——
		// 不改写的话 amount 解析为 0，整个栈被判为空（表现：烘焙进场景的流体全部消失）。
		if (fixed.contains("Amount")) {
			fixed.put("amount", fixed.get("Amount"));
			fixed.remove("Amount");
		}
		return fixed;
	}
}
