package com.simibubi.create.content.equipment.armor;

import net.createmod.catnip.api.animation.LerpedFloat;
import net.createmod.catnip.api.animation.LerpedFloat.Chaser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

// mc26.3: Gui lost its no-arg constructor and renderTextureOverlay(); this class is only instantiated as an
// empty client extension for the cardboard armor items, so the unused Gui-based overlay was dropped.
public class CardboardArmorStealthOverlay implements IClientItemExtensions {

	private static LerpedFloat opacity = LerpedFloat.linear()
		.startWithValue(0)
		.chase(0, 0.25f, Chaser.EXP);

	public static void clientTick() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null)
			return;

		opacity.tickChaser();
		opacity.updateChaseTarget(CardboardArmorHandler.testForStealth(player) ? 1 : 0);
	}

}
