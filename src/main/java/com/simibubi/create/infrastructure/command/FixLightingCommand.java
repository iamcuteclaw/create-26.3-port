package com.simibubi.create.infrastructure.command;

import net.minecraft.server.permissions.Permissions;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.ArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.config.NeoForgeClientConfig;

public class FixLightingCommand {
	static ArgumentBuilder<CommandSourceStack, ?> register() {
		return Commands.literal("fixLighting")
			.requires(cs -> true)
			.executes(ctx -> {
				NeoForgeClientConfig.INSTANCE.enhancedLighting.set(true);
				ClientHooks.reloadRenderer();

				ctx.getSource().sendSuccess(() -> Component.literal("NeoForge's experimental block rendering pipeline is now enabled."), true);
				return Command.SINGLE_SUCCESS;
			});
	}
}
