package com.simibubi.create.content.legacy;

import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.theme.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

public class ChromaticCompoundColor implements ItemTintSource {

	@Override
	public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
		// 26.3 的 ItemTintSource 不再按 layer 分支：每层颜色由注册时的 tint 列表决定，
		// 这里只返回第一层的混合色，其余层保持默认（白色）。
		Minecraft mc = Minecraft.getInstance();
		float progress = (float) ((mc.player.getViewYRot(AnimationTickHolder.getPartialTicks())) / 180 * Math.PI)
			+ (AnimationTickHolder.getRenderTime() / 10f);
		return Color.mixColors(
			ARGB.color(110, 87, 115),
			ARGB.color(107, 48, 116),
			(Mth.sin(progress) + 1) / 2
		);
	}
}
