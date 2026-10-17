package com.simibubi.create.foundation.blockEntity.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.redstone.link.LinkRenderer;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringRenderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

public class SmartBlockEntityRenderer<T extends SmartBlockEntity> extends SafeBlockEntityRenderer<T> {

	public SmartBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	protected void renderSafe(T blockEntity, float partialTicks, PoseStack ms, DeferredBufferSource buffer, int light,
			int overlay) {
		FilteringRenderer.renderOnBlockEntity(blockEntity, partialTicks, ms, buffer, light, overlay);
		LinkRenderer.renderOnBlockEntity(blockEntity, partialTicks, ms, buffer, light, overlay);
	}

	protected void renderNameplateOnHover(T blockEntity, Component tag, float yOffset, PoseStack ms,
		DeferredBufferSource buffer, int light) {
		Minecraft mc = Minecraft.getInstance();
		if (blockEntity.isVirtual())
			return;
		if (mc.player.distanceToSqr(Vec3.atCenterOf(blockEntity.getBlockPos())) > 4096.0f)
			return;
		HitResult hitResult = mc.hitResult;
		if (!(hitResult instanceof BlockHitResult bhr) || bhr.getType() == Type.MISS || !bhr.getBlockPos()
			.equals(blockEntity.getBlockPos()))
			return;

		float f = yOffset + 0.25f;
		ms.pushPose();
		ms.translate(0.5, f, 0.5);
		// 26.3 removed EntityRenderDispatcher#cameraOrientation; the main camera's own rotation quaternion
		// is the same value (GameRenderer#mainCamera().rotation()).
		ms.rotate(mc.gameRenderer.mainCamera()
			.rotation());
		ms.scale(0.025F, -0.025F, 0.025F);
		float f2 = Minecraft.getInstance().options.getBackgroundOpacity(0.25F);
		int j = (int) (f2 * 255.0F) << 24;
		Font font = mc.font;
		float f1 = (float) (-font.width(tag) / 2);
		// 26.3 removed Font#drawInBatch; text is submitted through the SubmitNodeCollector instead.
		// DeferredBufferSource#defer runs the action when the collector is known, against a snapshot of
		// the pose (this PoseStack is popped right after).
		PoseStack snapshot = DeferredBufferSource.copyPose(ms);
		buffer.defer(collector -> {
			collector.submitText(snapshot, f1, 0, tag.getVisualOrderText(), false, Font.DisplayMode.SEE_THROUGH,
				light, 553648127, j, 0);
			collector.submitText(snapshot, f1, 0, tag.getVisualOrderText(), false, Font.DisplayMode.NORMAL,
				light, -1, 0, 0);
		});
		ms.popPose();
	}

}
