package com.simibubi.create.foundation.data;

import java.util.ArrayList;
import java.util.Collection;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import org.jetbrains.annotations.NotNull;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.behaviour.display.DisplayTarget;
import com.simibubi.create.api.registry.CreateRegistries;
import com.tterrag.registrate.AbstractRegistrate;
import com.tterrag.registrate.builders.BlockEntityBuilder;
import com.tterrag.registrate.builders.BuilderCallback;
import com.tterrag.registrate.util.OneTimeEventReceiver;
import com.tterrag.registrate.util.entry.RegistryEntry;
import com.tterrag.registrate.util.nullness.NonNullSupplier;

import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.createmod.catnip.api.platform.services.PlatformHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;


public class CreateBlockEntityBuilder<T extends BlockEntity, P> extends BlockEntityBuilder<T, P> {

	@Nullable
	private NonNullSupplier<SimpleBlockEntityVisualizer.Factory<T>> visualFactory;
	private Predicate<@NotNull T> renderNormally;

	private Collection<NonNullSupplier<? extends Collection<NonNullSupplier<? extends Block>>>> deferredValidBlocks =
		new ArrayList<>();

	public static <T extends BlockEntity, P> BlockEntityBuilder<T, P> create(AbstractRegistrate<?> owner, P parent,
																			 String name, BuilderCallback callback, BlockEntityFactory<T> factory) {
		return new CreateBlockEntityBuilder<>(owner, parent, name, callback, factory);
	}

	protected CreateBlockEntityBuilder(AbstractRegistrate<?> owner, P parent, String name, BuilderCallback callback,
									   BlockEntityFactory<T> factory) {
		super(owner, parent, name, callback, factory);
	}

	public CreateBlockEntityBuilder<T, P> validBlocksDeferred(
		NonNullSupplier<? extends Collection<NonNullSupplier<? extends Block>>> blocks) {
		deferredValidBlocks.add(blocks);
		return this;
	}

	@Override
	protected BlockEntityType<T> createEntry() {
		deferredValidBlocks.stream()
			.map(Supplier::get)
			.flatMap(Collection::stream)
			.forEach(this::validBlock);
		return super.createEntry();
	}

	public CreateBlockEntityBuilder<T, P> displaySource(RegistryEntry<DisplaySource, ? extends DisplaySource> source) {
		this.onRegisterAfter(
			CreateRegistries.DISPLAY_SOURCE,
			type -> DisplaySource.BY_BLOCK_ENTITY.add(type, source.get())
		);
		return this;
	}

	public CreateBlockEntityBuilder<T, P> displayTarget(RegistryEntry<DisplayTarget, ? extends DisplayTarget> target) {
		this.onRegisterAfter(
			CreateRegistries.DISPLAY_TARGET,
			type -> DisplayTarget.BY_BLOCK_ENTITY.register(type, target.get())
		);
		return this;
	}

	public CreateBlockEntityBuilder<T, P> visual(
		NonNullSupplier<SimpleBlockEntityVisualizer.Factory<T>> visualFactory) {
		return visual(visualFactory, true);
	}

	public CreateBlockEntityBuilder<T, P> visual(
		NonNullSupplier<SimpleBlockEntityVisualizer.Factory<T>> visualFactory,
		boolean renderNormally) {
		return visual(visualFactory, be -> renderNormally);
	}

	public CreateBlockEntityBuilder<T, P> visual(
		NonNullSupplier<SimpleBlockEntityVisualizer.Factory<T>> visualFactory,
		Predicate<@NotNull T> renderNormally) {
		if (this.visualFactory == null) {
			PlatformHelper.INSTANCE.executeOnClientOnly(() -> this::registerVisualizer);
		}

		this.visualFactory = visualFactory;
		this.renderNormally = renderNormally;

		return this;
	}

	protected void registerVisualizer() {
		OneTimeEventReceiver.addModListener(getOwner(), FMLClientSetupEvent.class, $ -> {
			var visualFactory = this.visualFactory;
			if (visualFactory != null) {
				Predicate<@NotNull T> renderNormally = this.renderNormally;
				// 排查用：69 个 Visualizer 全部注册成功（failed=0），
				// 但 /flywheel debug info 显示「Block Entity Visuals: 0」——
				// 说明 Flywheel 请求创建 Visual 时出了问题，而异常被它自己吞掉了（日志无痕）。
				// 这里把工厂包一层，把创建过程（含堆栈）打出来。
				SimpleBlockEntityVisualizer.Factory<T> factory = visualFactory.get();
				SimpleBlockEntityVisualizer.Factory<T> traced = (ctx, be, pt) -> {
					try {
						var v = factory.create(ctx, be, pt);
						com.simibubi.create.foundation.util.VisualRegistryProbe.created(getEntry());
						return v;
					} catch (Throwable t) {
						com.simibubi.create.foundation.util.VisualRegistryProbe.createFailed(getEntry(), be, t);
						throw t;
					}
				};
				try {
					SimpleBlockEntityVisualizer.builder(getEntry())
						.factory(traced)
						.skipVanillaRender(be -> !renderNormally.test(be))
						.apply();
					com.simibubi.create.foundation.util.VisualRegistryProbe.countUp(getEntry());
				} catch (Throwable t) {
					com.simibubi.create.foundation.util.VisualRegistryProbe.failed(getEntry(), t);
				}
			}
		});
	}
}
