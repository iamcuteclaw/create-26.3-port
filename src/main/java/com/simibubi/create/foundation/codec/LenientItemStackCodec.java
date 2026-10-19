package com.simibubi.create.foundation.codec;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 给「注册表加载期」用的宽松 {@link ItemStack} codec。
 * <p>
 * 26.3 的 {@link ItemStack#CODEC} 内部走 {@code Item.CODEC_WITH_BOUND_COMPONENTS}，
 * 会校验「物品组件已绑定」—— 但 datapack 在注册表加载期解析时，物品组件必然还没绑定，
 * 于是含 {@code ItemStack} 的 datapack 会报
 * {@code Item minecraft:xxx does not have components yet}，进而
 * {@code Failed to load registries due to errors}，世界进不去。
 * <p>
 * 这里用与 {@link ItemStack#MAP_CODEC} 相同的字段结构（id / count / components，
 * 默认值与可选性一致），只把 id 换成不带该校验的 {@link Item#CODEC}。
 */
public final class LenientItemStackCodec {

	private LenientItemStackCodec() {}

	public static final Codec<ItemStack> CODEC = Codec.lazyInitialized(
		() -> RecordCodecBuilder.<ItemStack>create(builder -> {
			var id = Item.CODEC.fieldOf("id").forGetter(ItemStack::typeHolder);
			var count = ExtraCodecs.optionalAlwaysPresentFieldOf(ExtraCodecs.intRange(1, 99), "count", 1)
				.forGetter(ItemStack::getCount);
			var components = DataComponentPatch.CODEC.optionalFieldOf("components", DataComponentPatch.EMPTY)
				.forGetter(ItemStack::getComponentsPatch);
			// 三字段用 Applicative#apply3（没有三参的 apply 重载）
			// ItemStack 构造器重载较多，方法引用无法确定签名，故显式列三参
			return builder.apply3(
				(Holder<Item> i, Integer c, DataComponentPatch p) -> new ItemStack(i, c, p),
				id, count, components);
			// RecordCodecBuilder#create 直接返回 Codec，不需要再 .codec()
		}));

	/** 对应 {@link ItemStack#OPTIONAL_CODEC}：字段缺失或为空 map 时得到空栈。 */
	public static final Codec<ItemStack> OPTIONAL_CODEC = ExtraCodecs.optionalEmptyMap(CODEC)
		.xmap(opt -> opt.orElse(ItemStack.EMPTY),
			stack -> stack.isEmpty() ? java.util.Optional.empty() : java.util.Optional.of(stack));
}
