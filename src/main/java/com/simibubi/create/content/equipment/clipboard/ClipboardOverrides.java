package com.simibubi.create.content.equipment.clipboard;

import org.jetbrains.annotations.NotNull;

import com.mojang.serialization.Codec;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.Create;
import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.generators.RegistrateItemModelGenerator;

import io.netty.buffer.ByteBuf;
import net.createmod.catnip.api.data.codec.stream.CatnipStreamCodecBuilders;
import net.createmod.catnip.api.lang.Lang;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.util.StringRepresentable;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public class ClipboardOverrides {

	public enum ClipboardType implements StringRepresentable {
		EMPTY("empty_clipboard"), WRITTEN("clipboard"), EDITING("clipboard_and_quill");

		public static final Codec<ClipboardType> CODEC = StringRepresentable.fromValues(ClipboardType::values);
		public static final StreamCodec<ByteBuf, ClipboardType> STREAM_CODEC = CatnipStreamCodecBuilders.ofEnum(ClipboardType.class);

		public final String file;
		public static Identifier ID = Create.asResource("clipboard_type");

		ClipboardType(String file) {
			this.file = file;
		}

		@Override
		public @NotNull String getSerializedName() {
			return Lang.asId(name());
		}
	}

	/**
	 * mc26.3: {@code ItemProperties.register} is gone - item models are resolved entirely from the
	 * item model definitions produced by data generation, so there is nothing left to register here.
	 */
	@OnlyIn(Dist.CLIENT)
	public static void registerModelOverridesClient(ClipboardBlockItem item) {}

	/**
	 * mc26.3: {@code ItemModelBuilder} and its {@code override().predicate(...)} chain were removed
	 * together with the old item model generators. Registrate now exposes vanilla's
	 * {@code ItemModelGenerators}, which has no predicate-based overrides, so the three clipboard
	 * textures are emitted as plain flat item models and the item falls back to the empty one.
	 *
	 * <p>TODO(mc26.3): reconcile this with {@link #registerModelOverridesClient} once a select-based
	 * item model can be driven by the CLIPBOARD_CONTENT data component.
	 */
	public static void addOverrideModels(DataGenContext<Item, ClipboardBlockItem> c, RegistrateItemModelGenerator p) {
		Item item = c.get();
		p.generateFlatItem(item, ModelTemplates.FLAT_ITEM,
			TextureMapping.layer0(p.modItemTexture(typeFile(ClipboardType.EMPTY))));
		for (ClipboardType type : ClipboardType.values()) {
			if (type == ClipboardType.EMPTY)
				continue;
			p.generateFlatItem(item, ModelTemplates.FLAT_ITEM, TextureMapping.layer0(p.modItemTexture(typeFile(type))));
		}
	}

	private static String typeFile(ClipboardType type) {
		return type.file;
	}

}
