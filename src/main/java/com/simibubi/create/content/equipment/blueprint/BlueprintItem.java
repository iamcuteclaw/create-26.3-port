package com.simibubi.create.content.equipment.blueprint;

import com.simibubi.create.foundation.recipe.RecipeCompat;
import com.simibubi.create.foundation.transfer.ItemStackHandler;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.logistics.filter.AttributeFilterWhitelistMode;
import com.simibubi.create.content.logistics.item.filter.attribute.ItemAttribute;
import com.simibubi.create.content.logistics.item.filter.attribute.ItemAttribute.ItemAttributeEntry;
import com.simibubi.create.content.logistics.item.filter.attribute.attributes.InTagAttribute;
import com.simibubi.create.foundation.item.ItemHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

import com.simibubi.create.foundation.transfer.IItemHandler;

public class BlueprintItem extends Item {

	public BlueprintItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Direction face = ctx.getClickedFace();
		Player player = ctx.getPlayer();
		ItemStack stack = ctx.getItemInHand();
		BlockPos pos = ctx.getClickedPos()
			.relative(face);

		if (player != null && !player.mayUseItemAt(pos, face, stack))
			return InteractionResult.FAIL;

		Level world = ctx.getLevel();
		BlueprintEntity hangingentity = new BlueprintEntity(world, pos, face, face.getAxis()
			.isHorizontal() ? Direction.DOWN : ctx.getHorizontalDirection());
		TypedEntityData<?> customData = stack.get(DataComponents.ENTITY_DATA);

		// mc26.3: an earlier edit dropped the braces here, which made the return unconditional and
		// everything below it unreachable. The data is only loaded, spawning happens further down.
		if (customData != null) {
			customData.loadInto(hangingentity);
		}
		if (!world.isClientSide()) {
			hangingentity.playPlacementSound();
			world.addFreshEntity(hangingentity);
		}

		stack.shrink(1);
		return (world.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER);
	}

	public static void assignCompleteRecipe(Level level, ItemStackHandler inv, Recipe<?> recipe) {
		// mc26.3: Ingredient.EMPTY was removed together with empty ingredients.
		List<Ingredient> ingredients = new ArrayList<>(RecipeCompat.ingredients(recipe));
		for (int idx = 0; idx < RecipeCompat.ingredients(recipe).size(); idx++) {
			ingredients.set(idx, RecipeCompat.ingredients(recipe).get(idx));
		}

		for (int i = 0; i < 9; i++)
			inv.setStackInSlot(i, ItemStack.EMPTY);
		inv.setStackInSlot(9, RecipeCompat.result(recipe));

		if (recipe instanceof ShapedRecipe shapedRecipe) {
			for (int row = 0; row < shapedRecipe.getHeight(); row++)
				for (int col = 0; col < shapedRecipe.getWidth(); col++)
					inv.setStackInSlot(row * 3 + col,
						convertIngredientToFilter(ingredients.get(row * shapedRecipe.getWidth() + col)));
		} else {
			for (int i = 0; i < ingredients.size(); i++)
				inv.setStackInSlot(i, convertIngredientToFilter(ingredients.get(i)));
		}
	}

	private static ItemStack convertIngredientToFilter(Ingredient ingredient) {
		// NeoForge 自定义/复合成分（CompoundIngredient 等）：展开成物品列表
		if (ingredient.isCustom())
			return filterOf(RecipeCompat.stacks(ingredient), true);

		// 26.3 的 Ingredient 只剩 HolderSet<Item>：标签直接做属性过滤，具体物品逐项写入过滤列表
		Optional<TagKey<Item>> tag = ingredient.getValues()
			.unwrapKey();
		if (tag.isPresent())
			return attributeFilter(tag.get());

		List<ItemStack> stacks = ingredient.getValues()
			.stream()
			.map(holder -> new ItemStack(holder.value()))
			.toList();
		if (stacks.isEmpty() || stacks.size() > 18)
			return ItemStack.EMPTY;
		if (stacks.size() == 1)
			return stacks.get(0);
		return filterOf(stacks.toArray(ItemStack[]::new), false);
	}

	private static ItemStack attributeFilter(TagKey<Item> tag) {
		ItemStack filterItem = AllItems.ATTRIBUTE_FILTER.asStack();
		filterItem.set(AllDataComponents.ATTRIBUTE_FILTER_WHITELIST_MODE, AttributeFilterWhitelistMode.WHITELIST_DISJ);
		ItemAttribute at = new InTagAttribute(tag);
		filterItem.set(AllDataComponents.ATTRIBUTE_FILTER_MATCHED_ATTRIBUTES,
			List.of(new ItemAttribute.ItemAttributeEntry(at, false)));
		return filterItem;
	}

	private static ItemStack filterOf(ItemStack[] stacks, boolean respectNbt) {
		if (stacks.length == 0 || stacks.length > 18)
			return ItemStack.EMPTY;
		ItemStack result = AllItems.FILTER.asStack();
		ItemStackHandler filterItems = AllItems.FILTER.get()
			.getFilterItemHandler(result);
		for (int i = 0; i < stacks.length; i++)
			filterItems.setStackInSlot(i, stacks[i]);
		result.set(AllDataComponents.FILTER_ITEMS, ItemHelper.containerContentsFromHandler(filterItems));
		if (respectNbt)
			result.set(AllDataComponents.FILTER_ITEMS_RESPECT_NBT, true);
		return result;
	}

}
