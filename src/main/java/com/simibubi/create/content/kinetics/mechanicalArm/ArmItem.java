package com.simibubi.create.content.kinetics.mechanicalArm;

import net.createmod.catnip.api.network.NetworkHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class ArmItem extends BlockItem {

	public ArmItem(Block p_i48527_1_, Properties p_i48527_2_) {
		super(p_i48527_1_, p_i48527_2_);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level world = ctx.getLevel();
		BlockPos pos = ctx.getClickedPos();
		if (ArmInteractionPoint.isInteractable(world, pos, world.getBlockState(pos)))
			return InteractionResult.SUCCESS;
		return super.useOn(ctx);
	}

	// mc26.3: BlockItem#updateCustomBlockEntityTag 变成 static (Level, Player, BlockPos, ItemStack)，
	// 不再是实例覆写点（static 方法无法被覆写，@Override 也不允许），因此这里只能改成静态隐藏
	public static boolean updateCustomBlockEntityTag(Level world, Player player, BlockPos pos, ItemStack p_195943_4_) {
		if (!world.isClientSide() && player instanceof ServerPlayer sp)
			NetworkHelper.INSTANCE.sendToClient(sp, new ArmPlacementPacket.ClientBoundRequest(pos));
		return BlockItem.updateCustomBlockEntityTag(world, player, pos, p_195943_4_);
	}

	// mc26.3: Item#canAttackBlock 改名为 canDestroyBlock，并追加了 ItemStack / LivingEntity 参数
	@Override
	public boolean canDestroyBlock(ItemStack stack, BlockState state, Level world, BlockPos pos, LivingEntity user) {
		return !ArmInteractionPoint.isInteractable(world, pos, state);
	}

}
