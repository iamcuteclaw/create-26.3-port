package com.simibubi.create.foundation.mixin.accessor;

import com.simibubi.create.foundation.transfer.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import com.simibubi.create.foundation.transfer.IItemHandler;

@Mixin(ItemStackHandler.class)
public interface ItemStackHandlerAccessor {
	@Accessor("stacks")
	NonNullList<ItemStack> create$getStacks();
}
