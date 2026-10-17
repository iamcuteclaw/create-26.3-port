package com.simibubi.create.foundation.item;

import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.mixin.accessor.HumanoidArmorLayerAccessor;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public interface LayeredArmorItem extends CustomRenderedArmorItem {
	@OnlyIn(Dist.CLIENT)
	@SuppressWarnings({"unchecked", "rawtypes"})
	@Override
	default void renderArmorPiece(HumanoidArmorLayer<?, ?, ?> layer, PoseStack poseStack,
								  DeferredBufferSource bufferSource, LivingEntity entity, EquipmentSlot slot, int light,
								  HumanoidModel<?> originalModel, ItemStack stack) {
		// TODO(mc26.3): ArmorItem 已移除（装备改由 EQUIPPABLE 组件驱动），
		// 这里直接信任调用方：只有带有 EQUIPPABLE 组件的盔甲才会走到自定义渲染路径
		if (!stack.has(DataComponents.EQUIPPABLE)) {
			return;
		}

		HumanoidArmorLayerAccessor accessor = (HumanoidArmorLayerAccessor) layer;
		Map<String, Identifier> locationCache = HumanoidArmorLayerAccessor.create$getArmorLocationCache();
		boolean glint = stack.hasFoil();

		HumanoidModel<?> innerModel = accessor.create$getInnerModel();
		// 26.3: HumanoidModel#copyPropertiesTo was removed - models are now posed from the render state
		// in setupAnim(), so there is no per-part pose to copy from the parent model any more.
		accessor.create$callSetPartVisibility(innerModel, slot);
		String locationStr2 = getArmorTextureLocation(entity, slot, stack, 2);
		Identifier location2 = locationCache.computeIfAbsent(locationStr2, Identifier::parse);
		renderModel(poseStack, bufferSource, light, innerModel, glint, -1, location2);

		HumanoidModel<?> outerModel = accessor.create$getOuterModel();
		accessor.create$callSetPartVisibility(outerModel, slot);
		String locationStr1 = getArmorTextureLocation(entity, slot, stack, 1);
		Identifier location1 = locationCache.computeIfAbsent(locationStr1, Identifier::parse);
		renderModel(poseStack, bufferSource, light, outerModel, glint, -1, location1);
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
