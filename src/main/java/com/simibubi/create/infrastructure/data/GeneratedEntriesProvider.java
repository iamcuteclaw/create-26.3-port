package com.simibubi.create.infrastructure.data;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import com.simibubi.create.AllDamageTypes;
import com.simibubi.create.AllEnchantments;
import com.simibubi.create.Create;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.content.equipment.potatoCannon.AllPotatoProjectileTypes;
import com.simibubi.create.infrastructure.worldgen.AllBiomeModifiers;
import com.simibubi.create.infrastructure.worldgen.AllConfiguredFeatures;
import com.simibubi.create.infrastructure.worldgen.AllPlacedFeatures;

import net.minecraft.core.Cloner;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.RegistryDataLoader;

import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.registries.DataPackRegistriesHooks;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/// 26.3 的 {@link DatapackBuiltinEntriesProvider} 构造器从四参改成五参：需要显式传入
/// {@code name} 与要序列化的 {@code registryData} 集合，并且不再接收
/// {@code CompletableFuture<HolderLookup.Provider>}，而是接收
/// {@code CompletableFuture<RegistrySetBuilder.PatchedRegistries>}。
/// 这里按原版 {@code RegistryPatchGenerator#createWorldLookup} 的写法，把 world 与 reloadable
/// 两套 registry 的 codec 都装进 cloner，再 {@code buildPatch} 出 patch。
public class GeneratedEntriesProvider extends DatapackBuiltinEntriesProvider {
	private static final RegistrySetBuilder BUILDER = new RegistrySetBuilder()
		.add(Registries.ENCHANTMENT, AllEnchantments::bootstrap)
		.add(Registries.DAMAGE_TYPE, AllDamageTypes::bootstrap)
		.add(Registries.FEATURE, AllConfiguredFeatures::bootstrap)
		.add(Registries.PLACED_FEATURE, AllPlacedFeatures::bootstrap)
		.add(NeoForgeRegistries.Keys.BIOME_MODIFIERS, AllBiomeModifiers::bootstrap)
		.add(CreateRegistries.POTATO_PROJECTILE_TYPE, AllPotatoProjectileTypes::bootstrap);

	private static final List<RegistryDataLoader.RegistryData<?>> REGISTRY_DATA = Stream.concat(
		DataPackRegistriesHooks.getWorldRegistriesWithDimensions(),
		DataPackRegistriesHooks.getReloadableRegistries().stream()
	).toList();

	public GeneratedEntriesProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, Create.ID, REGISTRY_DATA, buildPatchedRegistries(registries), Set.of(Create.ID));
	}

	private static CompletableFuture<RegistrySetBuilder.PatchedRegistries> buildPatchedRegistries(
		CompletableFuture<HolderLookup.Provider> parent) {
		return parent.thenApply(lookup -> {
			RegistryAccess.Frozen staticRegistries =
				RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
			Cloner.Factory cloner = new Cloner.Factory();
			DataPackRegistriesHooks.getWorldRegistriesWithDimensions()
				.forEach(registryData -> registryData.runWithArguments(cloner::addCodec));
			DataPackRegistriesHooks.getReloadableRegistries()
				.forEach(registryData -> registryData.runWithArguments(cloner::addCodec));
			return BUILDER.buildPatch(staticRegistries, lookup, cloner);
		});
	}

	@Override
	public String getName() {
		return "Create's Generated Registry Entries";
	}
}
