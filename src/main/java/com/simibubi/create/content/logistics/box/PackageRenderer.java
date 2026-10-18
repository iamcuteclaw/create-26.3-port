package com.simibubi.create.content.logistics.box;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.math.AngleHelper;
import com.simibubi.create.foundation.render.CreateBuffers;
import com.simibubi.create.foundation.render.CreateBuffer;
import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.simibubi.create.foundation.render.RenderTypes;
import com.simibubi.create.foundation.entity.renderer.SafeEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

public class PackageRenderer extends SafeEntityRenderer<PackageEntity> {

	public PackageRenderer(Context pContext) {
		super(pContext);
		shadowRadius = 0.5f;
	}

	@Override
	public void render(PackageEntity entity, float yaw, float pt, PoseStack ms, DeferredBufferSource buffer, int light) {
		if (!VisualizationManager.supportsVisualization(entity.level())) {
			ItemStack box = entity.box;
			if (box.isEmpty() || !PackageItem.isPackage(box))
				box = AllBlocks.CARDBOARD_BLOCK.asStack();
			PartialModel model = AllPartialModels.PACKAGES.get(BuiltInRegistries.ITEM.getKey(box.getItem()));
			renderBox(entity, yaw, ms, buffer, light, model);
		}
	}

	public static void renderBox(Entity entity, float yaw, PoseStack ms, DeferredBufferSource buffer, int light,
		PartialModel model) {
		if (model == null)
			return;
		CreateBuffer sbb = CreateBuffers.partial(model, Blocks.AIR.defaultBlockState());
		sbb.translate(-.5, 0, -.5)
			.rotateCentered(-AngleHelper.rad(yaw + 90), Direction.UP)
			.light(light);
			// mc26.3: SuperByteBuffer#nudge was removed, no depth-bias workaround available
		sbb.renderInto(ms, buffer.getBuffer(RenderTypes.solid()));
	}


}
