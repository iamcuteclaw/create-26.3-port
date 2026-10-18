package com.simibubi.create.foundation.mixin.accessor;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * mc26.3: DISABLED -- removed from create.mixins.json.
 *
 * <p>{@code HumanoidArmorLayer} was rewritten around the render-state system. All four members this
 * accessor needed no longer exist:
 * <ul>
 * <li>{@code ARMOR_LOCATION_CACHE} (Map&lt;String, Identifier&gt;) -- replaced by the
 * {@code EquipmentClientInfo.LayerType} enum; there is no string→texture cache any more.</li>
 * <li>{@code innerModel} / {@code outerModel} (HumanoidModel fields) -- replaced by
 * {@code ArmorModelSet modelSet} / {@code babyModelSet}.</li>
 * <li>{@code setPartVisibility(HumanoidModel, EquipmentSlot)} -- gone; parts are now posed from the
 * render state inside {@code setupAnim()} and submitted through {@code EquipmentLayerRenderer}.</li>
 * </ul>
 *
 * <p>There is no replacement API for Create's layered custom-armor rendering path -- the way armor is
 * drawn is now driven entirely by the {@code EQUIPPABLE} component + {@code EquipmentLayerRenderer},
 * with no per-item hook. See {@code LayeredArmorItem#renderArmorPiece} (also degraded to a no-op with
 * a TODO) for the matching call-site change.
 *
 * <p>TODO(mc26.3): reimplement layered armor rendering against the 26.3 render-state pipeline
 * (CustomRenderedArmorItem / LayeredArmorItem), or drop the feature outright.
 *
 * <p>Kept in the source tree (unregistered) so the intent is not lost.
 */
@Mixin(HumanoidArmorLayer.class)
public interface HumanoidArmorLayerAccessor {
	@Deprecated
	static Map<String, Identifier> create$getArmorLocationCache() {
		throw new UnsupportedOperationException("mc26.3: HumanoidArmorLayer has no armor location cache");
	}

	@Deprecated
	HumanoidModel<?> create$getInnerModel();

	@Deprecated
	HumanoidModel<?> create$getOuterModel();

	@Deprecated
	void create$callSetPartVisibility(HumanoidModel<?> model, EquipmentSlot slot);
}