package com.simibubi.create.foundation.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.platform.InputConstants;
import com.simibubi.create.foundation.render.PonderDebugCamera;

import net.createmod.ponder.impl.client.gui.PonderUI;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;

/**
 * Input handling for the Ponder first-person debug camera (26.3 input API).
 *
 * <p>PonderUI does not override {@code keyPressed}; it inherits Screen's. Mixin Screen and guard
 * with {@code instanceof PonderUI} so only Ponder handles these keys.
 * F8 toggles. WASD/QE move; arrow keys turn. Inputs are consumed only while debug camera is active.
 */
@Mixin(Screen.class)
public abstract class PonderDebugInputMixin {

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void create$debugKey(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (!((Object) this instanceof PonderUI))
			return;
		int key = event.key();
		if (key == InputConstants.KEY_F8) {
			PonderDebugCamera.enabled = !PonderDebugCamera.enabled;
			if (PonderDebugCamera.enabled)
				PonderDebugCamera.reset();
			com.simibubi.create.Create.LOGGER.info(
				"[ponder-debug] camera {}", PonderDebugCamera.enabled ? "ON (F8)" : "OFF");
			cir.setReturnValue(true);
			return;
		}
		if (!PonderDebugCamera.enabled)
			return;
		switch (key) {
			case InputConstants.KEY_W -> { PonderDebugCamera.move(1, 0, 0); cir.setReturnValue(true); }
			case InputConstants.KEY_S -> { PonderDebugCamera.move(-1, 0, 0); cir.setReturnValue(true); }
			case InputConstants.KEY_A -> { PonderDebugCamera.move(0, -1, 0); cir.setReturnValue(true); }
			case InputConstants.KEY_D -> { PonderDebugCamera.move(0, 1, 0); cir.setReturnValue(true); }
			case InputConstants.KEY_E -> { PonderDebugCamera.move(0, 0, 1); cir.setReturnValue(true); }
			case InputConstants.KEY_Q -> { PonderDebugCamera.move(0, 0, -1); cir.setReturnValue(true); }
			case InputConstants.KEY_UP -> { PonderDebugCamera.look(0, -4); cir.setReturnValue(true); }
			case InputConstants.KEY_DOWN -> { PonderDebugCamera.look(0, 4); cir.setReturnValue(true); }
			case InputConstants.KEY_LEFT -> { PonderDebugCamera.look(-4, 0); cir.setReturnValue(true); }
			case InputConstants.KEY_RIGHT -> { PonderDebugCamera.look(4, 0); cir.setReturnValue(true); }
			default -> {
			}
		}
	}
}
