package com.simibubi.create.content.equipment.sandPaper;

import net.minecraft.client.renderer.SubmitNodeCollector;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.item.render.ItemRenderHelper;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModel;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModelRenderer;
import com.simibubi.create.foundation.item.render.PartialItemModelRenderer;

import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class SandPaperItemRenderer extends CustomRenderedItemModelRenderer {

	@Override
	protected void render(ItemStack stack, CustomRenderedItemModel model, PartialItemModelRenderer renderer,
		ItemDisplayContext transformType, PoseStack ms, SubmitNodeCollector collector, int light, int overlay) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		float partialTicks = AnimationTickHolder.getPartialTicks();

		boolean leftHand = transformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
		boolean firstPerson = leftHand || transformType == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;

		boolean jeiMode = stack.has(AllDataComponents.SAND_PAPER_JEI);

		ms.pushPose();

		if (stack.has(AllDataComponents.SAND_PAPER_POLISHING)) {
			ms.pushPose();

			if (transformType == ItemDisplayContext.GUI) {
				ms.translate(0.0F, .2f, 1.0F);
				ms.scale(.75f, .75f, .75f);
			} else {
				int modifier = leftHand ? -1 : 1;
				ms.rotate(Axis.YP.rotationDegrees(modifier * 40));
			}

			// Reverse bobbing
			float time = (float) (!jeiMode ? player.getUseItemRemainingTicks()
					: (-AnimationTickHolder.getTicks()) % stack.getUseDuration(player)) - partialTicks + 1.0F;
			if (time / (float) stack.getUseDuration(player) < 0.8F) {
				float bobbing = -Mth.abs(Mth.cos(time / 4.0F * (float) Math.PI) * 0.1F);

				if (transformType == ItemDisplayContext.GUI)
					ms.translate(bobbing, bobbing, 0.0F);
				else
					ms.translate(0.0f, bobbing, 0.0F);
			}

			ItemStack toPolish = stack.get(AllDataComponents.SAND_PAPER_POLISHING).item();
			//noinspection DataFlowIssue - We call .has, toPolish won't be null
			ItemRenderHelper.render(toPolish, ItemDisplayContext.GUI, ms, collector, light, overlay, player.level());

			ms.popPose();
		}

		if (firstPerson) {
			int itemInUseCount = player.getUseItemRemainingTicks();
			if (itemInUseCount > 0) {
				int modifier = leftHand ? -1 : 1;
				ms.translate(modifier * .5f, 0, -.25f);
				ms.rotate(Axis.ZP.rotationDegrees(modifier * 40));
				ms.rotate(Axis.XP.rotationDegrees(modifier * 10));
				ms.rotate(Axis.YP.rotationDegrees(modifier * 90));
			}
		}

		renderer.renderSolid(model.getOriginalModel(), light);

		ms.popPose();
	}

}
