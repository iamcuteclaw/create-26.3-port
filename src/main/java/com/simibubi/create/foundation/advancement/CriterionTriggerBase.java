package com.simibubi.create.foundation.advancement;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import javax.annotation.ParametersAreNonnullByDefault;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.Create;

import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * Create 自己的触发器基类。
 * <p>
 * 26.3 把「触发器 → 监听器集合」那套机制整个删掉了：{@code CriterionTrigger} 现在只负责
 * {@code codec()}，监听器改由 {@code PlayerAdvancements} 按触发器类型索引，触发时调用
 * {@code SimpleCriterionTrigger#trigger(ServerPlayer, Predicate)} 即可。
 */
@ParametersAreNonnullByDefault
public abstract class CriterionTriggerBase<T extends CriterionTriggerBase.Instance>
	extends SimpleCriterionTrigger<T> {

	private final Identifier id;

	public CriterionTriggerBase(String id) {
		this.id = Create.asResource(id);
	}

	public Identifier getId() {
		return id;
	}

	protected void trigger(ServerPlayer player, @Nullable List<Supplier<Object>> suppliers) {
		super.trigger(player, instance -> instance.test(suppliers));
	}

	public abstract static class Instance implements SimpleCriterionTrigger.SimpleInstance {

		protected abstract boolean test(@Nullable List<Supplier<Object>> suppliers);

		@Override
		public Optional<Holder<LootItemCondition>> player() {
			return Optional.empty();
		}
	}

}
