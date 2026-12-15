package com.simibubi.create.content.kinetics.mechanicalArm;

import net.createmod.catnip.api.network.NetworkHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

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
	// vanilla 的 place() 里 invokestatic 直调 BlockItem 自己的 —— static 方法无法被覆写，
	// 原移植把它改成 ArmItem 的 static 方法后<b>永远不会被调用</b>：
	// ClientBoundRequest 不发 → flushSettings/ArmPlacementPacket 不发 →
	// 玩家用扳手选好的输入/输出点全部丢失（表现为：设置完放下机械臂，输入输出全空）。
	// 正确挂点是 BlockItemExtension#onBlockPlacedBy（vanilla place() 内
	// updateCustomBlockEntityTag 之后虚分派调用，EjectorItem/ItemVaultItem 同款修法）。
	@Override
	public void onBlockPlacedBy(BlockPlaceContext ctx, Level world, BlockPos pos, BlockState state,
		@Nullable Player player, ItemStack stack) {
		if (!world.isClientSide() && player instanceof ServerPlayer sp)
			NetworkHelper.INSTANCE.sendToClient(sp, new ArmPlacementPacket.ClientBoundRequest(pos));
		super.onBlockPlacedBy(ctx, world, pos, state, player, stack);
	}

	// mc26.3: Item#canAttackBlock 改名为 canDestroyBlock，并追加了 ItemStack / LivingEntity 参数
	@Override
	public boolean canDestroyBlock(ItemStack stack, BlockState state, Level world, BlockPos pos, LivingEntity user) {
		return !ArmInteractionPoint.isInteractable(world, pos, state);
	}

}
