package com.simibubi.create.foundation.render;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

/**
 * 26.3 删除了 {@code BakedModel}：模型变成 {@link BlockStateModel}，只能通过
 * {@code collectParts(...)} 拿到 {@link BlockStateModelPart}，再用
 * {@link VertexConsumer#putBakedQuad} 写顶点。
 * <p>
 * 这里是「没有世界上下文（无光照/无剔除抽样）」的直写版本，供物品渲染与示意图渲染使用。
 */
public class ModelRenderHelper {

	private ModelRenderHelper() {}

	public static void renderModel(BlockStateModel model, PoseStack ms, VertexConsumer vc, int light, int overlay) {
		renderModel(model, ms, vc, light, overlay, 42L);
	}

	public static void renderModel(BlockStateModel model, PoseStack ms, VertexConsumer vc, int light, int overlay,
		long seed) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		model.collectParts(RandomSource.create(seed), parts);
		renderParts(parts, ms, vc, light, overlay);
	}

	public static void renderParts(List<BlockStateModelPart> parts, PoseStack ms, VertexConsumer vc, int light,
		int overlay) {
		QuadInstance instance = new QuadInstance();
		instance.setLightCoords(light);
		instance.setOverlayCoords(overlay);
		PoseStack.Pose pose = ms.last();
		for (BlockStateModelPart part : parts) {
			for (Direction direction : Iterate.directions) {
				for (BakedQuad quad : part.getQuads(direction))
					vc.putBakedQuad(pose, quad, instance);
			}
			for (BakedQuad quad : part.getQuads(null))
				vc.putBakedQuad(pose, quad, instance);
		}
	}

}
