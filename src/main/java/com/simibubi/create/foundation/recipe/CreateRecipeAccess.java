package com.simibubi.create.foundation.recipe;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import com.mojang.serialization.Lifecycle;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * 26.3 起 {@code Level#getRecipeManager()} 被移除：服务端走 {@link ServerLevel#recipeAccess()}。
 * <p>
 * 客户端不再持有完整的 RecipeManager（vanilla 只同步 property sets），但 NeoForge 会通过
 * {@code neoforge:recipe_content} 载荷同步全量配方，并以 {@link net.neoforged.neoforge.client.event.RecipesReceivedEvent}
 * （携带 {@link RecipeMap}）公开。这里把同步来的配方装进一个临时 {@link MappedRegistry}，
 * 重建一个真正的客户端 {@link RecipeManager}，供 JEI 注册与客户端预测逻辑使用。
 * <p>
 * 注意：实例必须在类初始化阶段就能安全构建（不能让 {@code lookupOrThrow} 失败），否则一旦
 * {@code <clinit>} 抛错，后续所有访问都会以 {@code NoClassDefFoundError} 崩溃。
 */
public class CreateRecipeAccess {

	private static volatile RecipeManager clientManager = build(List.of());

	private static RecipeManager build(Collection<RecipeHolder<?>> recipes) {
		// 26.3: Registry already implements HolderLookup.RegistryLookup, so a MappedRegistry can
		// double as the "recipe registry" backing the RecipeManager's constructor.
		MappedRegistry<Recipe<?>> registry = new MappedRegistry<>(Registries.RECIPE, Lifecycle.stable());
		RegistrationInfo info = new RegistrationInfo(Optional.empty(), Lifecycle.stable());
		recipes.forEach(holder -> registry.register(holder.id(), holder.value(), info));
		return new RecipeManager(new HolderLookup.Provider() {
			@Override
			@SuppressWarnings("unchecked")
			public <T> Optional<HolderLookup.RegistryLookup<T>> lookup(ResourceKey<? extends Registry<? extends T>> key) {
				if (Registries.RECIPE.equals(key))
					return Optional.of((HolderLookup.RegistryLookup<T>) registry);
				return Optional.empty();
			}

			@Override
			public Stream<ResourceKey<? extends Registry<?>>> listRegistryKeys() {
				return Stream.of(Registries.RECIPE);
			}
		});
	}

	/** 客户端收到 {@code neoforge:recipe_content} 同步时重建配方表（见 ClientEvents 的监听）。 */
	public static void onClientRecipesReceived(RecipeMap map) {
		clientManager = build(map.values());
	}

	public static RecipeManager of(Level level) {
		if (level instanceof ServerLevel serverLevel)
			return serverLevel.recipeAccess();
		return clientManager;
	}

	/** 客户端视觉/预测用的入口，等价于 {@code of(Minecraft.getInstance().level)}。 */
	public static RecipeManager client() {
		return clientManager;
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
