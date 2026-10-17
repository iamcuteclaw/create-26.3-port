package com.simibubi.create.foundation.map;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.neoforged.neoforge.client.gui.map.IMapDecorationRenderer;

/**
 * 26.3 changed the map decoration hook: the renderer now receives a
 * {@link MapRenderState.MapDecorationRenderState} (no {@code MapDecoration} / saved data object) and a
 * {@link SubmitNodeCollector}. Geometry therefore has to be submitted through the collector instead of
 * being written straight into a {@code VertexConsumer}, and text goes through {@code submitText}.
 */
public class StationMapDecorationRenderer implements IMapDecorationRenderer {
	@Override
	public boolean render(MapRenderState.MapDecorationRenderState decorationRenderState, PoseStack poseStack,
		SubmitNodeCollector submitNodeCollector, MapRenderState mapRenderState, TextureAtlas decorationSprites,
		boolean inItemFrame, int packedLight, int index) {
		poseStack.pushPose();

		poseStack.translate(decorationRenderState.x / 2D + 64.0, decorationRenderState.y / 2D + 64.0, -0.02D);

		poseStack.pushPose();

		poseStack.translate(0.5f, 0f, 0);
		poseStack.scale(4.5F, 4.5F, 3.0F);

		TextureAtlasSprite sprite = decorationRenderState.atlasSprite;
		if (sprite != null) {
			float U0 = sprite.getU0();
			float V0 = sprite.getV0();
			float U1 = sprite.getU1();
			float V1 = sprite.getV1();
			float zOffset = -0.001f;
			submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.text(sprite.atlasLocation()),
				(pose, buffer) -> {
					Matrix4f mat = pose.pose();
					buffer.addVertex(mat, -1.0F, 1.0F, index * zOffset).setColor(-1).setUv(U0, V0).setLight(packedLight);
					buffer.addVertex(mat, 1.0F, 1.0F, index * zOffset).setColor(-1).setUv(U1, V0).setLight(packedLight);
					buffer.addVertex(mat, 1.0F, -1.0F, index * zOffset).setColor(-1).setUv(U1, V1).setLight(packedLight);
					buffer.addVertex(mat, -1.0F, -1.0F, index * zOffset).setColor(-1).setUv(U0, V1).setLight(packedLight);
				});
		}

		poseStack.popPose();

		if (decorationRenderState.name != null) {
			Font font = Minecraft.getInstance().font;
			float f6 = (float) font.width(decorationRenderState.name);
//			float f7 = Mth.clamp(25.0F / f6, 0.0F, 6.0F / 9.0F);
			poseStack.pushPose();
//			poseStack.translate((double)(0.0F + (float)getX() / 2.0F + 64.0F / 2.0F), (double)(0.0F + (float)getY() / 2.0F + 64.0F + 4.0F), (double)-0.025F);
			poseStack.translate(0, 6.0D, -0.005F);

			poseStack.scale(0.8f, 0.8f, 1.0F);
			poseStack.translate(-f6 / 2f + .5f, 0, 0);
//			poseStack.scale(f7, f7, 1.0F);
			submitNodeCollector.submitText(poseStack, 0.0F, 0.0F,
				decorationRenderState.name.getVisualOrderText(), false, Font.DisplayMode.NORMAL, packedLight, -1, 0,
				Integer.MIN_VALUE);
			poseStack.popPose();
		}

		poseStack.popPose();

		return true;
	}
}