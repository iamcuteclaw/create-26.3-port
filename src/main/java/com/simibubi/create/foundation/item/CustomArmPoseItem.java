package com.simibubi.create.foundation.item;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * 26.3 起不再需要 {@code PlayerRendererMixin} 来改写手臂姿态：
 * {@link HumanoidModel.ArmPose} 变成了 {@code IExtensibleEnum}，
 * {@link IClientItemExtensions#getArmPose} 就是官方挂载点。
 */
public interface CustomArmPoseItem extends IClientItemExtensions {
	@Nullable
	ArmPose getArmPose(ItemStack stack, AbstractClientPlayer player, InteractionHand hand);

	@Override
	default ArmPose getArmPose(LivingEntity entityLiving, InteractionHand hand, ItemStack itemStack) {
		if (!(entityLiving instanceof AbstractClientPlayer player))
			return null;
		return getArmPose(itemStack, player, hand);
	}
}
