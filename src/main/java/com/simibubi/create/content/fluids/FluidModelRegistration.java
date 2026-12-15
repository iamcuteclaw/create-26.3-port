package com.simibubi.create.content.fluids;

import com.simibubi.create.AllFluids;
import com.simibubi.create.Create;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.FogEnvironment;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluid;

import org.joml.Vector3f;
import org.joml.Vector4f;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

@EventBusSubscriber(Dist.CLIENT)
public final class FluidModelRegistration {
	private FluidModelRegistration() {
	}

	public static TextureAtlasSprite getStillSprite(FluidState state) {
		return Minecraft.getInstance()
			.getModelManager()
			.getFluidStateModelSet()
			.get(state)
			.stillMaterial()
			.sprite();
	}

	public static TextureAtlasSprite getFlowingSprite(FluidState state) {
		return Minecraft.getInstance()
			.getModelManager()
			.getFluidStateModelSet()
			.get(state)
			.flowingMaterial()
			.sprite();
	}

	public static int getTintColor(FluidStack stack) {
		FluidState state = stack.getFluid().defaultFluidState();
		FluidType fluidType = stack.getFluid().getFluidType();
		if (fluidType instanceof AllFluids.TintedFluidType tinted)
			return tinted.getTintColor(stack);
		FluidModel model = Minecraft.getInstance()
			.getModelManager()
			.getFluidStateModelSet()
			.get(state);
		if (model.tintSource() instanceof FluidTintSource tintSource)
			return tintSource.color(state);
		return 0xffffffff;
	}

	@SubscribeEvent
	public static void registerFluidModels(RegisterFluidModelsEvent event) {
		// mc26.3: NeoForge does NOT build default FluidModels for custom fluids any more
		// (ClientHooks.gatherFluidModels only warns "Missing FluidModel" and falls back to the
		// missing model -> purple-black fluid quads). Register every Create fluid explicitly.
		register(event, AllFluids.HONEY.getSource(), AllFluids.HONEY.get(), "honey");
		register(event, AllFluids.CHOCOLATE.getSource(), AllFluids.CHOCOLATE.get(), "chocolate");
		register(event, AllFluids.POTION.get(), AllFluids.POTION.get().getFlowing(), "potion");
		register(event, AllFluids.TEA.get(), AllFluids.TEA.get().getFlowing(), "tea");
	}

	private static void register(RegisterFluidModelsEvent event, Fluid still, Fluid flowing, String name) {
		Material stillMaterial = new Material(Create.asResource("fluid/" + name + "_still"));
		Material flowingMaterial = new Material(Create.asResource("fluid/" + name + "_flow"));
		// Create fluids have no dedicated overlay texture; reuse the still one so material
		// validation passes (the overlay is only sampled while the player is submerged).
		FluidModel.Unbaked unbaked = new FluidModel.Unbaked(stillMaterial, flowingMaterial, stillMaterial,
			state -> {
				FluidType type = state.getFluidType();
				return type instanceof AllFluids.TintedFluidType tinted ? tinted.getTintColor(state)
					: 0xffffffff;
			});
		if (still == flowing)
			event.register(unbaked, still);
		else
			event.register(unbaked, still, flowing);
	}

	@SubscribeEvent
	public static void registerFluidTypeExtensions(RegisterClientExtensionsEvent event) {
		event.registerFluidType(fluidTypeExtensions(AllFluids.POTION.get().getFluidType()),
			AllFluids.POTION.get().getFluidType());
		event.registerFluidType(fluidTypeExtensions(AllFluids.HONEY.get().getFluidType()),
			AllFluids.HONEY.get().getFluidType());
		event.registerFluidType(fluidTypeExtensions(AllFluids.CHOCOLATE.get().getFluidType()),
			AllFluids.CHOCOLATE.get().getFluidType());
	}

	private static IClientFluidTypeExtensions fluidTypeExtensions(FluidType fluidType) {
		AllFluids.TintedFluidType tintedFluidType = (AllFluids.TintedFluidType) fluidType;
		return new IClientFluidTypeExtensions() {
			@Override
			public void modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance,
				float darkenWorldAmount, Vector4f fluidFogColor) {
				Vector3f customFogColor = tintedFluidType.getCustomFogColor();
				if (customFogColor != null)
					fluidFogColor.set(customFogColor.x, customFogColor.y, customFogColor.z, fluidFogColor.w);
			}

			@Override
			public void modifyFogRender(Camera camera, FogEnvironment environment, float renderDistance,
				float partialTick, FogData fogData) {
			float modifier = tintedFluidType.getFogDistanceModifier();
			if (modifier != 1f) {
				// TODO(mc26.3): Fog distances are now driven by FogData.
			}
		}
	};
	}
}
