package com.simibubi.create;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.schematics.SchematicProcessor;

import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import org.jetbrains.annotations.ApiStatus.Internal;

public class AllStructureProcessorTypes {
	// mc26.3: the structure processor registry holds MapCodec<? extends StructureProcessor> directly
	private static final DeferredRegister<MapCodec<? extends StructureProcessor>> REGISTER = DeferredRegister
		.create(BuiltInRegistries.STRUCTURE_PROCESSOR, Create.ID);

	public static final DeferredHolder<MapCodec<? extends StructureProcessor>, MapCodec<SchematicProcessor>> SCHEMATIC = REGISTER
		.register("schematic", () -> SchematicProcessor.CODEC);

	@Internal
	public static void register(IEventBus modEventBus) {
		REGISTER.register(modEventBus);
	}
}
