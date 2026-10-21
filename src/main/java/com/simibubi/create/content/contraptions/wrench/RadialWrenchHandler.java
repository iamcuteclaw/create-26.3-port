package com.simibubi.create.content.contraptions.wrench;

import com.simibubi.create.AllItems;
import com.simibubi.create.AllKeys;

import net.createmod.catnip.api.client.gui.ScreenOpener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class RadialWrenchHandler {

	public static int COOLDOWN = 0;

	public static void clientTick() {
		if (COOLDOWN > 0 && !AllKeys.ROTATE_MENU.isPressed())
			COOLDOWN--;
	}

	public static void onKeyInput(int key, boolean pressed) {
		if (!pressed)
			return;

		if (!AllKeys.ROTATE_MENU.doesModifierAndCodeMatch(key))
			return;

		if (COOLDOWN > 0)
			return;

		Minecraft mc = Minecraft.getInstance();
		if (mc.gameMode == null || mc.gameMode.getPlayerMode() == GameType.SPECTATOR)
			return;

		LocalPlayer player = mc.player;
		if (player == null)
			return;

		Level level = player.level();

		ItemStack heldItem = player.getMainHandItem();
		if (heldItem.getItem() != AllItems.WRENCH.get())
			return;

		HitResult objectMouseOver = mc.hitResult;
		if (!(objectMouseOver instanceof BlockHitResult blockHitResult))
			return;

		BlockState state = level.getBlockState(blockHitResult.getBlockPos());

		RadialWrenchMenu.tryCreateFor(state, blockHitResult.getBlockPos(), level).ifPresent(menu -> {
			// 诊断：与 MouseHandlerMixin 的 [mouse] 日志对照，
			// 确认菜单打开时到底是「跳过 SDL 释放」还是「真的调用了 SDL 释放」
			com.simibubi.create.Create.LOGGER.info("[radial] opening menu for {} at {}", state.getBlock(),
				blockHitResult.getBlockPos());
			ScreenOpener.open(menu);
		});
	}

}
