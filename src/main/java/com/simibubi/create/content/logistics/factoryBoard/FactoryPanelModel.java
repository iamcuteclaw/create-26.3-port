package com.simibubi.create.content.logistics.factoryBoard;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelSlot;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelState;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelType;
import com.simibubi.create.foundation.model.BakedQuadHelper;
import com.simibubi.create.foundation.model.SimpleModelPart;
import com.simibubi.create.foundation.model.WrappedBlockModel;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.math.VecHelper;
import net.createmod.ponder.api.client.level.PonderLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Adds the little item-request panels to the factory board.
 */
public class FactoryPanelModel extends WrappedBlockModel {

	public FactoryPanelModel(BlockStateModel originalModel) {
		super(originalModel);
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> output) {
		List<BlockStateModelPart> base = collectOriginal(level, pos, state, random);

		FactoryPanelModelData modelData = new FactoryPanelModelData();
		for (PanelSlot slot : PanelSlot.values()) {
			FactoryPanelBehaviour behaviour = FactoryPanelBehaviour.at(level, new FactoryPanelPosition(pos, slot));
			if (behaviour == null)
				continue;
			modelData.states.put(slot, behaviour.count == 0 ? PanelState.PASSIVE : PanelState.ACTIVE);
			modelData.type = behaviour.panelBE().restocker ? PanelType.PACKAGER : PanelType.NETWORK;
		}
		modelData.ponder = level instanceof PonderLevel;

		List<BakedQuad> quads = new ArrayList<>();
		for (BlockStateModelPart part : base)
			quads.addAll(part.getQuads(null));

		for (PanelSlot panelSlot : PanelSlot.values())
			if (modelData.states.containsKey(panelSlot))
				addPanel(quads, state, panelSlot, modelData.type, modelData.states.get(panelSlot), level, pos, random,
					modelData.ponder);

		boolean ao = base.isEmpty() || base.get(0)
			.useAmbientOcclusion();
		output.add(SimpleModelPart.of(quads, ao, super.particleMaterial(level, pos, state)));
	}

	public void addPanel(List<BakedQuad> quads, BlockState state, PanelSlot slot, PanelType type,
		PanelState panelState, BlockAndTintGetter level, BlockPos pos, RandomSource random, boolean ponder) {
		PartialModel factoryPanel = panelState == PanelState.PASSIVE
			? type == PanelType.NETWORK ? AllPartialModels.FACTORY_PANEL : AllPartialModels.FACTORY_PANEL_RESTOCKER
			: type == PanelType.NETWORK ? AllPartialModels.FACTORY_PANEL_WITH_BULB
				: AllPartialModels.FACTORY_PANEL_RESTOCKER_WITH_BULB;

		List<BlockStateModelPart> parts = new ArrayList<>();
		factoryPanel.get()
			.collectParts(level, pos, state, random, parts);

		float xRot = Mth.RAD_TO_DEG * FactoryPanelBlock.getXRot(state);
		float yRot = Mth.RAD_TO_DEG * FactoryPanelBlock.getYRot(state);

		for (BlockStateModelPart part : parts) {
			for (BakedQuad bakedQuad : part.getQuads(null)) {
				Vec3 quadNormal = Vec3.atLowerCornerOf(bakedQuad.direction()
					.getUnitVec3i());
				quadNormal = VecHelper.rotate(quadNormal, 180, Axis.Y);
				quadNormal = VecHelper.rotate(quadNormal, xRot + 90, Axis.X);
				quadNormal = VecHelper.rotate(quadNormal, yRot, Axis.Y);

				Vec3[] positions = new Vec3[BakedQuadHelper.VERTEX_COUNT];
				for (int i = 0; i < BakedQuadHelper.VERTEX_COUNT; i++) {
					Vec3 vertex = BakedQuadHelper.getVec3(bakedQuad, i);
					vertex = vertex.add(slot.xOffset * .5, 0, slot.yOffset * .5);
					vertex = VecHelper.rotateCentered(vertex, 180, Axis.Y);
					vertex = VecHelper.rotateCentered(vertex, xRot + 90, Axis.X);
					vertex = VecHelper.rotateCentered(vertex, yRot, Axis.Y);
					positions[i] = vertex;
				}

				Direction newNormal = Direction.fromDelta((int) Math.round(quadNormal.x),
					(int) Math.round(quadNormal.y), (int) Math.round(quadNormal.z));
				if (newNormal == null)
					newNormal = bakedQuad.direction();
				quads.add(BakedQuadHelper.withPositionsAndDirection(bakedQuad, positions, newNormal));
			}
		}
	}

	private static class FactoryPanelModelData {
		public PanelType type;
		public EnumMap<PanelSlot, PanelState> states = new EnumMap<>(PanelSlot.class);
		private boolean ponder;
	}

}
