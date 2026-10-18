package com.simibubi.create.content.contraptions.glue;

import net.minecraft.client.renderer.culling.Frustum;
import com.simibubi.create.foundation.entity.renderer.SafeEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class SuperGlueRenderer extends SafeEntityRenderer<SuperGlueEntity> {

	public SuperGlueRenderer(EntityRendererProvider.Context context) {
		super(context);
	}


	@Override
	public boolean shouldRender(SuperGlueEntity entity, Frustum frustum, double x, double y, double z, float partialTicks) {
		return false;
	}

}
