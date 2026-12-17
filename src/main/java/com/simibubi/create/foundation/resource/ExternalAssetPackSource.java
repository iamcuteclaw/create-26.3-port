package com.simibubi.create.foundation.resource;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.simibubi.create.Create;
import com.simibubi.create.foundation.utility.CreatePaths;

import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.metadata.pack.PackFormat;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.util.InclusiveRange;

import net.neoforged.neoforge.event.AddPackFindersEvent;

public final class ExternalAssetPackSource {
	private static final Pattern JAR_NAME = Pattern.compile(
		"^create-1\\.21\\.1.*neoforge.*\\.(jar|jar\\.disabled|zip)$",
		Pattern.CASE_INSENSITIVE
	);
	private static final String CONFIG_FILE_NAME = "create-external-assets.txt";
	private static final MetadataSectionType<PackMetadataSection> METADATA_TYPE =
		PackMetadataSection.forPackType(PackType.CLIENT_RESOURCES);

	private ExternalAssetPackSource() {}

	public static void register(AddPackFindersEvent event) {
		if (event.getPackType() != PackType.CLIENT_RESOURCES)
			return;

		Path assetJar = findAssetJar();
		if (assetJar == null) {
			Create.LOGGER.warn(
				"No create-1.21.1-neoforge asset jar found. Put it in {}, {}, or {} and restart.",
				CreatePaths.MODS_DIR.resolve("create-assets"),
				CreatePaths.GAME_DIR.resolve("resourcepacks"),
				CreatePaths.CONFIG_DIR.resolve(CONFIG_FILE_NAME)
			);
			return;
		}

		Pack pack = Pack.readMetaAndCreate(
			new PackLocationInfo("create_external_assets", Component.literal("Create 1.21.1 Assets"),
				PackSource.BUILT_IN, java.util.Optional.empty()),
			new ExternalJarResourcesSupplier(assetJar),
			event.getPackType(),
			new PackSelectionConfig(true, Pack.Position.TOP, false)
		);

		if (pack == null)
			return;
		Create.LOGGER.info("Using external Create asset jar: {}", assetJar);
		event.addRepositorySource(consumer -> consumer.accept(pack));
	}

	private static Path findAssetJar() {
		Path configured = readConfiguredPath();
		if (configured != null && Files.isRegularFile(configured))
			return configured;

		List<Path> directories = new ArrayList<>();
		directories.add(CreatePaths.MODS_DIR.resolve("create-assets"));
		directories.add(CreatePaths.GAME_DIR.resolve("resourcepacks"));
		directories.add(CreatePaths.MODS_DIR);

		for (Path directory : directories) {
			Path match = findJarInDirectory(directory);
			if (match != null)
				return match;
		}
		return null;
	}

	private static Path readConfiguredPath() {
		Path configFile = CreatePaths.CONFIG_DIR.resolve(CONFIG_FILE_NAME);
		if (!Files.isRegularFile(configFile))
			return null;
		try {
			for (String line : Files.readAllLines(configFile)) {
				String trimmed = line.strip();
				if (!trimmed.isEmpty() && !trimmed.startsWith("#"))
					return CreatePaths.GAME_DIR.resolve(trimmed).normalize();
			}
		} catch (IOException ignored) {
		}
		return null;
	}

	private static Path findJarInDirectory(Path directory) {
		if (!Files.isDirectory(directory))
			return null;
		try (DirectoryStream<Path> files = Files.newDirectoryStream(directory)) {
			Path disabled = null;
			Path archive = null;
			for (Path file : files) {
				if (!JAR_NAME.matcher(file.getFileName().toString()).matches())
					continue;
				String fileName = file.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
				if (fileName.endsWith(".jar.disabled"))
					disabled = file;
				else if (fileName.endsWith(".zip") && archive == null)
					archive = file;
				else if (fileName.endsWith(".jar"))
					return file;
			}
			if (disabled != null)
				return disabled;
			return archive;
		} catch (IOException ignored) {
			return null;
		}
	}

	private record ExternalJarResourcesSupplier(Path jar) implements Pack.ResourcesSupplier {
		@Override
		public PackMetadataResources openMetadata(PackLocationInfo location) {
			return new Metadata(location);
		}

		@Override
		public Stream<PackResources> openResources(PackLocationInfo location, Pack.Metadata metadata) {
			var zipAccess = new FilePackResources.SharedZipFileAccess(jar.toFile());
			return Stream.of(new FilePackResources(location, zipAccess, ""));
		}
	}

	private record Metadata(PackLocationInfo location) implements PackMetadataResources {
		@Override
		public <T> T getMetadataSection(MetadataSectionType<T> type) {
			if (type == METADATA_TYPE) {
				PackFormat format = SharedConstants.getCurrentVersion().packVersion(PackType.CLIENT_RESOURCES);
				@SuppressWarnings("unchecked")
				T metadata = (T) new PackMetadataSection(
					Component.literal("Create 1.21.1 assets"), new InclusiveRange<>(format));
				return metadata;
			}
			return null;
		}

		@Override
		public net.minecraft.server.packs.resources.IoSupplier<java.io.InputStream> getRootResource(String... path) {
			return null;
		}

		@Override
		public void close() {}
	}
}
