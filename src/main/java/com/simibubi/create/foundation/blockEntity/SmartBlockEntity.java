package com.simibubi.create.foundation.blockEntity;

import com.simibubi.create.foundation.utility.InteractionCompat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.jetbrains.annotations.NotNull;

import com.simibubi.create.api.event.BlockEntityBehaviourEvent;
import com.simibubi.create.api.schematic.nbt.PartialSafeNBT;
import com.simibubi.create.api.schematic.requirement.SpecialBlockEntityItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.advancement.AdvancementBehaviour;
import com.simibubi.create.foundation.advancement.CreateAdvancement;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.utility.IInteractionChecker;

import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import net.createmod.ponder.api.client.VirtualBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.common.NeoForge;

public abstract class SmartBlockEntity extends CachedRenderBBBlockEntity
	implements PartialSafeNBT, IInteractionChecker, SpecialBlockEntityItemRequirement, VirtualBlockEntity {

	private final Map<BehaviourType<?>, BlockEntityBehaviour> behaviours = new Reference2ObjectArrayMap<>();
	private boolean initialized = false;
	private boolean firstNbtRead = true;
	protected int lazyTickRate;
	protected int lazyTickCounter;
	private boolean chunkUnloaded;

	// Used for simulating this BE in a client-only setting
	private boolean virtualMode;

	public SmartBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);

		setLazyTickRate(10);

		ArrayList<BlockEntityBehaviour> list = new ArrayList<>();
		addBehaviours(list);
		list.forEach(b -> behaviours.put(b.getType(), b));
	}

	public abstract void addBehaviours(List<BlockEntityBehaviour> behaviours);

	/**
	 * Gets called just before reading block entity data for behaviours. Register
	 * anything here that depends on your custom BE data.
	 */
	public void addBehavioursDeferred(List<BlockEntityBehaviour> behaviours) {}

	public void initialize() {
		if (firstNbtRead) {
			firstNbtRead = false;
			NeoForge.EVENT_BUS.post(new BlockEntityBehaviourEvent(this, behaviours));
		}

		forEachBehaviour(BlockEntityBehaviour::initialize);
		lazyTick();
	}

	public void tick() {
		if (!initialized && hasLevel()) {
			initialize();
			initialized = true;
		}

		if (lazyTickCounter-- <= 0) {
			lazyTickCounter = lazyTickRate;
			lazyTick();
		}

		forEachBehaviour(BlockEntityBehaviour::tick);
	}

	public void lazyTick() {}

	/**
	 * Hook only these in future subclasses of STE
	 */
	protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		forEachBehaviour(tb -> tb.write(tag, registries, clientPacket));
	}

	@Override
	public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
		forEachBehaviour(tb -> {
			if (tb.isSafeNBT())
				tb.writeSafe(tag, registries);
		});
	}

	/**
	 * Hook only these in future subclasses of STE
	 */
	protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		if (firstNbtRead) {
			firstNbtRead = false;
			ArrayList<BlockEntityBehaviour> list = new ArrayList<>();
			addBehavioursDeferred(list);
			list.forEach(b -> behaviours.put(b.getType(), b));
			NeoForge.EVENT_BUS.post(new BlockEntityBehaviourEvent(this, behaviours));
		}
		forEachBehaviour(tb -> tb.read(tag, registries, clientPacket));
	}

	@Override
	protected void loadAdditional(@NotNull ValueInput input) {
		// 26.3: 这里不能走 registryAccess()——它在拿不到 level、也没有当前 server 时会直接抛
		// IllegalStateException。Ponder 场景里方块实体刚构造、还没挂到 PonderLevel 上就调到这里，
		// 于是整条 NBT 读取链断掉（朝向、连接状态全退化成默认值）。
		// registriesOf(input) 是同一个三级兜底（level → server → input.lookup()），专为这种情况写的。
		read(loadTag(input), registriesOf(input), false);
	}

	/**
	 * {@return the registry access needed by the tag-based {@code write}/{@code read} hooks}
	 *
	 * <p>26.3 dropped the {@code HolderLookup.Provider} argument from the persistence hooks, but Create's own
	 * serialisation still needs it for stacks and fluids, so it is recovered from the level the block entity
	 * currently belongs to.
	 */
	protected final HolderLookup.Provider registryAccess() {
		Level currentLevel = getLevel();
		if (currentLevel != null)
			return currentLevel.registryAccess();
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		if (server != null)
			return server.registryAccess();
		throw new IllegalStateException("No registry access while saving " + this);
	}

	@Override
	public void onChunkUnloaded() {
		super.onChunkUnloaded();
		chunkUnloaded = true;
	}

	@Override
	public final void setRemoved() {
		super.setRemoved();
		if (!chunkUnloaded)
			remove();
		invalidate();
	}

	/**
	 * Block destroyed or Chunk unloaded. Usually invalidates capabilities
	 */
	public void invalidate() {
		forEachBehaviour(BlockEntityBehaviour::unload);
	}

	/**
	 * Block destroyed or picked up by a contraption. Usually detaches kinetics
	 */
	public void remove() {}

	/**
	 * Block destroyed or replaced.
	 *
	 * <p>26.3 删掉了 {@code BlockBehaviour#onRemove}，换成 {@code affectNeighborsAfterRemoval}，而后者在
	 * {@code LevelChunk#setBlockState} 里是在 {@code removeBlockEntity} <b>之后</b> 才调用的——那时
	 * {@code level.getBlockEntity(pos)} 已经是 null，所以 {@code IBE#onRemove} 里的
	 * {@code sbe.destroy()} 永远不执行（传动链/传送带/机械臂等的对称清理全部失效）。
	 * 这里改用 {@code preRemoveSideEffects}：它在 BE 被移除<b>之前</b> 调用，语义与 1.21.1 的
	 * {@code onRemove -> IBE::onRemove} 一致。
	 */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		// destroy() 会掉落物品/改其它 BE 的状态，只在服务端跑；客户端视觉清理走 invalidate()
		if (level != null && !level.isClientSide())
			destroy();
	}

	public void destroy() {
		forEachBehaviour(BlockEntityBehaviour::destroy);
	}

	@Override
	public final void saveAdditional(ValueOutput output) {
		saveAdditional(output, false);
	}

	protected void saveAdditional(ValueOutput output, boolean clientPacket) {
		CompoundTag tag = new CompoundTag();
		write(tag, registryAccess(), clientPacket);
		saveTag(output, tag);
	}

	@Override
	public final void readClient(CompoundTag tag, HolderLookup.Provider registries) {
		read(unwrapTag(tag), registries, true);
	}

	@Override
	public final CompoundTag writeClient(CompoundTag tag, HolderLookup.Provider registries) {
		write(tag, registries, true);
		return tag;
	}

	@SuppressWarnings("unchecked")
	public <T extends BlockEntityBehaviour> T getBehaviour(BehaviourType<T> type) {
		return (T) behaviours.get(type);
	}

	public void forEachBehaviour(Consumer<BlockEntityBehaviour> action) {
		getAllBehaviours().forEach(action);
	}

	public Collection<BlockEntityBehaviour> getAllBehaviours() {
		return behaviours.values();
	}

	public void attachBehaviourLate(BlockEntityBehaviour behaviour) {
		behaviours.put(behaviour.getType(), behaviour);
		behaviour.blockEntity = this;
		behaviour.initialize();
	}

	public ItemRequirement getRequiredItems(BlockState state) {
		return getAllBehaviours().stream()
			.reduce(ItemRequirement.NONE, (r, b) -> r.union(b.getRequiredItems()), ItemRequirement::union);
	}

	public void removeBehaviour(BehaviourType<?> type) {
		BlockEntityBehaviour remove = behaviours.remove(type);
		if (remove != null) {
			remove.unload();
		}
	}

	public void setLazyTickRate(int slowTickRate) {
		this.lazyTickRate = slowTickRate;
		this.lazyTickCounter = slowTickRate;
	}

	public void markVirtual() {
		virtualMode = true;
	}

	public boolean isVirtual() {
		return virtualMode;
	}

	public boolean isChunkUnloaded() {
		return chunkUnloaded;
	}

	@Override
	public boolean canPlayerUse(Player player) {
		if (level != null && level.getBlockEntity(worldPosition) == this) {
			return InteractionCompat.canInteractWith(player, worldPosition, 8);
		}

		return false;
	}

	public void sendToMenu(RegistryFriendlyByteBuf buffer) {
		buffer.writeBlockPos(getBlockPos());
		buffer.writeNbt(getUpdateTag(buffer.registryAccess()));
	}

	@SuppressWarnings("deprecation")
	public void refreshBlockState() {
		setBlockState(getLevel().getBlockState(getBlockPos()));
	}

	public void registerAwardables(List<BlockEntityBehaviour> behaviours, CreateAdvancement... advancements) {
		for (BlockEntityBehaviour behaviour : behaviours) {
			if (behaviour instanceof AdvancementBehaviour ab) {
				ab.add(advancements);
				return;
			}
		}
		behaviours.add(new AdvancementBehaviour(this, advancements));
	}

	public void award(CreateAdvancement advancement) {
		AdvancementBehaviour behaviour = getBehaviour(AdvancementBehaviour.TYPE);
		if (behaviour != null)
			behaviour.awardPlayer(advancement);
	}

	public void awardIfNear(CreateAdvancement advancement, int range) {
		AdvancementBehaviour behaviour = getBehaviour(AdvancementBehaviour.TYPE);
		if (behaviour != null)
			behaviour.awardPlayerIfNear(advancement, range);
	}

}
