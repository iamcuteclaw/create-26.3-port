package com.simibubi.create.foundation.data;

import java.util.function.Function;

import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;
import com.tterrag.registrate.providers.generators.RegistrateItemModelGenerator;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;

import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

public class AssetLookup {

	/**
	 * Custom block models packaged with other partials. Example:
	 * models/block/schematicannon/block.json <br>
	 * <br>
	 * Adding "powered", "vertical" will look for /block_powered_vertical.json
	 */
	public static MultiVariant partialBaseModel(DataGenContext<?, ?> ctx, RegistrateBlockModelGenerator prov,
		String... suffix) {
		String string = "/block";
		for (String suf : suffix)
			if (!suf.isEmpty())
				string += "_" + suf;
		return BlockStateGen.existing(prov, prov.modLoc("block/" + ctx.getName() + string));
	}

	/**
	 * Custom block model from models/block/x.json
	 */
	public static MultiVariant standardModel(DataGenContext<?, ?> ctx, RegistrateBlockModelGenerator prov) {
		return BlockStateGen.existing(prov, prov.modLoc("block/" + ctx.getName()));
	}

	/**
	 * Generate item model inheriting from a seperate model in
	 * models/block/x/item.json
	 */
	public static void customItemModel(DataGenContext<Item, ? extends BlockItem> ctx,
		RegistrateItemModelGenerator prov) {
		prov.createWithExistingModel(ctx.getEntry(),
			prov.modLoc("block/" + ctx.getName() + "/item"));
	}

	/**
	 * Generate item model inheriting from a seperate model in
	 * models/block/folders[0]/folders[1]/.../item.json "_" will be replaced by the
	 * item name
	 */
	public static <I extends BlockItem> NonNullBiConsumer<DataGenContext<Item, I>, RegistrateItemModelGenerator> customBlockItemModel(
		String... folders) {
		return (c, p) -> itemModelWithParent(p, c.getEntry(), c.getName(), blockPath(c, folders));
	}

	public static <I extends Item> NonNullBiConsumer<DataGenContext<Item, I>, RegistrateItemModelGenerator> customGenericItemModel(
		String... folders) {
		return (c, p) -> itemModelWithParent(p, c.getEntry(), c.getName(), blockPath(c, folders));
	}

	private static String blockPath(DataGenContext<?, ?> ctx, String... folders) {
		String path = "block";
		for (String string : folders)
			path += "/" + ("_".equals(string) ? ctx.getName() : string);
		return path;
	}

	private static void itemModelWithParent(RegistrateItemModelGenerator prov, Item item, String name,
		String parentPath) {
		Identifier location = prov.modLoc("item/" + name);
		Identifier created = ExtendedModelTemplateBuilder.builder()
			.parent(prov.modLoc(parentPath))
			.build()
			.create(location, new TextureMapping(), prov.modelOutput);
		prov.itemModelOutput.accept(item, ItemModelUtils.plainModel(created));
	}

	public static Function<BlockState, MultiVariant> forPowered(DataGenContext<?, ?> ctx,
		RegistrateBlockModelGenerator prov) {
		return state -> state.getValue(BlockStateProperties.POWERED) ? partialBaseModel(ctx, prov, "powered")
			: partialBaseModel(ctx, prov);
	}

	public static Function<BlockState, MultiVariant> forPowered(DataGenContext<?, ?> ctx,
		RegistrateBlockModelGenerator prov, String path) {
		return state -> BlockStateGen.existing(prov,
			prov.modLoc("block/" + path + (state.getValue(BlockStateProperties.POWERED) ? "_powered" : "")));
	}

	public static Function<BlockState, MultiVariant> withIndicator(DataGenContext<?, ?> ctx,
		RegistrateBlockModelGenerator prov, Function<BlockState, MultiVariant> baseModelFunc, IntegerProperty property) {
		return state -> {
			Integer integer = state.getValue(property);
			return BlockStateGen.model(prov, ctx.getName() + "_" + integer)
				.parent(modelLocation(baseModelFunc.apply(state)))
				.texture("indicator", prov.modLoc("block/indicator/" + integer))
				.build();
		};
	}

	/**
	 * Recovers the model location behind a {@link MultiVariant}. Only single-variant models are supported, which is
	 * all the indicators ever need.
	 */
	public static Identifier modelLocation(MultiVariant variant) {
		return variant.variants()
			.unwrap()
			.get(0)
			.value()
			.modelLocation();
	}

	/** Starts a new item model draft (item-side counterpart of {@code BlockStateGen.model}). */
	public static ItemModelDraft itemDraft(RegistrateItemModelGenerator prov, String name) {
		return new ItemModelDraft(prov, name);
	}

	public static <T extends Item> NonNullBiConsumer<DataGenContext<Item, T>, RegistrateItemModelGenerator> existingItemModel() {
		return (c, p) -> p.createWithExistingModel(c.getEntry(), p.modLoc("item/" + c.getName()));
	}

	public static <T extends Item> NonNullBiConsumer<DataGenContext<Item, T>, RegistrateItemModelGenerator> itemModel(String name) {
		return (c, p) -> p.createWithExistingModel(c.getEntry(), p.modLoc("item/" + name));
	}

	public static <T extends Item> NonNullBiConsumer<DataGenContext<Item, T>, RegistrateItemModelGenerator> itemModelWithPartials() {
		return (c, p) -> itemModelWithParent(p, c.getEntry(), c.getName(), "item/" + c.getName() + "/item");
	}

	/**
	 * Replacement for the removed Registrate {@code blockSprite(ItemLike, ResourceLocation)}: builds a flat (generated)
	 * item model named after {@code name} with {@code layer0} set to {@code texture}.
	 */
	public static void blockSprite(RegistrateItemModelGenerator prov, Item item, String name, Identifier texture) {
		Identifier location = prov.modLoc("item/" + name);
		Identifier created = ModelTemplates.FLAT_ITEM.create(location,
			new TextureMapping().put(TextureSlot.LAYER0, new Material(texture)), prov.modelOutput);
		prov.itemModelOutput.accept(item, ItemModelUtils.plainModel(created));
	}

}
