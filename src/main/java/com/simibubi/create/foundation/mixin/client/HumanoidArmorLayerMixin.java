package com.simibubi.create.foundation.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.item.CustomRenderedArmorItem;

import net.minecraft.client.model.HumanoidModel;
import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * mc26.3: unregistered in create.mixins.json.
 *
 * <p>{@code HumanoidArmorLayer#renderArmorPiece} was rewritten for the render-state pipeline. The
 * signature this mixin targets is gone in three separate ways:
 * <ul>
 * <li>{@code DeferredBufferSource} → {@code SubmitNodeCollector}</li>
 * <li>{@code LivingEntity entity} + {@code HumanoidModel model} + five floats → a single
 * {@code HumanoidRenderState} (the entity is no longer reachable from this method at all)</li>
 * <li>{@code ItemStack} stopped being a local and became a direct parameter</li>
 * </ul>
 *
 * <p>More importantly the injection anchor disappeared: 26.3 resolves armor through the
 * {@code EQUIPPABLE} component and hands everything to
 * {@code EquipmentLayerRenderer#renderLayers}. There is no {@code ItemStack#getItem()} call left to
 * hang a per-item override on.
 *
 * <p>The single implementor of {@link CustomRenderedArmorItem} -
 * {@code LayeredArmorItem#renderArmorPiece} - is already an empty method body (see its TODO), so
 * keeping this hook alive would buy nothing while risking a hard load failure.
 *
 * <p>TODO(mc26.3): reimplement layered armor rendering against the 26.3 render-state pipeline
 * (CustomRenderedArmorItem / LayeredArmorItem), or drop the feature outright. Kept in the source
 * tree, unregistered, so the intent is not lost.
 */
@Mixin(HumanoidArmorLayer.class)
public class HumanoidArmorLayerMixin {
	@Inject(
		method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/DeferredBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemStack;getItem()Lnet/minecraft/world/item/Item;"),
		cancellable = true
	)
	private void create$onRenderArmorPiece(PoseStack poseStack, DeferredBufferSource bufferSource, LivingEntity entity, EquipmentSlot slot, int light, HumanoidModel<?> model, float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci, @Local ItemStack stack) {
		if (stack.getItem() instanceof CustomRenderedArmorItem renderer) {
			renderer.renderArmorPiece((HumanoidArmorLayer<?, ?, ?>) (Object) this, poseStack, bufferSource, entity, slot, light, model, stack);
			ci.cancel();
		}
	}
}