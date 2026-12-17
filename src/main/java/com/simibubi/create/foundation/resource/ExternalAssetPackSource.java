package com.simibubi.create.foundation.resource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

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
	private static final Map<String, String> RESOURCE_ALIASES = Map.ofEntries(
		Map.entry("textures/block/goggles_model.png", "textures/item/goggles_model.png"),
		Map.entry("textures/block/package/cardboard.png", "textures/item/package/cardboard.png"),
		Map.entry("textures/block/package/cardboard_particle.png", "textures/item/package/cardboard_particle.png"),
		Map.entry("textures/block/package/rare_creeper.png", "textures/item/package/rare_creeper.png"),
		Map.entry("textures/block/package/rare_darcy.png", "textures/item/package/rare_darcy.png"),
		Map.entry("textures/block/package/rare_evan.png", "textures/item/package/rare_evan.png"),
		Map.entry("textures/block/package/rare_jinx.png", "textures/item/package/rare_jinx.png"),
		Map.entry("textures/block/package/rare_kryppers.png", "textures/item/package/rare_kryppers.png"),
		Map.entry("textures/block/package/rare_simi.png", "textures/item/package/rare_simi.png"),
		Map.entry("textures/block/package/rare_starlotte.png", "textures/item/package/rare_starlotte.png"),
		Map.entry("textures/block/package/rare_thunder.png", "textures/item/package/rare_thunder.png"),
		Map.entry("textures/block/package/rare_up.png", "textures/item/package/rare_up.png"),
		Map.entry("textures/block/package/rare_vector.png", "textures/item/package/rare_vector.png"),
		Map.entry("textures/item/mechanical_press_pole.png", "textures/block/mechanical_press_pole.png"),
		Map.entry("textures/item/redstone_antenna.png", "textures/block/redstone_antenna.png"),
		Map.entry("textures/item/redstone_antenna_powered.png", "textures/block/redstone_antenna_powered.png")
	);
	private static final Map<String, String> ITEM_TEXTURE_ALIASES = Map.of(
		"create:block/mechanical_press_pole", "create:item/mechanical_press_pole",
		"create:block/redstone_antenna", "create:item/redstone_antenna",
		"create:block/redstone_antenna_powered", "create:item/redstone_antenna_powered"
	);
	private static final Map<String, String> MODEL_TEXTURE_ALIASES = Map.of(
		"create:item/goggles_model", "create:block/goggles_model"
	);
	private static final Map<String, String> GENERATED_JSON = Map.ofEntries(
		Map.entry("models/block/empty.json", "{\"parent\":\"minecraft:block/block\",\"textures\":{\"particle\":\"create:block/valve_handle/valve_handle_copper\"},\"elements\":[]}"),
		Map.entry("models/block/turntable/top.json", "{\"parent\":\"create:block/turntable\"}"),
		Map.entry("models/item/extendo_grip/hand.json", "{\"parent\":\"create:block/deployer/hand_punching\"}"),
		Map.entry("models/item/extendo_grip/hand_holding.json", "{\"parent\":\"create:block/deployer/hand_holding\"}"),
		Map.entry("models/item/cardboard_helmet_resin_trim.json", "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"create:item/cardboard_helmet\",\"layer1\":\"create:trims/items/card_helmet_trim_resin\"}}"),
		Map.entry("models/item/cardboard_chestplate_resin_trim.json", "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"create:item/cardboard_chestplate\",\"layer1\":\"create:trims/items/card_chestplate_trim_resin\"}}"),
		Map.entry("models/item/cardboard_leggings_resin_trim.json", "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"create:item/cardboard_leggings\",\"layer1\":\"create:trims/items/card_leggings_trim_resin\"}}"),
		Map.entry("models/item/cardboard_boots_resin_trim.json", "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"create:item/cardboard_boots\",\"layer1\":\"create:trims/items/card_boots_trim_resin\"}}"),
		Map.entry("models/item/symmetry/plane_preview_0.json", "{\"parent\":\"create:block/symmetry_effect/plane\",\"display\":{\"gui\":{\"rotation\":[30,225,0],\"scale\":[0.8,0.8,0.8]}}}"),
		Map.entry("models/item/symmetry/plane_preview_1.json", "{\"parent\":\"create:block/symmetry_effect/plane\",\"display\":{\"gui\":{\"rotation\":[30,135,0],\"scale\":[0.8,0.8,0.8]}}}"),
		Map.entry("models/item/symmetry/crossplane_preview_0.json", "{\"parent\":\"create:block/symmetry_effect/crossplane\",\"display\":{\"gui\":{\"rotation\":[30,225,0],\"scale\":[0.8,0.8,0.8]}}}"),
		Map.entry("models/item/symmetry/crossplane_preview_1.json", "{\"parent\":\"create:block/symmetry_effect/crossplane\",\"display\":{\"gui\":{\"rotation\":[30,135,0],\"scale\":[0.8,0.8,0.8]}}}"),
		Map.entry("models/item/symmetry/tripleplane_preview_0.json", "{\"parent\":\"create:block/symmetry_effect/tripleplane\",\"display\":{\"gui\":{\"rotation\":[30,225,0],\"scale\":[0.8,0.8,0.8]}}}")
	);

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
			new PackSelectionConfig(true, Pack.Position.BOTTOM, false)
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
			return Stream.of(new AdaptedResources(new FilePackResources(location, zipAccess, "")));
		}
	}

	private static final class AdaptedResources implements PackResources {
		private final PackResources delegate;

		private AdaptedResources(PackResources delegate) {
			this.delegate = delegate;
		}

		@Override
		public net.minecraft.server.packs.resources.IoSupplier<InputStream> getRootResource(String... path) {
			return delegate.getRootResource(path);
		}

		@Override
		public net.minecraft.server.packs.resources.IoSupplier<InputStream> getResource(PackType type,
			net.minecraft.resources.Identifier location) {
			var source = delegate.getResource(type, location);
			if (type != PackType.CLIENT_RESOURCES)
				return source;

			if (!location.getNamespace().equals("create"))
				return adapt(location, source);

			if (source == null) {
				var alias = RESOURCE_ALIASES.get(location.getPath());
				if (alias != null)
					source = delegate.getResource(type,
						net.minecraft.resources.Identifier.fromNamespaceAndPath("create", alias));
			}

			if (source == null && location.getPath().startsWith("textures/block/package/")) {
				String itemPath = "textures/item/package/" + location.getPath().substring("textures/block/package/".length());
				source = delegate.getResource(type,
					net.minecraft.resources.Identifier.fromNamespaceAndPath("create", itemPath));
			}

			if (source == null) {
				String generated = GENERATED_JSON.get(location.getPath());
				if (generated != null)
					source = () -> new ByteArrayInputStream(generated.getBytes(StandardCharsets.UTF_8));
			}

			if (source == null && location.getPath().startsWith("items/")
				&& location.getPath().endsWith(".json")) {
				String modelPath = location.getPath()
					.substring("items/".length(), location.getPath().length() - ".json".length());
				source = delegate.getResource(type,
					net.minecraft.resources.Identifier.fromNamespaceAndPath("create", "models/item/" + modelPath + ".json"));
				if (source != null) {
					String modelId = "create:item/" + modelPath;
					String json = "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"" + modelId + "\"}}";
					return () -> new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
				}
			}

			return adapt(location, source);
		}

		@Override
		public void listResources(PackType type, String namespace, String path,
			PackResources.ResourceOutput output) {
			delegate.listResources(type, namespace, path, (location, source) -> output.accept(location, adapt(location, source)));
			if (type != PackType.CLIENT_RESOURCES || !namespace.equals("create"))
				return;

			delegate.listResources(type, namespace, "models/item", (location, source) -> {
				String modelPrefix = "models/item/";
				if (!location.getPath().startsWith(modelPrefix) || !location.getPath().endsWith(".json"))
					return;
				String modelPath = location.getPath()
					.substring(modelPrefix.length(), location.getPath().length() - ".json".length());
				var itemLocation = net.minecraft.resources.Identifier.fromNamespaceAndPath("create",
					"items/" + modelPath + ".json");
				if (isUnder(itemLocation.getPath(), path))
					output.accept(itemLocation, () -> new ByteArrayInputStream(
						("{\"model\":{\"type\":\"minecraft:model\",\"model\":\"create:item/" + modelPath + "\"}}")
							.getBytes(StandardCharsets.UTF_8)));
			});

			RESOURCE_ALIASES.forEach((alias, original) -> {
				if (!isUnder(alias, path))
					return;
				var source = delegate.getResource(type,
					net.minecraft.resources.Identifier.fromNamespaceAndPath("create", original));
				if (source != null)
					output.accept(net.minecraft.resources.Identifier.fromNamespaceAndPath("create", alias), source);
			});

			delegate.listResources(type, namespace, "textures/item/package", (location, source) -> {
				if (!location.getPath().startsWith("textures/item/package/"))
					return;
				var alias = net.minecraft.resources.Identifier.fromNamespaceAndPath("create",
					"textures/block/package/" + location.getPath().substring("textures/item/package/".length()));
				if (isUnder(alias.getPath(), path))
					output.accept(alias, source);
			});

			GENERATED_JSON.forEach((resource, json) -> {
				if (isUnder(resource, path))
					output.accept(net.minecraft.resources.Identifier.fromNamespaceAndPath("create", resource),
						() -> new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
			});
		}

		@Override
		public Set<String> getNamespaces(PackType type) {
			return delegate.getNamespaces(type);
		}

		@Override
		public <T> T getMetadataSection(MetadataSectionType<T> type) throws IOException {
			return delegate.getMetadataSection(type);
		}

		@Override
		public PackLocationInfo location() {
			return delegate.location();
		}

		@Override
		public String packId() {
			return delegate.packId();
		}

		@Override
		public void close() {
			delegate.close();
		}

		private static boolean isUnder(String resource, String path) {
			return path.isEmpty() || resource.equals(path)
				|| resource.startsWith(path.endsWith("/") ? path : path + "/");
		}

		private static net.minecraft.server.packs.resources.IoSupplier<InputStream> adapt(
			net.minecraft.resources.Identifier location,
			net.minecraft.server.packs.resources.IoSupplier<InputStream> source) {
			if (source == null)
				return null;

			if (location.getNamespace().equals("minecraft") && location.getPath().equals("atlases/blocks.json")) {
				return () -> {
					try (InputStream stream = source.get()) {
						var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
						var sources = json.getAsJsonObject().getAsJsonArray("sources");
						var fixed = new JsonArray();
						for (var entry : sources) {
							if (entry.getAsJsonObject().get("type").getAsString().endsWith(":directory")) {
								var sourcePath = entry.getAsJsonObject().get("source").getAsString();
								if (sourcePath.equals("block"))
									continue;
							}
							fixed.add(entry);
						}
						var result = new JsonObject();
						result.add("sources", fixed);
						return new ByteArrayInputStream(Create.GSON.toJson(result).getBytes(StandardCharsets.UTF_8));
					}
				};
			}

			if (location.getNamespace().equals("create") && location.getPath().startsWith("lang/")
				&& location.getPath().endsWith(".json")) {
				return () -> {
					try (InputStream stream = source.get()) {
						var language = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
						var additions = new HashMap<String, JsonElement>();
						for (var entry : language.entrySet()) {
							if (entry.getKey().startsWith("block.create.")) {
								String itemKey = "item.create." + entry.getKey().substring("block.create.".length());
								if (!language.has(itemKey))
									additions.put(itemKey, entry.getValue().deepCopy());
							}
						}
						additions.forEach(language::add);
						return new ByteArrayInputStream(Create.GSON.toJson(language).getBytes(StandardCharsets.UTF_8));
					}
				};
			}

			if (location.getNamespace().equals("create") && location.getPath().startsWith("models/")
				&& location.getPath().endsWith(".json")) {
				return () -> {
					try (InputStream stream = source.get()) {
						var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
						adaptModel(json, location.getPath());
						return new ByteArrayInputStream(Create.GSON.toJson(json).getBytes(StandardCharsets.UTF_8));
					}
				};
			}

			return source;
		}

		private static void adaptModel(JsonElement element, String path) {
			if (!element.isJsonObject())
				return;
			var model = element.getAsJsonObject();
			if (!model.has("textures")) {
				var textures = new JsonObject();
				textures.addProperty("particle", "create:block/package/cardboard");
				model.add("textures", textures);
			}
			var textures = model.getAsJsonObject("textures");
			for (var entry : new java.util.HashSet<>(textures.entrySet())) {
				if (!entry.getValue().isJsonPrimitive())
					continue;
				String texture = entry.getValue().getAsString();
				String replacement = MODEL_TEXTURE_ALIASES.get(texture);
				if (replacement == null && texture.startsWith("create:item/package/"))
					replacement = "create:block/package/" + texture.substring("create:item/package/".length());
				if (replacement == null)
					replacement = ITEM_TEXTURE_ALIASES.get(texture);
				if (replacement != null)
					entry.setValue(new JsonPrimitive(replacement));
			}
			if (!textures.has("particle") && !textures.isEmpty()) {
				String first = textures.entrySet().iterator().next().getKey();
				textures.addProperty("particle", "#" + first);
			}
			if (path.equals("models/item/cardboard_sword/item_in_hand.json")) {
				model.add("display", JsonParser.parseString("{\"thirdperson_righthand\":{\"rotation\":[0,90,-35],\"translation\":[0,1.25,-3.5],\"scale\":[0.85,0.85,0.85]},\"thirdperson_lefthand\":{\"rotation\":[0,-90,35],\"translation\":[0,1.25,-3.5],\"scale\":[0.85,0.85,0.85]},\"firstperson_righthand\":{\"rotation\":[0,-90,25],\"translation\":[1.13,3.2,1.13],\"scale\":[0.68,0.68,0.68]},\"firstperson_lefthand\":{\"rotation\":[0,90,-25],\"translation\":[1.13,3.2,1.13],\"scale\":[0.68,0.68,0.68]},\"ground\":{\"translation\":[0,2,0],\"scale\":[0.5,0.5,0.5]},\"gui\":{\"rotation\":[15,-25,-5],\"translation\":[2,3,0],\"scale\":[0.65,0.65,0.65]},\"fixed\":{\"rotation\":[0,180,0],\"translation\":[0,0,0],\"scale\":[1,1,1]}}"));
			}
			normalizeUvs(model);
		}

		private static void normalizeUvs(JsonElement element) {
			if (element.isJsonArray()) {
				for (var child : element.getAsJsonArray())
					normalizeUvs(child);
				return;
			}
			if (!element.isJsonObject())
				return;
			var object = element.getAsJsonObject();
			for (var entry : new java.util.HashSet<>(object.entrySet())) {
				if (entry.getKey().equals("uv") && entry.getValue().isJsonArray()
					&& entry.getValue().getAsJsonArray().size() == 4) {
					var uv = entry.getValue().getAsJsonArray();
					double x1 = uv.get(0).getAsDouble();
					double y1 = uv.get(1).getAsDouble();
					double x2 = uv.get(2).getAsDouble();
					double y2 = uv.get(3).getAsDouble();
					double dx = Math.max(0.0, Math.max(x1, x2) - 16.0) + Math.min(0.0, Math.min(x1, x2));
					double dy = Math.max(0.0, Math.max(y1, y2) - 16.0) + Math.min(0.0, Math.min(y1, y2));
					var fixed = new JsonArray();
					fixed.add(x1 - dx);
					fixed.add(y1 - dy);
					fixed.add(x2 - dx);
					fixed.add(y2 - dy);
					entry.setValue(fixed);
					continue;
				}
				normalizeUvs(entry.getValue());
			}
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
