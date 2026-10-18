package com.simibubi.create.foundation.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.advancement.AllAdvancements;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;

@Mixin(SmithingMenu.class)
public class SmithingMenuMixin {
	@Inject(method = "onTake", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/ResultContainer;awardUsedRecipes(Lnet/minecraft/world/entity/player/Player;Ljava/util/List;)V"))
	private void create$awardAdvancementWhenTrimmingCardboardArmor(Player player, ItemStack stack, CallbackInfo ci) {
		if (AllItems.CARDBOARD_HELMET.isIn(stack) ||
			AllItems.CARDBOARD_CHESTPLATE.isIn(stack) ||
			AllItems.CARDBOARD_LEGGINGS.isIn(stack) ||
			AllItems.CARDBOARD_BOOTS.isIn(stack)) {
			AllAdvancements.CARDBOARD_ARMOR_TRIM.awardTo(player);
		}
	}

	// Only add enchantments to the backtank if it supports them.
	//
	// mc26.3: the recipe result used to be intercepted at SmithingRecipe#assemble, but that call now
	// happens inside createResult's lambda (and assemble takes only the input), so a reliable
	// injection point there is not available. The result slot is fixed up instead, right after
	// createResult() has written it.
	@Inject(method = "createResult", at = @At("TAIL"))
	private void create$preventUnbreakingOnBacktanks(CallbackInfo ci) {
		SmithingMenu self = (SmithingMenu) (Object) this;
		ItemStack result = self.getSlot(SmithingMenu.RESULT_SLOT)
			.getItem();
		if (result.isEmpty())
			return;
		if (!(AllItems.COPPER_BACKTANK.isIn(result) || AllItems.NETHERITE_BACKTANK.isIn(result)))
			return;

		ItemEnchantments.Mutable mutableEnchantments = new ItemEnchantments.Mutable(result.getTagEnchantments());
		mutableEnchantments.removeIf(enchant -> !result.supportsEnchantment(enchant));
		result.set(DataComponents.ENCHANTMENTS, mutableEnchantments.toImmutable());
	}
}
