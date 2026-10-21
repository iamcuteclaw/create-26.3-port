package com.simibubi.create.content.kinetics.waterwheel;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.model.BakedModelHelper;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import it.unimi.dsi.fastutil.objects.Reference2ReferenceOpenHashMap;
import net.createmod.catnip.api.registry.RegisteredObjectsHelper;
import net.createmod.catnip.api.client.render.CachedBuffers;
import net.createmod.catnip.api.client.render.StitchedSprite;
import net.createmod.catnip.api.client.render.SuperBufferFactory;
import com.simibubi.create.foundation.render.CreateBuffer;
import com.simibubi.create.foundation.render.CreateBuffers;
import net.createmod.catnip.api.client.render.SuperByteBufferCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.model.data.ModelData;

public class WaterWheelRenderer<T extends WaterWheelBlockEntity> extends KineticBlockEntityRenderer<T> {
	public static final SuperByteBufferCache.Compartment<ModelKey> WATER_WHEEL = new SuperByteBufferCache.Compartment<>();

	public static final StitchedSprite OAK_PLANKS_TEMPLATE = new StitchedSprite(Identifier.withDefaultNamespace("block/oak_planks"));
	public static final StitchedSprite OAK_LOG_TEMPLATE = new StitchedSprite(Identifier.withDefaultNamespace("block/oak_log"));
	public static final StitchedSprite OAK_LOG_TOP_TEMPLATE = new StitchedSprite(Identifier.withDefaultNamespace("block/oak_log_top"));

	protected final boolean large;

	public WaterWheelRenderer(Context context, boolean large) {
		super(context);
		this.large = large;
	}

	public static <T extends WaterWheelBlockEntity> WaterWheelRenderer<T> standard(Context context) {
		return new WaterWheelRenderer<>(context, false);
	}

	public static <T extends WaterWheelBlockEntity> WaterWheelRenderer<T> large(Context context) {
		return new WaterWheelRenderer<>(context, true);
	}

	/** 一次性诊断：确认小水车走的是 BER 还是 Flywheel visual（影响"走路晃动不跟随"的排查）。 */
	private static boolean create$loggedPath;

	@Override
	protected void renderSafe(T be, float partialTicks, PoseStack ms,
							  com.simibubi.create.foundation.render.DeferredBufferSource buffer, int light,
							  int overlay) {
		if (!large && !create$loggedPath) {
			create$loggedPath = true;
			com.simibubi.create.Create.LOGGER.info("[waterwheel] small wheel BER renderSafe, visuals={}",
				dev.engine_room.flywheel.api.visualization.VisualizationManager.supportsVisualization(be.getLevel()));
		}
		super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
	}

	@Override
	protected CreateBuffer getRotatedModel(T be, BlockState state) {
		ModelKey key = new ModelKey(large, state, be.material);
		// mc26.3: SuperByteBufferCache#get now yields a raw SuperByteBuffer, wrap it into a CreateBuffer
		return CreateBuffers.wrap(SuperByteBufferCache.getInstance().get(WATER_WHEEL, key, () -> {
			BlockStateModel model = generateModel(key);
			BlockState state1 = key.state();
			Direction dir;
			if (key.large()) {
				dir = Direction.fromAxisAndDirection(state1.getValue(LargeWaterWheelBlock.AXIS), AxisDirection.POSITIVE);
			} else {
				dir = state1.getValue(WaterWheelBlock.FACING);
			}
			PoseStack transform = CachedBuffers.rotateToFaceVertical(dir).get();
			return SuperBufferFactory.getInstance()
				.createForBlock(model, Blocks.AIR.defaultBlockState(), transform);
		}));
	}

	public static BlockStateModel generateModel(ModelKey key) {
		return generateModel(Variant.of(key.large(), key.state()), key.material());
	}

	public static BlockStateModel generateModel(Variant variant, BlockState material) {
		return generateModel(variant.model(), material);
	}

	public static BlockStateModel generateModel(BlockStateModel template, BlockState planksBlockState) {
		Block planksBlock = planksBlockState.getBlock();
		Identifier id = RegisteredObjectsHelper.getKeyOrThrow(planksBlock);
		String wood = plankStateToWoodName(planksBlockState);

		if (wood == null)
			return BakedModelHelper.generateModel(template, sprite -> null);

		String namespace = id.getNamespace();
		BlockState logBlockState = getLogBlockState(namespace, wood);

		Map<TextureAtlasSprite, TextureAtlasSprite> map = new Reference2ReferenceOpenHashMap<>();
		map.put(OAK_PLANKS_TEMPLATE.get(), getSpriteOnSide(planksBlockState, Direction.UP));
		map.put(OAK_LOG_TEMPLATE.get(), getSpriteOnSide(logBlockState, Direction.SOUTH));
		map.put(OAK_LOG_TOP_TEMPLATE.get(), getSpriteOnSide(logBlockState, Direction.UP));

		return BakedModelHelper.generateModel(template, map::get);
	}

	@Nullable
	private static String plankStateToWoodName(BlockState planksBlockState) {
		Block planksBlock = planksBlockState.getBlock();
		Identifier id = RegisteredObjectsHelper.getKeyOrThrow(planksBlock);
		String path = id.getPath();

		if (path.endsWith("_planks")) // Covers most wood types
			return (path.startsWith("archwood") ? "blue_" : "") + path.substring(0, path.length() - 7);

		if (path.contains("wood/planks/")) // TerraFirmaCraft
			return path.substring(12);

		return null;
	}

	private static final String[] LOG_LOCATIONS = new String[] {

		"x_log", "x_stem", "x_block", // Covers most wood types
		"wood/log/x" // TerraFirmaCraft

	};

	private static BlockState getLogBlockState(String namespace, String wood) {
		for (String location : LOG_LOCATIONS) {
			// mc26.3: Registry#getHolder(ResourceKey) is gone, getOptional returns the value directly
			Optional<BlockState> state =
				BuiltInRegistries.BLOCK.getOptional(ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(namespace, location.replace("x", wood))))
					.map(Block::defaultBlockState);
			if (state.isPresent())
				return state.get();
		}
		return Blocks.OAK_LOG.defaultBlockState();
	}

	private static TextureAtlasSprite getSpriteOnSide(BlockState state, Direction side) {
		BlockStateModel model = Minecraft.getInstance()
			.getModelManager()
			.getBlockStateModelSet()
			.get(state);
		if (model == null)
			return null;
		RandomSource random = RandomSource.create();
		List<BlockStateModelPart> parts = new java.util.ArrayList<>();
		random.setSeed(42L);
		model.collectParts(random, parts);
		for (BlockStateModelPart part : parts) {
			List<BakedQuad> quads = part.getQuads(side);
			if (!quads.isEmpty())
				return com.simibubi.create.foundation.model.BakedQuadHelper.getSprite(quads.get(0));
		}
		random.setSeed(42L);
		for (BlockStateModelPart part : parts) {
			for (BakedQuad quad : part.getQuads(null)) {
				if (quad.direction() == side)
					return com.simibubi.create.foundation.model.BakedQuadHelper.getSprite(quad);
			}
		}
		return model.particleMaterial()
			.sprite();
	}

	public enum Variant {
		SMALL(AllPartialModels.WATER_WHEEL),
		LARGE(AllPartialModels.LARGE_WATER_WHEEL),
		LARGE_EXTENSION(AllPartialModels.LARGE_WATER_WHEEL_EXTENSION),
		;

		private final PartialModel partial;

		Variant(PartialModel partial) {
			this.partial = partial;
		}

		public BlockStateModel model() {
			return partial.get();
		}

		public static Variant of(boolean large, BlockState blockState) {
			if (large) {
				boolean extension = blockState.getValue(LargeWaterWheelBlock.EXTENSION);
				if (extension) {
					return LARGE_EXTENSION;
				} else {
					return LARGE;
				}
			} else {
				return SMALL;
			}
		}
	}

	public record ModelKey(boolean large, BlockState state, BlockState material) {
	}
}
