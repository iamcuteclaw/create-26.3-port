package com.simibubi.create.content.kinetics.gearbox;

import java.util.Map;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.IRotate;

import net.createmod.catnip.api.data.Iterate;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import org.jetbrains.annotations.Nullable;

public class VerticalGearboxItem extends BlockItem {

	public VerticalGearboxItem(Properties builder) {
		super(AllBlocks.GEARBOX.get(), builder);
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.translatable("item.create.vertical_gearbox");
	}

	@Override
	public void registerBlocks(Map<Block, Item> p_195946_1_, Item p_195946_2_) {
	}

	// mc26.3: BlockItem#updateCustomBlockEntityTag 变成 static (Level, Player, BlockPos, ItemStack)，
	// vanilla 的 place() 里 invokestatic 直调 BlockItem 自己的 —— static 方法无法被覆写，
	// 原移植把轴自适应逻辑困在没人调用的 static 方法里 → 立式齿轮箱放置时不再自动定向。
	// 正确挂点是 BlockItemExtension#onBlockPlacedBy（ArmItem/EjectorItem 同款修法）。
	@Override
	public void onBlockPlacedBy(BlockPlaceContext ctx, Level world, BlockPos pos, BlockState state,
		@Nullable Player player, ItemStack stack) {
		if (player == null)
			return;
		Axis prefferedAxis = null;
		for (Direction side : Iterate.horizontalDirections) {
			BlockState blockState = world.getBlockState(pos.relative(side));
			if (blockState.getBlock() instanceof IRotate) {
				if (((IRotate) blockState.getBlock()).hasShaftTowards(world, pos.relative(side), blockState,
						side.getOpposite()))
					if (prefferedAxis != null && prefferedAxis != side.getAxis()) {
						prefferedAxis = null;
						break;
					} else {
						prefferedAxis = side.getAxis();
					}
			}
		}

		Axis axis = prefferedAxis == null ? player.getDirection()
				.getClockWise()
				.getAxis() : prefferedAxis == Axis.X ? Axis.Z : Axis.X;
		world.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.AXIS, axis));
	}

}
