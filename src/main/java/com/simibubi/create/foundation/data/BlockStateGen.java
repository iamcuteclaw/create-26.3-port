package com.simibubi.create.foundation.data;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

import org.apache.commons.lang3.tuple.Pair;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.simibubi.create.Create;
import com.simibubi.create.content.contraptions.chassis.LinearChassisBlock;
import com.simibubi.create.content.contraptions.chassis.RadialChassisBlock;
import com.simibubi.create.content.contraptions.mounted.CartAssembleRailType;
import com.simibubi.create.content.contraptions.mounted.CartAssemblerBlock;
import com.simibubi.create.content.decoration.slidingDoor.SlidingDoorBlock;
import com.simibubi.create.content.decoration.steamWhistle.WhistleBlock.WhistleSize;
import com.simibubi.create.content.decoration.steamWhistle.WhistleExtenderBlock;
import com.simibubi.create.content.decoration.steamWhistle.WhistleExtenderBlock.WhistleExtenderShape;
import com.simibubi.create.content.fluids.pipes.EncasedPipeBlock;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;

import net.createmod.catnip.api.data.Iterate;
import net.createmod.catnip.api.math.Pointing;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.ConditionBuilder;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;

/**
 * Blockstate/model data generators for Create blocks, targeting the 26.3 model data API.
 *
 * <p>26.3 replaced the old NeoForge {@code MultiVariant}/{@code ConfiguredModel}/{@code VariantBlockStateBuilder}
 * API with {@link MultiVariant} + {@link VariantMutator} and a set of {@code BlockModelDefinitionGenerator}
 * implementations. The public surface of this class mirrors the old one so that registration code in
 * {@code AllBlocks} and the various {@code *Generator} classes stays readable.
 */
public class BlockStateGen {

	// ------------------------------------------------------------------------------------------
	// Model references and rotations
	// ------------------------------------------------------------------------------------------

	/** Wraps an already existing model file into a {@link MultiVariant}. */
	public static MultiVariant existing(RegistrateBlockModelGenerator prov, Identifier model) {
		return BlockModelGenerators.plainVariant(model);
	}

	public static MultiVariant existing(RegistrateBlockModelGenerator prov, String path) {
		return BlockModelGenerators.plainVariant(prov.modLoc(path));
	}

	/** Starts a new model draft named {@code name} (a {@code block/} prefix is added when missing). */
	public static ModelDraft model(RegistrateBlockModelGenerator prov, String name) {
		return new ModelDraft(prov, name);
	}

	/** Creates a plain {@code cube_all} model and returns the variant referencing it. */
	public static MultiVariant cubeAll(RegistrateBlockModelGenerator prov, String name, Identifier texture) {
		return BlockModelGenerators.plainVariant(ModelTemplates.CUBE_ALL.create(loc(prov, name),
			TextureMapping.cube(new Material(texture)), prov.modelOutput));
	}

	private static Identifier loc(RegistrateBlockModelGenerator prov, String name) {
		if (name.contains(":"))
			return Identifier.parse(name);
		return name.contains("/") ? prov.modLoc(name) : prov.modLoc("block/" + name);
	}

	public static MultiVariant rotate(MultiVariant variant, int xRot, int yRot) {
		return rotate(variant, xRot, yRot, false);
	}

	public static MultiVariant rotateY(MultiVariant variant, int yRot) {
		return variant.with(yMutator(yRot));
	}

	public static MultiVariant rotateX(MultiVariant variant, int xRot) {
		return variant.with(xMutator(xRot));
	}

	/** Starts a new multipart condition builder. */
	public static ConditionBuilder condition(RegistrateBlockModelGenerator prov) {
		return BlockModelGenerators.condition();
	}

	public static MultiVariant rotate(MultiVariant variant, int xRot, int yRot, boolean uvLock) {
		VariantMutator mutator = xMutator(xRot).then(yMutator(yRot));
		if (uvLock)
			mutator = mutator.then(BlockModelGenerators.UV_LOCK);
		return variant.with(mutator);
	}

	private static VariantMutator xMutator(int degrees) {
		return switch (normalize(degrees)) {
			case 0 -> BlockModelGenerators.NOP;
			case 90 -> BlockModelGenerators.X_ROT_90;
			case 180 -> BlockModelGenerators.X_ROT_180;
			case 270 -> BlockModelGenerators.X_ROT_270;
			default -> throw new IllegalArgumentException("Unsupported x rotation: " + degrees);
		};
	}

	private static VariantMutator yMutator(int degrees) {
		return switch (normalize(degrees)) {
			case 0 -> BlockModelGenerators.NOP;
			case 90 -> BlockModelGenerators.Y_ROT_90;
			case 180 -> BlockModelGenerators.Y_ROT_180;
			case 270 -> BlockModelGenerators.Y_ROT_270;
			default -> throw new IllegalArgumentException("Unsupported y rotation: " + degrees);
		};
	}

	private static int normalize(int degrees) {
		int d = degrees % 360;
		return d < 0 ? d + 360 : d;
	}

	// ------------------------------------------------------------------------------------------
	// State emitting helpers
	// ------------------------------------------------------------------------------------------

	public static void simple(RegistrateBlockModelGenerator prov, Block block, MultiVariant variant) {
		prov.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, variant));
	}

	/**
	 * Emits one variant per block state, mirroring the old {@code forAllStatesExcept}.
	 *
	 * <p>Every property is enumerated so that the resulting dispatcher covers all states; properties listed in
	 * {@code ignored} keep their default value while computing the model, which is what the old
	 * {@code forAllStatesExcept} did by dropping them from the selector.
	 */
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public static void variants(RegistrateBlockModelGenerator prov, Block block,
		Function<BlockState, MultiVariant> modelFunc, Property<?>... ignored) {
		StateDefinition<Block, BlockState> definition = block.getStateDefinition();
		List<Property<?>> properties = new ArrayList<>(definition.getProperties());
		Set<Property<?>> skipped = new HashSet<>(Arrays.asList(ignored));

		if (properties.isEmpty()) {
			simple(prov, block, modelFunc.apply(definition.any()));
			return;
		}

		// Dispatch only over the properties that actually vary. The ignored ones stay at their
		// default in the selector (`*`), which is what the old forAllStatesExcept produced - and it
		// matters because PropertyDispatch only has arities up to 5, so counting the ignored ones
		// would push a 6-property block (a door with WATERLOGGED) over the limit for no reason.
		List<Property<?>> active = new ArrayList<>(properties);
		active.removeAll(skipped);

		if (active.isEmpty()) {
			simple(prov, block, modelFunc.apply(definition.any()));
			return;
		}

		StateBuilder states = new StateBuilder(definition, active);

		PropertyDispatch dispatch;
		switch (active.size()) {
			case 1 -> dispatch = select1(active.get(0), states, modelFunc);
			case 2 -> dispatch = select2(active.get(0), active.get(1), states, modelFunc);
			case 3 -> dispatch = select3(active.get(0), active.get(1), active.get(2), states, modelFunc);
			case 4 -> dispatch = select4(active.get(0), active.get(1), active.get(2), active.get(3), states, modelFunc);
			case 5 -> dispatch = select5(active.get(0), active.get(1), active.get(2), active.get(3),
				active.get(4), states, modelFunc);
			default -> throw new IllegalStateException(
				"Block " + block + " has too many varying properties (" + active.size() + ") for variant dispatch");
		}
		prov.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with((PropertyDispatch<MultiVariant>) dispatch));
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	private static PropertyDispatch<MultiVariant> select1(Property<?> p0, StateBuilder states,
		Function<BlockState, MultiVariant> modelFunc) {
		return PropertyDispatch.initial((Property) p0)
			.generate((v0) -> modelFunc.apply(states.of(v0)));
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	private static PropertyDispatch<MultiVariant> select2(Property<?> p0, Property<?> p1, StateBuilder states,
		Function<BlockState, MultiVariant> modelFunc) {
		return PropertyDispatch.initial((Property) p0, (Property) p1)
			.generate((v0, v1) -> modelFunc.apply(states.of(v0, v1)));
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	private static PropertyDispatch<MultiVariant> select3(Property<?> p0, Property<?> p1, Property<?> p2,
		StateBuilder states, Function<BlockState, MultiVariant> modelFunc) {
		return PropertyDispatch.initial((Property) p0, (Property) p1, (Property) p2)
			.generate((v0, v1, v2) -> modelFunc.apply(states.of(v0, v1, v2)));
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	private static PropertyDispatch<MultiVariant> select4(Property<?> p0, Property<?> p1, Property<?> p2,
		Property<?> p3, StateBuilder states, Function<BlockState, MultiVariant> modelFunc) {
		return PropertyDispatch.initial((Property) p0, (Property) p1, (Property) p2, (Property) p3)
			.generate((v0, v1, v2, v3) -> modelFunc.apply(states.of(v0, v1, v2, v3)));
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	private static PropertyDispatch<MultiVariant> select5(Property<?> p0, Property<?> p1, Property<?> p2,
		Property<?> p3, Property<?> p4, StateBuilder states, Function<BlockState, MultiVariant> modelFunc) {
		return PropertyDispatch.initial((Property) p0, (Property) p1, (Property) p2, (Property) p3, (Property) p4)
			.generate((v0, v1, v2, v3, v4) -> modelFunc.apply(states.of(v0, v1, v2, v3, v4)));
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	private record StateBuilder(StateDefinition<Block, BlockState> definition, List<Property<?>> active) {

		/**
		 * Builds the state for one dispatch combination. {@code values} lines up with the active
		 * property list, so any property the dispatch does not cover keeps the state default - which
		 * is exactly what the selector's {@code *} means for the model lookup.
		 */
		BlockState of(Object... values) {
			BlockState state = definition.any();
			for (int i = 0; i < active.size(); i++) {
				Property property = active.get(i);
				state = state.setValue(property, (Comparable) values[i]);
			}
			return state;
		}
	}

	public static MultiPartGenerator multipart(RegistrateBlockModelGenerator prov, Block block) {
		return MultiPartGenerator.multiPart(block);
	}

	public static void accept(RegistrateBlockModelGenerator prov, Block block, MultiPartGenerator generator) {
		prov.blockStateOutput.accept(generator);
	}

	/** Entry point mirroring the removed {@code BlockStateGen.models(prov)}. */
	public static ModelProvider models(RegistrateBlockModelGenerator prov) {
		return new ModelProvider(prov);
	}

	public static void simple(RegistrateBlockModelGenerator prov, Block block, ModelDraft draft) {
		simple(prov, block, draft.build());
	}

	public static void horizontal(RegistrateBlockModelGenerator prov, Block block, MultiVariant variant) {
		horizontal(prov, block, variant, 0);
	}

	public static void horizontal(RegistrateBlockModelGenerator prov, Block block, ModelDraft draft) {
		horizontal(prov, block, draft.build());
	}

	public static void horizontal(RegistrateBlockModelGenerator prov, Block block, MultiVariant variant,
		int angleOffset) {
		variants(prov, block, state -> {
			Direction dir = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
			return rotate(variant, 0, (((int) dir.toYRot()) + angleOffset) % 360);
		});
	}

	public static void horizontal(RegistrateBlockModelGenerator prov, Block block,
		Function<BlockState, MultiVariant> modelFunc) {
		horizontal(prov, block, modelFunc, 0);
	}

	public static void horizontal(RegistrateBlockModelGenerator prov, Block block,
		Function<BlockState, MultiVariant> modelFunc, int angleOffset) {
		variants(prov, block, state -> {
			Direction dir = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
			return rotate(modelFunc.apply(state), 0, (((int) dir.toYRot()) + angleOffset) % 360);
		});
	}

	public static void directional(RegistrateBlockModelGenerator prov, Block block, MultiVariant variant) {
		directional(prov, block, state -> variant);
	}

	public static void directional(RegistrateBlockModelGenerator prov, Block block, ModelDraft draft) {
		directional(prov, block, draft.build());
	}

	public static void directional(RegistrateBlockModelGenerator prov, Block block,
		Function<BlockState, MultiVariant> modelFunc) {
		variants(prov, block, state -> {
			Direction dir = state.getValue(BlockStateProperties.FACING);
			int xRot = dir == Direction.DOWN ? 180 : dir.getAxis()
				.isHorizontal() ? 90 : 0;
			int yRot = dir.getAxis()
				.isVertical() ? 0 : (((int) dir.toYRot()) + 180) % 360;
			return rotate(modelFunc.apply(state), xRot, yRot);
		});
	}

	public static void horizontalFace(RegistrateBlockModelGenerator prov, Block block, MultiVariant variant) {
		horizontalFace(prov, block, state -> variant);
	}

	/** Variant-selecting overload, for models whose base variant depends on the block state. */
	public static void horizontalFace(RegistrateBlockModelGenerator prov, Block block,
		Function<BlockState, MultiVariant> variantFunc) {
		variants(prov, block, state -> {
			Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
			AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
			int xRot = switch (face) {
				case FLOOR -> 0;
				case WALL -> 90;
				case CEILING -> 180;
			};
			int yRot = (int) facing.toYRot();
			if (face == AttachFace.CEILING)
				yRot += 180;
			return rotate(variantFunc.apply(state), xRot, yRot % 360);
		});
	}

	public static void horizontalFace(RegistrateBlockModelGenerator prov, Block block, ModelDraft draft) {
		horizontalFace(prov, block, draft.build());
	}

	public static void axis(RegistrateBlockModelGenerator prov, Block block, MultiVariant variant) {
		axis(prov, block, variant, true);
	}

	public static void axis(RegistrateBlockModelGenerator prov, Block block, ModelDraft draft) {
		axis(prov, block, draft.build(), true);
	}

	public static void axis(RegistrateBlockModelGenerator prov, Block block, MultiVariant variant, boolean uvLock) {
		variants(prov, block, state -> {
			Axis axis = state.getValue(BlockStateProperties.AXIS);
			int xRot = axis == Axis.Y ? 0 : 90;
			int yRot = axis == Axis.X ? 90 : 0;
			return rotate(variant, xRot, yRot, uvLock);
		});
	}

	// ------------------------------------------------------------------------------------------
	// Provider factories
	// ------------------------------------------------------------------------------------------

	public static <T extends Block> NonNullBiConsumer<DataGenContext<Block, T>, RegistrateBlockModelGenerator> axisBlockProvider(
		boolean customItem) {
		return (c, p) -> axisBlock(c, p, getBlockModel(customItem, c, p));
	}

	public static <T extends Block> NonNullBiConsumer<DataGenContext<Block, T>, RegistrateBlockModelGenerator> directionalBlockProvider(
		boolean customItem) {
		return (c, p) -> directionalBlock(c, p, getBlockModel(customItem, c, p));
	}

	public static <T extends Block> NonNullBiConsumer<DataGenContext<Block, T>, RegistrateBlockModelGenerator> directionalBlockProviderIgnoresWaterlogged(
		boolean customItem) {
		return (c, p) -> directionalBlockIgnoresWaterlogged(c, p, getBlockModel(customItem, c, p));
	}

	public static <T extends Block> NonNullBiConsumer<DataGenContext<Block, T>, RegistrateBlockModelGenerator> horizontalBlockProvider(
		boolean customItem) {
		return (c, p) -> horizontalBlock(c, p, getBlockModel(customItem, c, p));
	}

	public static <T extends Block> NonNullBiConsumer<DataGenContext<Block, T>, RegistrateBlockModelGenerator> horizontalAxisBlockProvider(
		boolean customItem) {
		return (c, p) -> horizontalAxisBlock(c, p, getBlockModel(customItem, c, p));
	}

	public static <T extends Block> NonNullBiConsumer<DataGenContext<Block, T>, RegistrateBlockModelGenerator> simpleCubeAll(
		String path) {
		return (c, p) -> simple(p, c.get(), cubeAll(p, c.getName(), p.modLoc("block/" + path)));
	}

	public static <T extends DirectionalAxisKineticBlock> NonNullBiConsumer<DataGenContext<Block, T>, RegistrateBlockModelGenerator> directionalAxisBlockProvider() {
		return (c, p) -> directionalAxisBlock(c, p, ($, vertical) -> existing(p,
			"block/" + c.getName() + "/" + (vertical ? "vertical" : "horizontal")));
	}

	public static <T extends Block> NonNullBiConsumer<DataGenContext<Block, T>, RegistrateBlockModelGenerator> horizontalWheelProvider(
		boolean customItem) {
		return (c, p) -> horizontalWheel(c, p, getBlockModel(customItem, c, p));
	}

	// ------------------------------------------------------------------------------------------
	// Utility
	// ------------------------------------------------------------------------------------------

	private static <T extends Block> Function<BlockState, MultiVariant> getBlockModel(boolean customItem,
		DataGenContext<Block, T> c, RegistrateBlockModelGenerator p) {
		return $ -> customItem ? AssetLookup.partialBaseModel(c, p) : AssetLookup.standardModel(c, p);
	}

	// ------------------------------------------------------------------------------------------
	// Generators
	// ------------------------------------------------------------------------------------------

	public static <T extends Block> void directionalBlockIgnoresWaterlogged(DataGenContext<Block, T> ctx,
		RegistrateBlockModelGenerator prov, Function<BlockState, MultiVariant> modelFunc) {
		variants(prov, ctx.getEntry(), state -> {
			Direction dir = state.getValue(BlockStateProperties.FACING);
			MultiVariant model = modelFunc.apply(state);
			int xRot = dir == Direction.DOWN ? 180 : dir.getAxis()
				.isHorizontal() ? 90 : 0;
			int yRot = dir.getAxis()
				.isVertical() ? 0 : (((int) dir.toYRot()) + 180) % 360;
			return rotate(model, xRot, yRot);
		}, BlockStateProperties.WATERLOGGED);
	}

	public static <T extends Block> void directionalBlock(DataGenContext<Block, T> ctx,
		RegistrateBlockModelGenerator prov, Function<BlockState, MultiVariant> modelFunc) {
		directionalBlockIgnoresWaterlogged(ctx, prov, modelFunc);
	}

	public static <T extends Block> void horizontalBlock(DataGenContext<Block, T> ctx,
		RegistrateBlockModelGenerator prov, Function<BlockState, MultiVariant> modelFunc) {
		variants(prov, ctx.getEntry(), state -> {
			Direction dir = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
			return rotate(modelFunc.apply(state), 0, (int) dir.toYRot());
		}, BlockStateProperties.WATERLOGGED);
	}

	public static <T extends Block> void axisBlock(DataGenContext<Block, T> ctx, RegistrateBlockModelGenerator prov,
		Function<BlockState, MultiVariant> modelFunc) {
		axisBlock(ctx, prov, modelFunc, false);
	}

	public static <T extends Block> void axisBlock(DataGenContext<Block, T> ctx, RegistrateBlockModelGenerator prov,
		Function<BlockState, MultiVariant> modelFunc, boolean uvLock) {
		variants(prov, ctx.getEntry(), state -> {
			Axis axis = state.getValue(BlockStateProperties.AXIS);
			int xRot = axis == Axis.Y ? 0 : 90;
			int yRot = axis == Axis.X ? 90 : axis == Axis.Z ? 180 : 0;
			return rotate(modelFunc.apply(state), xRot, yRot, uvLock);
		}, BlockStateProperties.WATERLOGGED);
	}

	public static <T extends Block> void simpleBlock(DataGenContext<Block, T> ctx, RegistrateBlockModelGenerator prov,
		Function<BlockState, MultiVariant> modelFunc) {
		variants(prov, ctx.getEntry(), modelFunc, BlockStateProperties.WATERLOGGED);
	}

	public static <T extends Block> void horizontalAxisBlock(DataGenContext<Block, T> ctx,
		RegistrateBlockModelGenerator prov, Function<BlockState, MultiVariant> modelFunc) {
		variants(prov, ctx.getEntry(), state -> {
			Axis axis = state.getValue(BlockStateProperties.HORIZONTAL_AXIS);
			return rotate(modelFunc.apply(state), 0, axis == Axis.X ? 90 : 0);
		});
	}

	public static <T extends DirectionalAxisKineticBlock> void directionalAxisBlock(DataGenContext<Block, T> ctx,
		RegistrateBlockModelGenerator prov, BiFunction<BlockState, Boolean, MultiVariant> modelFunc) {
		variants(prov, ctx.getEntry(), state -> {
			boolean alongFirst = state.getValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE);
			Direction direction = state.getValue(DirectionalAxisKineticBlock.FACING);
			boolean vertical = direction.getAxis()
				.isHorizontal() && (direction.getAxis() == Axis.X) == alongFirst;
			int xRot = direction == Direction.DOWN ? 270 : direction == Direction.UP ? 90 : 0;
			int yRot = direction.getAxis()
				.isVertical() ? alongFirst ? 0 : 90 : (int) direction.toYRot();
			return rotate(modelFunc.apply(state, vertical), xRot, yRot);
		});
	}

	public static <T extends Block> void horizontalWheel(DataGenContext<Block, T> ctx,
		RegistrateBlockModelGenerator prov, Function<BlockState, MultiVariant> modelFunc) {
		variants(prov, ctx.getEntry(), state -> rotate(modelFunc.apply(state), 90,
			((int) state.getValue(BlockStateProperties.HORIZONTAL_FACING)
				.toYRot() + 180) % 360));
	}

	public static <T extends Block> void cubeAll(DataGenContext<Block, T> ctx, RegistrateBlockModelGenerator prov,
		String textureSubDir) {
		cubeAll(ctx, prov, textureSubDir, ctx.getName());
	}

	public static <T extends Block> void cubeAll(DataGenContext<Block, T> ctx, RegistrateBlockModelGenerator prov,
		String textureSubDir, String name) {
		simple(prov, ctx.get(), cubeAll(prov, ctx.getName(), prov.modLoc("block/" + textureSubDir + name)));
	}

	public static NonNullBiConsumer<DataGenContext<Block, CartAssemblerBlock>, RegistrateBlockModelGenerator> cartAssembler() {
		return (c, p) -> variants(p, c.get(), state -> {
			CartAssembleRailType type = state.getValue(CartAssemblerBlock.RAIL_TYPE);
			Boolean powered = state.getValue(CartAssemblerBlock.POWERED);
			Boolean backwards = state.getValue(CartAssemblerBlock.BACKWARDS);
			RailShape shape = state.getValue(CartAssemblerBlock.RAIL_SHAPE);

			int yRotation = shape == RailShape.EAST_WEST ? 270 : 0;
			if (backwards)
				yRotation += 180;

			MultiVariant model = existing(p, "block/" + c.getName() + "/block_" + type.getSerializedName()
				+ (powered ? "_powered" : ""));
			return rotate(model, 0, yRotation % 360);
		});
	}

	public static NonNullBiConsumer<DataGenContext<Block, BlazeBurnerBlock>, RegistrateBlockModelGenerator> blazeHeater() {
		return (c, p) -> simple(p, c.get(), existing(p, "block/" + c.getName() + "/block"));
	}

	public static <B extends LinearChassisBlock> NonNullBiConsumer<DataGenContext<Block, B>, RegistrateBlockModelGenerator> linearChassis() {
		return (c, p) -> {
			Identifier side = p.modLoc("block/" + c.getName() + "_side");
			Identifier top = p.modLoc("block/linear_chassis_end");
			Identifier topSticky = p.modLoc("block/linear_chassis_end_sticky");

			List<MultiVariant> models = new ArrayList<>(4);
			for (boolean isTopSticky : Iterate.trueAndFalse)
				for (boolean isBottomSticky : Iterate.trueAndFalse)
					models.add(model(p, c.getName() + (isTopSticky ? "_top" : "") + (isBottomSticky ? "_bottom" : ""))
						.parent("block/cube_bottom_top")
						.texture(TextureSlot.SIDE, side)
						.texture(TextureSlot.BOTTOM, isBottomSticky ? topSticky : top)
						.texture(TextureSlot.TOP, isTopSticky ? topSticky : top)
						.build());
			BiFunction<Boolean, Boolean, MultiVariant> modelFunc = (t, b) -> models.get((t ? 0 : 2) + (b ? 0 : 1));

			axisBlock(c, p, state -> modelFunc.apply(state.getValue(LinearChassisBlock.STICKY_TOP),
				state.getValue(LinearChassisBlock.STICKY_BOTTOM)));
		};
	}

	public static <B extends RadialChassisBlock> NonNullBiConsumer<DataGenContext<Block, B>, RegistrateBlockModelGenerator> radialChassis() {
		return (c, p) -> {
			String path = "block/" + c.getName();
			Identifier side = p.modLoc(path + "_side");
			Identifier sideSticky = p.modLoc(path + "_side_sticky");

			String templateModelPath = "block/radial_chassis";
			MultiVariant base = existing(p, templateModelPath + "/base");
			List<MultiVariant> faces = new ArrayList<>(3);
			List<MultiVariant> stickyFaces = new ArrayList<>(3);

			for (Axis axis : Iterate.axes) {
				String suffix = "side_" + axis.getSerializedName();
				faces.add(model(p, "block/" + c.getName() + "_" + suffix)
					.parent(p.modLoc(templateModelPath + "/" + suffix))
					.texture("side", side)
					// mc26.3：particle 引用必须能在本模型里解析（父模型的 particle 不一定被继承）
					.texture("particle", side)
					.build());
			}
			for (Axis axis : Iterate.axes) {
				String suffix = "side_" + axis.getSerializedName();
				stickyFaces.add(model(p, "block/" + c.getName() + "_" + suffix + "_sticky")
					.parent(p.modLoc(templateModelPath + "/" + suffix))
					.texture("side", sideSticky)
					.texture("particle", sideSticky)
					.build());
			}

			MultiPartGenerator builder = multipart(p, c.get());
			BlockState propertyGetter = c.get()
				.defaultBlockState()
				.setValue(RadialChassisBlock.AXIS, Axis.Y);

			for (Axis axis : Iterate.axes)
				builder = builder.with(BlockModelGenerators.condition()
					.term(RadialChassisBlock.AXIS, axis),
					rotate(base, axis != Axis.Y ? 90 : 0, axis != Axis.X ? 0 : 90));

			for (Direction face : Iterate.horizontalDirections) {
				for (boolean sticky : Iterate.trueAndFalse) {
					for (Axis axis : Iterate.axes) {
						int horizontalAngle = (int) (face.toYRot());
						int index = axis.ordinal();
						int xRot = 0;
						int yRot = 0;

						if (axis == Axis.X)
							xRot = -horizontalAngle + 180;
						if (axis == Axis.Y)
							yRot = horizontalAngle;
						if (axis == Axis.Z) {
							yRot = -horizontalAngle + 270;

							// blockstates can't have zRot, so here we are
							if (face.getAxis() == Axis.Z) {
								index = 0;
								xRot = horizontalAngle + 180;
								yRot = 90;
							}
						}

						builder = builder.with(BlockModelGenerators.condition()
							.term(RadialChassisBlock.AXIS, axis)
							.term(c.get()
								.getGlueableSide(propertyGetter, face), sticky),
							rotate((sticky ? stickyFaces : faces).get(index), (xRot + 360) % 360, (yRot + 360) % 360));
					}
				}
			}
			accept(p, c.get(), builder);
		};
	}

	public static <P extends Block> NonNullBiConsumer<DataGenContext<Block, P>, RegistrateBlockModelGenerator> naturalStoneTypeBlock(
		String type) {
		return (c, p) -> {
			Variant[] variants = new Variant[4];
			for (int i = 0; i < variants.length; i++)
				variants[i] = BlockModelGenerators.plainModel(ModelTemplates.CUBE_ALL.create(
					p.modLoc("block/palettes/stone_types/natural/" + type + "_" + i),
					TextureMapping.cube(new Material(p.modLoc("block/palettes/stone_types/natural/" + type + "_" + i))),
					p.modelOutput));
			simple(p, c.get(), BlockModelGenerators.variants(variants));
		};
	}

	public static <P extends EncasedPipeBlock> NonNullBiConsumer<DataGenContext<Block, P>, RegistrateBlockModelGenerator> encasedPipe() {
		return (c, p) -> {
			MultiVariant open = AssetLookup.partialBaseModel(c, p, "open");
			MultiVariant flat = AssetLookup.partialBaseModel(c, p, "flat");
			MultiPartGenerator builder = multipart(p, c.get());
			for (boolean flatPass : Iterate.trueAndFalse)
				for (Direction d : Iterate.directions) {
					int verticalAngle = d == Direction.UP ? 90 : d == Direction.DOWN ? -90 : 0;
					builder = builder.with(BlockModelGenerators.condition()
						.term(EncasedPipeBlock.FACING_TO_PROPERTY_MAP.get(d), !flatPass),
						rotate(flatPass ? flat : open, verticalAngle,
							(int) (d.toYRot() + (d.getAxis()
								.isVertical() ? 90 : 0)) % 360));
				}
			accept(p, c.get(), builder);
		};
	}

	public static <P extends TrapDoorBlock> NonNullBiConsumer<DataGenContext<Block, P>, RegistrateBlockModelGenerator> uvLockedTrapdoorBlock(
		P block, MultiVariant bottom, MultiVariant top, MultiVariant open) {
		return (c, p) -> variants(p, block, state -> {
			int yRot = ((int) state.getValue(TrapDoorBlock.FACING)
				.toYRot()) + 180;
			boolean isOpen = state.getValue(TrapDoorBlock.OPEN);
			if (!isOpen)
				yRot = 0;
			yRot %= 360;
			MultiVariant model = isOpen ? open : state.getValue(TrapDoorBlock.HALF) == Half.TOP ? top : bottom;
			return rotate(model, 0, yRot, !isOpen);
		}, TrapDoorBlock.POWERED, TrapDoorBlock.WATERLOGGED);
	}

	/**
	 * Orientable (iron-style) trapdoor: same geometry as {@link #uvLockedTrapdoorBlock} but never UV-locks, matching
	 * the old Registrate {@code trapdoorBlock(block, bottom, top, open, true)} behaviour.
	 */
	public static <P extends TrapDoorBlock> NonNullBiConsumer<DataGenContext<Block, P>, RegistrateBlockModelGenerator> orientableTrapdoorBlock(
		P block, MultiVariant bottom, MultiVariant top, MultiVariant open) {
		return (c, p) -> variants(p, block, state -> {
			int yRot = ((int) state.getValue(TrapDoorBlock.FACING)
				.toYRot()) + 180;
			boolean isOpen = state.getValue(TrapDoorBlock.OPEN);
			if (!isOpen)
				yRot = 0;
			yRot %= 360;
			MultiVariant model = isOpen ? open : state.getValue(TrapDoorBlock.HALF) == Half.TOP ? top : bottom;
			return rotate(model, 0, yRot, false);
		}, TrapDoorBlock.POWERED, TrapDoorBlock.WATERLOGGED);
	}

	/**
	 * Sliding door blockstate: Create's sliding door carries a single {@code bottom} (closed) and {@code top} (open)
	 * partial model rather than the eight quadrant models vanilla uses, so we synthesise the 32-way dispatch with the
	 * same {facing, hinge, open} rotation table as {@link BlockModelGenerators#createDoor}.
	 */
	public static <P extends SlidingDoorBlock> NonNullBiConsumer<DataGenContext<Block, P>, RegistrateBlockModelGenerator> slidingDoor(
		P block, MultiVariant bottom, MultiVariant top) {
		return (c, p) -> variants(p, block, state -> {
			Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
			DoorHingeSide hinge = state.getValue(BlockStateProperties.DOOR_HINGE);
			boolean open = state.getValue(BlockStateProperties.OPEN);
			MultiVariant base = open ? top : bottom;
			int facingRot = switch (facing) {
				case EAST -> 0;
				case SOUTH -> 90;
				case WEST -> 180;
				case NORTH -> 270;
				default -> 0;
			};
			int yRot = open ? (facingRot + (hinge == DoorHingeSide.LEFT ? 90 : -90)) : facingRot;
			yRot = (yRot % 360 + 360) % 360;
			return rotate(base, 0, yRot);
		}, BlockStateProperties.DOUBLE_BLOCK_HALF, BlockStateProperties.POWERED, SlidingDoorBlock.VISIBLE);
	}

	public static <P extends WhistleExtenderBlock> NonNullBiConsumer<DataGenContext<Block, P>, RegistrateBlockModelGenerator> whistleExtender() {
		return (c, p) -> {
			String basePath = "block/steam_whistle/extension/";
			MultiPartGenerator builder = multipart(p, c.get());

			for (WhistleSize size : WhistleSize.values()) {
				String basePathSize = basePath + size.getSerializedName() + "_";
				MultiVariant topRim = existing(p, Create.asResource(basePathSize + "top_rim"));
				MultiVariant single = existing(p, Create.asResource(basePathSize + "single"));
				MultiVariant double_ = existing(p, Create.asResource(basePathSize + "double"));

				builder = builder
					.with(BlockModelGenerators.condition()
						.term(WhistleExtenderBlock.SIZE, size)
						.term(WhistleExtenderBlock.SHAPE, WhistleExtenderShape.DOUBLE), topRim)
					.with(BlockModelGenerators.condition()
						.term(WhistleExtenderBlock.SIZE, size)
						.term(WhistleExtenderBlock.SHAPE, WhistleExtenderShape.SINGLE), single)
					.with(BlockModelGenerators.condition()
						.term(WhistleExtenderBlock.SIZE, size)
						.term(WhistleExtenderBlock.SHAPE, WhistleExtenderShape.DOUBLE,
							WhistleExtenderShape.DOUBLE_CONNECTED),
						double_);
			}
			accept(p, c.get(), builder);
		};
	}

	public static <P extends FluidPipeBlock> NonNullBiConsumer<DataGenContext<Block, P>, RegistrateBlockModelGenerator> pipe() {
		return (c, p) -> {
			String path = "block/" + c.getName();

			String LU = "lu";
			String RU = "ru";
			String LD = "ld";
			String RD = "rd";
			String LR = "lr";
			String UD = "ud";
			String U = "u";
			String D = "d";
			String L = "l";
			String R = "r";

			List<String> orientations = ImmutableList.of(LU, RU, LD, RD, LR, UD, U, D, L, R);
			Map<String, Pair<Integer, Integer>> uvs = ImmutableMap.<String, Pair<Integer, Integer>>builder()
				.put(LU, Pair.of(12, 4))
				.put(RU, Pair.of(8, 4))
				.put(LD, Pair.of(12, 0))
				.put(RD, Pair.of(8, 0))
				.put(LR, Pair.of(4, 8))
				.put(UD, Pair.of(0, 8))
				.put(U, Pair.of(4, 4))
				.put(D, Pair.of(0, 0))
				.put(L, Pair.of(4, 0))
				.put(R, Pair.of(0, 4))
				.build();

			Map<String, MultiVariant> coreModels = new HashMap<>();

			for (Axis axis : Iterate.axes) {
				Identifier parent = p.modLoc(path + "/core_" + axis.getSerializedName());
				for (String s : orientations) {
					String modelName = path + "/" + s + "_" + axis.getSerializedName();
					coreModels.put(s + "_" + axis.getSerializedName(), pipeCoreModel(p, modelName, parent, axis,
						uvs.get(s)));
				}
			}

			MultiPartGenerator builder = multipart(p, c.get());
			for (Axis axis : Iterate.axes) {
				putPart(coreModels, builder, axis, LU, true, false, true, false);
				putPart(coreModels, builder, axis, RU, true, false, false, true);
				putPart(coreModels, builder, axis, LD, false, true, true, false);
				putPart(coreModels, builder, axis, RD, false, true, false, true);
				putPart(coreModels, builder, axis, UD, true, true, false, false);
				putPart(coreModels, builder, axis, U, true, false, false, false);
				putPart(coreModels, builder, axis, D, false, true, false, false);
				putPart(coreModels, builder, axis, LR, false, false, true, true);
				putPart(coreModels, builder, axis, L, false, false, true, false);
				putPart(coreModels, builder, axis, R, false, false, false, true);
			}
			accept(p, c.get(), builder);
		};
	}

	private static MultiVariant pipeCoreModel(RegistrateBlockModelGenerator p, String modelName, Identifier parent,
		Axis axis, Pair<Integer, Integer> uv) {
		TextureSlot slot = TextureSlot.create("0");
		float u = uv.getKey();
		float v = uv.getValue();
		Direction positive = Direction.get(AxisDirection.POSITIVE, axis);
		Direction negative = Direction.get(AxisDirection.NEGATIVE, axis);

		Identifier location = p.modLoc(modelName);
		// 26.3: ModelTemplate#create only emits entries for slots in `requiredSlots` (plus the
		// mapping's forced slots), resolving each one through the supplied TextureMapping and
		// throwing "Can't find texture for slot #0" when it is absent. The core_*.json parents
		// already bind "0" to create:block/pipes_connected themselves, so declaring the slot here
		// would only duplicate the requirement - drop it and let the parent resolve #0.
		var template = net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder.builder()
			.parent(parent)
			.element(element -> {
				element.from(4, 4, 4)
					.to(12, 12, 12)
					.face(positive, face -> face.uvs(u, v, u + 4, v + 4)
						.texture(slot))
					.face(negative, face -> face.uvs(u + 4, v, u, v + 4)
						.texture(slot))
					.faces((direction, face) -> {
						if (direction == positive || direction == negative)
							return;
						switch (direction) {
							case UP -> face.uvs(u + 4, v + 4, u, v);
							case DOWN -> face.uvs(u + 4, v, u, v + 4);
							case NORTH -> face.uvs(u, v, u + 4, v + 4);
							case SOUTH -> face.uvs(u + 4, v, u, v + 4);
							case EAST -> face.uvs(u, v, u + 4, v + 4);
							case WEST -> face.uvs(u + 4, v, u, v + 4);
						}
						face.texture(slot);
					});
			})
			.build();

		return BlockModelGenerators.plainVariant(template.create(location, new TextureMapping(), p.modelOutput));
	}

	private static void putPart(Map<String, MultiVariant> coreModels, MultiPartGenerator builder,
		Axis axis, String s, boolean up, boolean down, boolean left, boolean right) {
		Direction positiveAxis = Direction.get(AxisDirection.POSITIVE, axis);
		Map<Direction, BooleanProperty> propertyMap = FluidPipeBlock.PROPERTY_BY_DIRECTION;

		Direction upD = Pointing.UP.getCombinedDirection(positiveAxis);
		Direction leftD = Pointing.LEFT.getCombinedDirection(positiveAxis);
		Direction rightD = Pointing.RIGHT.getCombinedDirection(positiveAxis);
		Direction downD = Pointing.DOWN.getCombinedDirection(positiveAxis);

		if (axis == Axis.Y || axis == Axis.X) {
			leftD = leftD.getOpposite();
			rightD = rightD.getOpposite();
		}

		builder.with(BlockModelGenerators.condition()
			.term(propertyMap.get(upD), up)
			.term(propertyMap.get(leftD), left)
			.term(propertyMap.get(rightD), right)
			.term(propertyMap.get(downD), down), coreModels.get(s + "_" + axis.getSerializedName()));
	}

	public static Function<BlockState, MultiVariant> mapToAir(RegistrateBlockModelGenerator p) {
		MultiVariant air = existing(p, p.mcLoc("block/air"));
		return state -> air;
	}

	/** Maps every state of {@code block} to the vanilla air model. */
	public static void air(RegistrateBlockModelGenerator prov, Block block) {
		simple(prov, block, existing(prov, prov.mcLoc("block/air")));
	}

}
