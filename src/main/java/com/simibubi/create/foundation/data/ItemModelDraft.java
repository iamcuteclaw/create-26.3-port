package com.simibubi.create.foundation.data;

import java.util.LinkedHashMap;
import java.util.Map;

import com.tterrag.registrate.providers.generators.RegistrateItemModelGenerator;

import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Item-side counterpart of {@link ModelDraft}: builds a parented item model and registers it with the
 * item model output when {@link #build(Item)} is called.
 */
public final class ItemModelDraft {

	private final RegistrateItemModelGenerator gen;
	private final String name;
	private final Map<TextureSlot, Material> textures = new LinkedHashMap<>();
	private Identifier parent;

	ItemModelDraft(RegistrateItemModelGenerator gen, String name) {
		this.gen = gen;
		this.name = name;
	}

	public ItemModelDraft parent(Identifier parent) {
		this.parent = parent;
		return this;
	}

	public ItemModelDraft parent(String parentPath) {
		return parent(parentPath.contains(":") ? Identifier.parse(parentPath) : gen.modLoc(parentPath));
	}

	public ItemModelDraft texture(String slot, Identifier texture) {
		textures.put(TextureSlot.create(stripHash(slot)), new Material(texture));
		return this;
	}

	public ItemModelDraft texture(TextureSlot slot, Identifier texture) {
		textures.put(slot, new Material(texture));
		return this;
	}

	public void build(Item item) {
		ExtendedModelTemplateBuilder template = ExtendedModelTemplateBuilder.builder();
		if (parent != null)
			template.parent(parent);

		TextureMapping mapping = new TextureMapping();
		for (Map.Entry<TextureSlot, Material> entry : textures.entrySet()) {
			template.requiredTextureSlot(entry.getKey());
			mapping.put(entry.getKey(), entry.getValue());
		}

		Identifier location = name.contains(":") ? Identifier.parse(name)
			: name.contains("/") ? gen.modLoc(name) : gen.modLoc("item/" + name);
		Identifier created = template.build()
			.create(location, mapping, gen.modelOutput);
		gen.itemModelOutput.accept(item, ItemModelUtils.plainModel(created));
	}

	private static String stripHash(String slot) {
		return slot.startsWith("#") ? slot.substring(1) : slot;
	}

}
