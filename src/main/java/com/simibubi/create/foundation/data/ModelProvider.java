package com.simibubi.create.foundation.data;

import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;

/**
 * Stand-in for the removed {@code BlockModelProvider} ({@code BlockStateGen.models(prov)}).
 *
 * <p>Existing models are simply referenced through {@link MultiVariant}; new models are drafted lazily through
 * {@link ModelDraft}. Keeps the old call shapes readable inside the blockstate generators.
 */
public final class ModelProvider {

	private final RegistrateBlockModelGenerator gen;

	ModelProvider(RegistrateBlockModelGenerator gen) {
		this.gen = gen;
	}

	public RegistrateBlockModelGenerator generator() {
		return gen;
	}

	public Identifier modLoc(String path) {
		return gen.modLoc(path);
	}

	public Identifier mcLoc(String path) {
		return gen.mcLoc(path);
	}

	/** References an already existing model file. */
	public MultiVariant getExistingFile(Identifier model) {
		return BlockModelGenerators.plainVariant(model);
	}

	public MultiVariant getExistingFile(String model) {
		return BlockModelGenerators.plainVariant(model.contains(":") ? Identifier.parse(model) : gen.modLoc(model));
	}

	/** Drafts a new model named {@code name} inheriting from {@code parent}. */
	public ModelDraft withExistingParent(String name, Identifier parent) {
		return new ModelDraft(gen, name).parent(parent);
	}

	public ModelDraft withExistingParent(String name, String parent) {
		return new ModelDraft(gen, name).parent(parent.contains(":") ? Identifier.parse(parent)
			: parent.contains("/") ? gen.modLoc(parent) : gen.modLoc("block/" + parent));
	}

	/** Drafts a brand new model under {@code name}. */
	public ModelDraft getBuilder(String name) {
		return new ModelDraft(gen, name);
	}

	public MultiVariant cubeAll(String name, Identifier texture) {
		return BlockStateGen.cubeAll(gen, name, texture);
	}

	public MultiVariant cubeColumn(String name, Identifier side, Identifier end) {
		return BlockModelGenerators.plainVariant(cubeColumnModel(name, side, end));
	}

	/** Same as {@link #cubeColumn} but returns the written model location instead of a variant. */
	public Identifier cubeColumnModel(String name, Identifier side, Identifier end) {
		return createLocation(ModelTemplates.CUBE_COLUMN, name,
			TextureMapping.column(new Material(side), new Material(end)));
	}

	public MultiVariant cubeColumnHorizontal(String name, Identifier side, Identifier end) {
		return create(ModelTemplates.CUBE_COLUMN_HORIZONTAL, name,
			TextureMapping.column(new Material(side), new Material(end)));
	}

	public MultiVariant cubeBottomTop(String name, Identifier side, Identifier bottom, Identifier top) {
		return create(ModelTemplates.CUBE_BOTTOM_TOP, name, new TextureMapping()
			.put(TextureSlot.SIDE, new Material(side))
			.put(TextureSlot.BOTTOM, new Material(bottom))
			.put(TextureSlot.TOP, new Material(top)));
	}

	public MultiVariant slab(String name, Identifier side, Identifier bottom, Identifier top) {
		return create(ModelTemplates.SLAB_BOTTOM, name, new TextureMapping()
			.put(TextureSlot.SIDE, new Material(side))
			.put(TextureSlot.BOTTOM, new Material(bottom))
			.put(TextureSlot.TOP, new Material(top)));
	}

	public MultiVariant slabTop(String name, Identifier side, Identifier bottom, Identifier top) {
		return create(ModelTemplates.SLAB_TOP, name, new TextureMapping()
			.put(TextureSlot.SIDE, new Material(side))
			.put(TextureSlot.BOTTOM, new Material(bottom))
			.put(TextureSlot.TOP, new Material(top)));
	}

	private MultiVariant create(net.minecraft.client.data.models.model.ModelTemplate template, String name,
		TextureMapping mapping) {
		return BlockModelGenerators.plainVariant(createLocation(template, name, mapping));
	}

	private Identifier createLocation(net.minecraft.client.data.models.model.ModelTemplate template, String name,
		TextureMapping mapping) {
		return template.create(location(name), mapping, gen.modelOutput);
	}

	private Identifier location(String name) {
		if (name.contains(":"))
			return Identifier.parse(name);
		return name.contains("/") ? gen.modLoc(name) : gen.modLoc("block/" + name);
	}

}
