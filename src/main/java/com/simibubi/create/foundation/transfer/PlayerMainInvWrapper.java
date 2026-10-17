package com.simibubi.create.foundation.transfer;

import net.minecraft.world.entity.player.Inventory;

/**
 * Exposes a player's inventory, with slots laid out the way the player sees them: 0-8 are the hotbar.
 */
public class PlayerMainInvWrapper extends InvWrapper {
	public PlayerMainInvWrapper(Inventory inventory) {
		super(inventory);
	}

	protected Inventory getPlayerInventory() {
		return (Inventory) getInventory();
	}
}
