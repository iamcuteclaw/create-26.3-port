package com.simibubi.create.foundation.recipe;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * 26.3 起 {@code Level#getRecipeManager()} 被移除：服务端走 {@link ServerLevel#recipeAccess()}，
 * 客户端拿不到真正的配方表（由服务端差分同步），这里用一个空 {@link RecipeManager} 兜底，
 * 以免客户端 UI / 预测逻辑出现 NPE。
 */
public class CreateRecipeAccess {

	private static final HolderLookup.Provider NO_REGISTRIES = new HolderLookup.Provider() {
		@Override
		public <T> Optional<HolderLookup.RegistryLookup<T>> lookup(ResourceKey<? extends Registry<? extends T>> key) {
			return Optional.empty();
		}

		@Override
		public Stream<ResourceKey<? extends Registry<?>>> listRegistryKeys() {
			return Stream.empty();
		}
	};

	private static final RecipeManager EMPTY = new RecipeManager(NO_REGISTRIES);

	public static RecipeManager of(Level level) {
		if (level instanceof ServerLevel serverLevel)
			return serverLevel.recipeAccess();
		return EMPTY;
	}

	/** 客户端视觉/预测用的入口，等价于 {@code of(Minecraft.getInstance().level)}。 */
	public static RecipeManager client() {
		if (Minecraft.getInstance() == null)
			return EMPTY;
		ClientLevel level = Minecraft.getInstance().level;
		return level == null ? EMPTY : of(level);
	}

	/**
	 * 26.3 的 {@link RecipeManager} 不再按 {@link net.minecraft.world.item.crafting.RecipeType}
	 * 建索引（{@code getAllRecipesFor} 已删除），这里用全量过滤等价实现。
	 */
	@SuppressWarnings("unchecked")
	public static <T extends Recipe<?>> List<RecipeHolder<T>> allRecipesFor(Level level, RecipeType<T> type) {
		return of(level).getRecipes()
			.stream()
			.filter(holder -> holder.value()
				.getType() == type)
			.map(holder -> (RecipeHolder<T>) holder)
			.toList();
	}
}
