package com.simibubi.create.foundation.pack;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.jetbrains.annotations.NotNull;

import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.Pack.Metadata;
import net.minecraft.server.packs.repository.Pack.ResourcesSupplier;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.RepositorySource;

// TODO - Move into catnip
public record DynamicPackSource(String packId, PackType packType, Pack.Position packPosition,
								PackResources packResources) implements RepositorySource {
	@Override
	public void loadPacks(@NotNull Consumer<Pack> onLoad) {
		PackLocationInfo locationInfo = new PackLocationInfo(packId, Component.literal(packId), PackSource.BUILT_IN, Optional.empty());
		PackSelectionConfig selectionConfig = new PackSelectionConfig(true, packPosition, true);
		// 26.3 split ResourcesSupplier into openMetadata(...) + openResources(...); a DynamicPack
		// serves as both its own metadata source and its own resource stream.
		ResourcesSupplier resourcesSupplier = new ResourcesSupplier() {
			@Override
			public @NotNull PackMetadataResources openMetadata(@NotNull PackLocationInfo location) {
				return packResources;
			}

			@Override
			public @NotNull Stream<PackResources> openResources(@NotNull PackLocationInfo location, @NotNull Metadata metadata) {
				return Stream.of(packResources);
			}
		};
		onLoad.accept(Pack.readMetaAndCreate(locationInfo, resourcesSupplier, packType, selectionConfig));
	}
}
