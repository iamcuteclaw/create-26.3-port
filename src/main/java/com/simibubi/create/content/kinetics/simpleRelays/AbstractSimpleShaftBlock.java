package com.simibubi.create.content.kinetics.simpleRelays;

import java.util.Optional;
import net.minecraft.server.level.ServerLevel;

import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.simibubi.create.content.equipment.wrench.IWrenchableWithBracket;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

public abstract class AbstractSimpleShaftBlock extends AbstractShaftBlock implements IWrenchableWithBracket {

	public AbstractSimpleShaftBlock(Properties properties) {
		super(properties);
	}

	@Override
	public RenderShape getRenderShape(BlockState pState) {
		// mc26.3: 轴/齿轮整块由 BER/Flywheel 画旋转模型。静态 blockstate 模型若同时渲染，
		// 会出现「静止态 + 旋转态」重叠（用户实测：齿轮已修、传动杆仍双重）。
		// 覆盖放在共同基类，一次覆盖 ShaftBlock 与 CogWheelBlock 及其所有子类。
		// 与其它旋转体（飞轮/水车/阀门）一致，静态模型让位；物品渲染不走 getRenderShape。
		if (com.simibubi.create.foundation.render.StaticModelSuppressor.shouldSuppress())
			return RenderShape.INVISIBLE;
		return RenderShape.MODEL;
	}

	@Override
	public InteractionResult onWrenched(BlockState state, UseOnContext context) {
		return IWrenchableWithBracket.super.onWrenched(state, context);
	}

	@Override
	public PushReaction getPistonPushReaction(BlockState state) {
		return PushReaction.PUSH_PULL;
	}

	@Override
	public void affectNeighborsAfterRemoval(BlockState state, ServerLevel world, BlockPos pos, boolean isMoving) {
		// the level already holds the replacement state by the time this hook runs
		BlockState newState = world.getBlockState(pos);
		boolean wasWaterLogged = state.hasProperty(WATERLOGGED) &&
				newState.hasProperty(WATERLOGGED) &&
				(state.getValue(WATERLOGGED) != newState.getValue(WATERLOGGED));
		if (state != newState && !isMoving && !wasWaterLogged)
			removeBracket(world, pos, true).ifPresent(stack -> Block.popResource(world, pos, stack));
		
	}

	@Override
	public Optional<ItemStack> removeBracket(BlockGetter world, BlockPos pos, boolean inOnReplacedContext) {
		BracketedBlockEntityBehaviour behaviour = BlockEntityBehaviour.get(world, pos, BracketedBlockEntityBehaviour.TYPE);
		if (behaviour == null)
			return Optional.empty();
		BlockState bracket = behaviour.removeBracket(inOnReplacedContext);
		if (bracket == null)
			return Optional.empty();
		return Optional.of(new ItemStack(bracket.getBlock()));
	}

	@Override
	public BlockEntityType<? extends KineticBlockEntity> getBlockEntityType() {
		return AllBlockEntityTypes.BRACKETED_KINETIC.get();
	}

}
