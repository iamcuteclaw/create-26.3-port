package com.simibubi.create.foundation.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import net.neoforged.api.distmarker.Dist;

public interface LayeredArmorItem extends CustomRenderedArmorItem {
	@SuppressWarnings({"unchecked", "rawtypes"})
	@Override
	default void renderArmorPiece(HumanoidArmorLayer<?, ?, ?> layer, PoseStack poseStack,
								  DeferredBufferSource bufferSource, LivingEntity entity, EquipmentSlot slot, int light,
								  HumanoidModel<?> originalModel, ItemStack stack) {
		// TODO(mc26.3): ARMOR LAYER RENDERING DISABLED -- HumanoidArmorLayer was rewritten around the
		// render-state system (ArmorModelSet / EquipmentLayerRenderer), and the members this path relied on
		// (ARMOR_LOCATION_CACHE, innerModel, outerModel, setPartVisibility) no longer exist, so
		// HumanoidArmorLayerAccessor is unregistered and this hook can no longer drive custom rendering.
		// Armor is now drawn entirely through the EQUIPPABLE component, so layered armor pieces render with
		// the vanilla armor pipeline instead of a custom layered model.
		// Reimplement against the 26.3 render-state pipeline, or remove the feature.
		//
		// The call site is gone too: HumanoidArmorLayerMixin (which invoked this) is unregistered as well,
		// because 26.3's renderArmorPiece( PoseStack, SubmitNodeCollector, ItemStack, EquipmentSlot, int,
		// HumanoidRenderState ) neither has the entity/model this signature wants nor any
		// ItemStack#getItem() call left to hook.
	}

	// from HumanoidArmorLayer.renderModel
	private void renderModel(PoseStack poseStack, DeferredBufferSource bufferSource, int light,
							 Model model, boolean glint, int color, Identifier armorResource) {
		VertexConsumer vertexconsumer = bufferSource.getBuffer(RenderTypes.armorCutoutNoCull(armorResource));
		// 26.3: Model#renderToBuffer now always takes a trailing tint colour argument.
		model.renderToBuffer(poseStack, vertexconsumer, light, OverlayTexture.NO_OVERLAY, color);
		if (glint)
			model.renderToBuffer(poseStack, bufferSource.getBuffer(RenderTypes.armorCutoutNoCullGlint(armorResource)), light, OverlayTexture.NO_OVERLAY, color);
	}

	String getArmorTextureLocation(LivingEntity entity, EquipmentSlot slot, ItemStack stack, int layer);
}
