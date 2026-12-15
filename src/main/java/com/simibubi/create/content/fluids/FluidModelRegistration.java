package com.simibubi.create.content.fluids;

import com.simibubi.create.AllFluids;
import com.simibubi.create.Create;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.FogEnvironment;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.material.FluidState;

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

	/**
	 * FluidModels are registered automatically by Registrate's FluidBuilder (CreateRegistrate passes
	 * the {@code fluid/<name>_still}/{@code fluid/<name>_flow} texture ids), so this event must stay
	 * empty - a second registration for the same fluid crashes with "Duplicate FluidModel
	 * registration". The sprites themselves are stitched into the block atlas via
	 * {@code assets/minecraft/atlases/blocks.json} (the {@code directory} sources REQUIRE a
	 * {@code prefix} key on 26.3 - without it the whole atlas definition fails to parse and every
	 * modded fluid renders with the missing sprite).
	 */
	@SubscribeEvent
	public static void registerFluidModels(RegisterFluidModelsEvent event) {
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
