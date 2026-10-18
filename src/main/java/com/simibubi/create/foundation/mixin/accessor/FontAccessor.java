package com.simibubi.create.foundation.mixin.accessor;

import java.util.function.Function;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.resources.Identifier;

/**
 * mc26.3: DISABLED -- removed from create.mixins.json.
 *
 * <p>{@code Font} no longer holds a {@code Function<Identifier, FontSet> fonts} field; glyph/font
 * lookup is now delegated to a single {@code Font.Provider provider} field.
 *
 * <p>This accessor had **no call sites at all** in Create, so disabling it costs nothing.
 *
 * <p>TODO(mc26.3): if font-set access is ever needed again, point it at
 * {@code @Accessor("provider") Font.Provider} and work with the {@code Font.Provider} API instead.
 */
@Mixin(Font.class)
public interface FontAccessor {
	@Deprecated
	@Accessor("fonts")
	Function<Identifier, FontSet> create$getFonts();
}