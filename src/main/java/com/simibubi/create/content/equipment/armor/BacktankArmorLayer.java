package com.simibubi.create.content.equipment.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.mixin.accessor.EntityRenderDispatcherAccessor;

import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.math.AngleHelper;
import com.simibubi.create.foundation.render.CreateBuffers;
import net.createmod.catnip.api.client.render.CachedBuffers;
import com.simibubi.create.foundation.render.CreateBuffer;
import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.state.BlockState;

public class BacktankArmorLayer<S extends HumanoidRenderState, M extends HumanoidModel<? super S>> extends RenderLayer<S, M> {

	public BacktankArmorLayer(RenderLayerParent<S, M> renderer) {
		super(renderer);
	}

	@Override
	public void submit(PoseStack ms, SubmitNodeCollector collector, int light, S state,
					   float yRot, float xRot) {
		if (state.hasPose(Pose.SLEEPING))
			return;

		if (!(state.chestEquipment.getItem() instanceof BacktankItem item))
			return;

		HumanoidModel<?> model = getParentModel();

		boolean hasGlint = state.chestEquipment.hasFoil();
		BlockState renderedState = item.getBlock().defaultBlockState()
			.setValue(BacktankBlock.HORIZONTAL_FACING, Direction.SOUTH);
		CreateBuffer backtank = CreateBuffers.wrap(CachedBuffers.block(renderedState));
		CreateBuffer cogs = CreateBuffers.partial(BacktankRenderer.getCogsModel(renderedState), renderedState);
		CreateBuffer nob = CreateBuffers.partial(BacktankRenderer.getShaftModel(renderedState), renderedState);

		DeferredBufferSource buffer = new DeferredBufferSource(collector);
		VertexConsumer vc = hasGlint ? buffer.getBuffer(Sheets.cutoutBlockItemGlintSheet())
			: buffer.getBuffer(Sheets.cutoutBlockItemSheet());

		ms.pushPose();

		model.body.translateAndRotate(ms);
		ms.translate(-1 / 2f, 10 / 16f, 1f);
		ms.scale(1, -1, -1);

		backtank.disableDiffuse()
			.light(light)
			.renderInto(ms, vc);

		nob.disableDiffuse()
			.translate(0, -3f / 16, 0)
			.light(light)
			.renderInto(ms, vc);

		cogs.center()
			.rotateYDegrees(180)
			.uncenter()
			.translate(0, 6.5f / 16, 11f / 16)
			.rotate(AngleHelper.rad(2 * AnimationTickHolder.getRenderTime() % 360), Direction.EAST)
			.translate(0, -6.5f / 16, -11f / 16);

		cogs.disableDiffuse()
			.light(light)
			.renderInto(ms, vc);

		buffer.submit(collector, ms);

		ms.popPose();
	}

	public static void registerOnAll(EntityRenderDispatcher renderManager) {
		for (EntityRenderer<? extends Avatar, ?> renderer : renderManager.getPlayerRenderers().values())
			registerOn(renderer);
		for (EntityRenderer<?> renderer : ((EntityRenderDispatcherAccessor) renderManager).create$getRenderers().values())
			registerOn(renderer);
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	public static void registerOn(EntityRenderer<?> entityRenderer) {
		if (!(entityRenderer instanceof LivingEntityRenderer<?, ?, ?> livingRenderer))
			return;
		if (!(livingRenderer.getModel() instanceof HumanoidModel))
			return;
		LivingEntityRenderer rawRenderer = livingRenderer;
		BacktankArmorLayer layer = new BacktankArmorLayer(rawRenderer);
		rawRenderer.addLayer(layer);
	}

}
