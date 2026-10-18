package com.simibubi.create.content.equipment.hats;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import com.simibubi.create.content.trains.schedule.hat.TrainHatInfo;
import com.simibubi.create.content.trains.schedule.hat.TrainHatInfoReloadListener;
import com.simibubi.create.foundation.mixin.accessor.EntityRenderDispatcherAccessor;
import com.simibubi.create.foundation.render.CreateBuffers;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelPart.Cube;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * 26.3 全面改写了实体渲染：{@code RenderLayer#render} 变成
 * {@code submit(PoseStack, SubmitNodeCollector, int, S, float, float)}，模型也不再暴露
 * {@code AgeableListModel}/{@code HierarchicalModel} 的 head/body part 列表。这里改为遍历
 * {@code Model#allParts()} 取出头部方块组，再把帽子几何体提交给收集器。
 */
public class CreateHatArmorLayer<S extends LivingEntityRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M> {

	public CreateHatArmorLayer(RenderLayerParent<S, M> renderer) {
		super(renderer);
	}

	@Override
	public void submit(PoseStack ms, SubmitNodeCollector collector, int lightCoords, S state, float yRot, float xRot) {
		// mc26.3: render states no longer carry the entity; resolve it from the level by type and position.
		LivingEntity entity = findEntity(state);
		if (entity == null)
			return;

		PartialModel hat = EntityHats.getHatFor(entity);
		if (hat == null)
			return;

		TrainHatInfo info = TrainHatInfoReloadListener.getHatInfoFor(entity);
		List<ModelPart> headParts = headPartsOf(getParentModel());
		if (headParts.isEmpty())
			return;

		ms.pushPose();
		headParts.forEach(part -> part.translateAndRotate(ms));

		ModelPart lastChild = headParts.get(headParts.size() - 1);
		if (!lastChild.isEmpty()) {
			Cube cube = lastChild.cubes.get(Mth.clamp(info.cubeIndex(), 0, lastChild.cubes.size() - 1));
			ms.translate(info.offset().x() / 16.0F, (cube.minY - cube.maxY + info.offset().y()) / 16.0F,
				info.offset().z() / 16.0F);
			float max = Math.max(cube.maxX - cube.minX, cube.maxZ - cube.minZ) / 8.0F * info.scale();
			ms.scale(max, max, max);
		}

		ms.scale(1, -1, -1);
		ms.translate(0, -2.25F / 16.0F, 0);
		ms.rotate(Axis.XP.rotationDegrees(-8.5F));

		CreateBuffers.partial(hat, Blocks.AIR.defaultBlockState())
			.disableDiffuse()
			.light(lightCoords)
			.submit(collector, ms);

		ms.popPose();
	}

	private static LivingEntity findEntity(LivingEntityRenderState state) {
		var level = Minecraft.getInstance().level;
		if (level == null)
			return null;
		AABB area = AABB.ofSize(new net.minecraft.world.phys.Vec3(state.x, state.y + 1.0, state.z), 4.0, 4.0, 4.0);
		LivingEntity closest = null;
		double closestDistance = Double.MAX_VALUE;
		for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, area)) {
			if (entity.getType() != state.entityType)
				continue;
			double distance = entity.position()
				.distanceToSqr(state.x, state.y, state.z);
			if (distance < closestDistance) {
				closestDistance = distance;
				closest = entity;
			}
		}
		return closest;
	}

	/// 26.3 的模型不再区分 head/body part 列表，取第一个非空部件作为头部。
	private static List<ModelPart> headPartsOf(EntityModel<?> model) {
		List<ModelPart> parts = new ArrayList<>();
		for (ModelPart part : model.allParts()) {
			if (!part.isEmpty())
				parts.add(part);
			if (parts.size() == 1)
				break;
		}
		return parts;
	}

	public static void registerOnAll(EntityRenderDispatcher renderManager) {
		for (EntityRenderer<?, ?> renderer : ((EntityRenderDispatcherAccessor) renderManager).create$getRenderers()
			.values()) {
			registerOn(renderer);
		}
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	public static void registerOn(EntityRenderer<?, ?> entityRenderer) {
		if (!(entityRenderer instanceof LivingEntityRenderer<?, ?, ?> livingRenderer))
			return;

		CreateHatArmorLayer layer = new CreateHatArmorLayer(livingRenderer);
		((LivingEntityRenderer) livingRenderer).addLayer(layer);
	}
}