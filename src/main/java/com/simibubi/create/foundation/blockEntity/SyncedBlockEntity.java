package com.simibubi.create.foundation.blockEntity;

import javax.annotation.ParametersAreNonnullByDefault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.util.ProblemReporter;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;


@ParametersAreNonnullByDefault
public abstract class SyncedBlockEntity extends BlockEntity {
	public SyncedBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		// 必须保持 CreateData 嵌套（onDataPacket 用 loadTag 读它），同时用 clientPacket = true 写入，
		// 让 behaviour 能带上客户端专用标记（如 BracketedBlockEntityBehaviour 的 "Redraw"）。
		// 注意：不能用 writeClient —— SmartBlockEntity#writeClient 是平铺写入，会丢掉嵌套层。
		TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
		saveAdditional(output, true);
		return output.buildResult();
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public void handleUpdateTag(ValueInput input) {
		readClient(loadTag(input), registriesOf(input));
	}

	@Override
	public void onDataPacket(Connection net, ValueInput input) {
		readClient(loadTag(input), registriesOf(input));
	}

	/**
	 * {@return the registry access carried by a client update payload}
	 *
	 * <p>26.3 dropped the {@code HolderLookup.Provider} argument from the network hooks, so the provider
	 * is recovered from the level the block entity belongs to, falling back to the running server and
	 * finally to the one attached to the incoming {@link ValueInput}.
	 */
	protected HolderLookup.Provider registriesOf(ValueInput input) {
		Level currentLevel = getLevel();
		if (currentLevel != null)
			return currentLevel.registryAccess();
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		if (server != null)
			return server.registryAccess();
		return input.lookup();
	}

	/**
	 * Key under which Create's tag-shaped payload is nested inside the 26.3 value tree.
	 *
	 * <p>The vanilla persistence hooks now speak {@code ValueInput}/{@code ValueOutput}, while Create's own
	 * block entity serialisation is still written around {@link CompoundTag}. Bridging through one named child
	 * keeps both conventions intact without touching the hundreds of {@code write}/{@code read} overrides.
	 */
	public static final String CREATE_DATA = "CreateData";

	protected static void saveTag(ValueOutput output, CompoundTag tag) {
		output.store(CREATE_DATA, CompoundTag.CODEC, tag);
	}

	protected static CompoundTag loadTag(ValueInput input) {
		// 26.3 writes Create's payload under CREATE_DATA (see saveTag). Older payloads —
		// notably the Ponder schematics in assets/create/ponder/*.nbt — still store Create's
		// keys flat at the root (Speed, TankContent, ...). Reading only CREATE_DATA made
		// every such block entity load as empty: pipes/tanks lost their connections,
		// fluids vanished and kinetics stopped. Fall back to the whole flat tag so both
		// formats load; this mirrors unwrapTag(CompoundTag) on the tag-based path.
		java.util.Optional<CompoundTag> nested = input.read(CREATE_DATA, CompoundTag.CODEC);
		if (nested.isPresent())
			return nested.get();

		// Flat legacy payload: BlockEntity.loadStatic wraps the schematic's CompoundTag in
		// a TagValueInput, so recover the backing tag. ValueInput has no whole-map decoder.
		if (input instanceof TagValueInput) {
			try {
				java.lang.reflect.Field f = TagValueInput.class.getDeclaredField("input");
				f.setAccessible(true);
				Object raw = f.get(input);
				if (raw instanceof CompoundTag flat)
					return flat;
			} catch (Throwable ignored) {
			}
		}
		return new CompoundTag();
	}

	/**
	 * Accepts both the nested {@code CreateData} tree written by {@link #saveTag} and a flat tag
	 * that already holds Create's own keys, so older payloads keep loading.
	 */
	protected static CompoundTag unwrapTag(CompoundTag tag) {
		return tag.getCompound(CREATE_DATA).orElse(tag);
	}

	// Special handling for client update packets
	public void readClient(CompoundTag tag, HolderLookup.Provider registries) {
		loadAdditional(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
	}

	// Special handling for client update packets
	public CompoundTag writeClient(CompoundTag tag, HolderLookup.Provider registries) {
		// 26.3: write with clientPacket = true so behaviours emit their client-only markers
		// (e.g. BracketedBlockEntityBehaviour's "Redraw"). 1.21.1 called write(tag, registries, true).
		TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
		saveAdditional(output, true);
		CompoundTag written = output.buildResult();
		for (String key : written.keySet())
			tag.put(key, written.get(key));
		return tag;
	}

	/**
	 * Bridge so the client packet path can honour {@code clientPacket}. The default delegates to the
	 * vanilla-shaped {@link #saveAdditional(ValueOutput)} (clientPacket = false); {@code SmartBlockEntity}
	 * overrides this to forward the flag into its {@code write} hook.
	 */
	protected void saveAdditional(ValueOutput output, boolean clientPacket) {
		saveAdditional(output);
	}

	public void sendData() {
		if (level instanceof ServerLevel serverLevel)
			serverLevel.getChunkSource().blockChanged(getBlockPos());
	}

	public void notifyUpdate() {
		setChanged();
		sendData();
	}

	public HolderGetter<Block> blockHolderGetter() {
		return level != null ? level.holderLookup(Registries.BLOCK) : BuiltInRegistries.BLOCK;
	}
}
