package com.simibubi.create.foundation.data;

import java.util.LinkedHashMap;
import java.util.Map;

import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Small mutable draft used to build block models with the 26.3 model data API.
 *
 * <p>26.3 removed {@code MultiVariant}/{@code BlockModelBuilder}; models are described by a
 * {@link ExtendedModelTemplateBuilder} plus a {@link TextureMapping} and written through the
 * generator's {@code modelOutput} sink. This draft keeps the ergonomics of the old
 * {@code models().withExistingParent(...).texture(...)} chain without depending on it.
 */
public final class ModelDraft {

	private final RegistrateBlockModelGenerator gen;
	private final String name;
	private final Map<TextureSlot, Material> textures = new LinkedHashMap<>();
	private Identifier parent;

	ModelDraft(RegistrateBlockModelGenerator gen, String name) {
		this.gen = gen;
		this.name = name;
	}

	public ModelDraft parent(Identifier parent) {
		this.parent = parent;
		return this;
	}

	public ModelDraft parent(String parentPath) {
		return parent(parentPath.contains(":") ? Identifier.parse(parentPath) : gen.modLoc(parentPath));
	}

	/** Registers a texture using a raw slot name such as {@code "particle"} or {@code "0"}. */
	public ModelDraft texture(String slot, Identifier texture) {
		return texture(TextureSlot.create(stripHash(slot)), texture);
	}

	public ModelDraft texture(TextureSlot slot, Identifier texture) {
		textures.put(slot, new Material(texture));
		return this;
	}

	public ModelDraft texture(String slot, Material texture) {
		textures.put(TextureSlot.create(stripHash(slot)), texture);
		return this;
	}

	public ModelDraft texture(TextureSlot slot, Material texture) {
		textures.put(slot, texture);
		return this;
	}

	public ModelDraft texture(String slot, String texturePath) {
		return texture(slot, gen.modLoc(texturePath));
	}

	/** Creates the model and returns the {@link MultiVariant} referencing it. */
	public MultiVariant build() {
		return BlockModelGenerators.plainVariant(buildLocation());
	}

	/** Creates the model and returns its location. */
	public Identifier buildLocation() {
		ExtendedModelTemplateBuilder template = ExtendedModelTemplateBuilder.builder();
		if (parent != null)
			template.parent(parent);

		TextureMapping mapping = new TextureMapping();
		for (Map.Entry<TextureSlot, Material> entry : textures.entrySet()) {
			template.requiredTextureSlot(entry.getKey());
			mapping.put(entry.getKey(), entry.getValue());
		}

		return template.build()
			.create(location(), mapping, gen.modelOutput);
	}

	/** Creates the model under an explicit location and returns it. */
	public Identifier buildAt(Identifier location) {
		ExtendedModelTemplateBuilder template = ExtendedModelTemplateBuilder.builder();
		if (parent != null)
			template.parent(parent);

		TextureMapping mapping = new TextureMapping();
		for (Map.Entry<TextureSlot, Material> entry : textures.entrySet()) {
			template.requiredTextureSlot(entry.getKey());
			mapping.put(entry.getKey(), entry.getValue());
		}

		return template.build()
			.create(location, mapping, gen.modelOutput);
	}

	private Identifier location() {
		if (name.contains("/") || name.contains(":"))
			return name.contains(":") ? Identifier.parse(name) : gen.modLoc(name);
		return gen.modLoc("block/" + name);
	}

	private static String stripHash(String slot) {
		return slot.startsWith("#") ? slot.substring(1) : slot;
	}

}
