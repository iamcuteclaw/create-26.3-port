package com.simibubi.create.foundation.mixin.accessor;

import net.minecraft.core.Holder;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(BlockLootSubProvider.class)
public interface BlockLootSubProviderAccessor {
	// mc26.3: hasSilkTouch() now returns Holder<LootItemCondition> instead of LootItemCondition.Builder.
	@Invoker("hasSilkTouch")
	Holder<LootItemCondition> create$hasSilkTouch();

	// mc26.3: the inverted condition is still exposed as a Builder; wrap it with
	// Holder.direct(builder.build()) at the call site (LootPool.Builder#when only takes a Holder).
	@Invoker("doesNotHaveSilkTouch")
	LootItemCondition.Builder create$doesNotHaveSilkTouch();
}
