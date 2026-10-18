package com.simibubi.create.content.logistics.factoryBoard;

import java.util.UUID;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelSlot;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBlockItem;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.utility.CreateLang;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.UUIDUtil;

public class FactoryPanelBlockItem extends LogisticallyLinkedBlockItem {

	public FactoryPanelBlockItem(Block pBlock, Properties pProperties) {
		super(pBlock, pProperties);
	}

	@Override
	public InteractionResult place(BlockPlaceContext pContext) {
		ItemStack stack = pContext.getItemInHand();

		if (!isTuned(stack)) {
			AllSoundEvents.DENY.playOnServer(pContext.getLevel(), pContext.getClickedPos());
			pContext.getPlayer()
				.sendOverlayMessage(CreateLang.translate("factory_panel.tune_before_placing")
					.component());
			return InteractionResult.FAIL;
		}

		return super.place(pContext);
	}

	@Override
	public void onBlockPlacedBy(BlockPlaceContext ctx, Level level, BlockPos pos, BlockState state, Player player,
		ItemStack stack) {
		// mc26.3: BlockItem#updateCustomBlockEntityTag is static now; the per-item hook is onBlockPlacedBy
		BlockItem.updateCustomBlockEntityTag(level, player, pos, fixCtrlCopiedStack(stack));
	}

	public static ItemStack fixCtrlCopiedStack(ItemStack stack) {
		// Salvage frequency data from one of the panel slots
		if (isTuned(stack) && networkFromStack(stack) == null) {
			// 26.3: BLOCK_ENTITY_DATA is TypedEntityData<BlockEntityType<?>>
			TypedEntityData<BlockEntityType<?>> data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
			CompoundTag bet = data != null ? data.copyTagWithoutId() : new CompoundTag();
			UUID frequency = UUID.randomUUID();

			for (PanelSlot slot : PanelSlot.values()) {
				CompoundTag panelTag = bet.getCompoundOrEmpty(CreateLang.asId(slot.name()));
				if (panelTag.read("Freq", UUIDUtil.CODEC).isPresent())
					frequency = panelTag.read("Freq", UUIDUtil.CODEC).orElse(null);
			}

			bet = new CompoundTag();
			bet.store("Freq", UUIDUtil.CODEC, frequency);

			BlockEntityType<?> beType = ((IBE<?>) ((BlockItem) stack.getItem()).getBlock()).getBlockEntityType();
			stack.set(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(beType, bet));
		}

		return stack;
	}

}
