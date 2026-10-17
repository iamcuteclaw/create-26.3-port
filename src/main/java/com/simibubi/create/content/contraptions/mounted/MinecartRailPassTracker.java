package com.simibubi.create.content.contraptions.mounted;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;

public final class MinecartRailPassTracker {
	private static final Map<AbstractMinecart, Passes> PASSES = new WeakHashMap<>();

	private MinecartRailPassTracker() {
	}

	public static boolean firstPass(AbstractMinecart cart, BlockPos pos, long gameTime) {
		synchronized (PASSES) {
			Passes passes = PASSES.computeIfAbsent(cart, $ -> new Passes(gameTime));
			if (passes.gameTime != gameTime) {
				passes.gameTime = gameTime;
				passes.positions.clear();
			}
			return passes.positions.add(pos.immutable());
		}
	}

	private static class Passes {
		private long gameTime;
		private final Set<BlockPos> positions = new HashSet<>();

		private Passes(long gameTime) {
			this.gameTime = gameTime;
		}
	}
}
