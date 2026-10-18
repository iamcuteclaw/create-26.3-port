package com.simibubi.create.foundation.advancement;

import java.util.function.Supplier;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import com.simibubi.create.Create;
import com.tterrag.registrate.util.entry.ItemProviderEntry;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.advancements.predicates.ItemPredicate;
import net.minecraft.advancements.triggers.ItemUsedOnLocationTrigger;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;

public class CreateAdvancement {

	static final Identifier BACKGROUND = Create.asResource("textures/gui/advancements.png");
	static final String LANG = "advancement." + Create.ID + ".";
	static final String SECRET_SUFFIX = "\n\u00A77(Hidden Advancement)";

	private final Advancement.Builder mcBuilder = Advancement.Builder.advancement();
	private SimpleCreateTrigger builtinTrigger;
	private CreateAdvancement parent;
	private final Builder createBuilder = new Builder();

	AdvancementHolder datagenResult;

	private String id;
	private String title;
	private String description;

	public CreateAdvancement(String id, UnaryOperator<Builder> b) {
		this.id = id;

		b.apply(createBuilder);

		if (!createBuilder.externalTrigger) {
			builtinTrigger = AllTriggers.addSimple(id + "_builtin");
			mcBuilder.addCriterion("0", builtinTrigger.createCriterion(builtinTrigger.instance()));
		}

		if (createBuilder.type == TaskType.SECRET)
			description += SECRET_SUFFIX;

		AllAdvancements.ENTRIES.add(this);
	}

	private String titleKey() {
		return LANG + id;
	}

	private String descriptionKey() {
		return titleKey() + ".desc";
	}

	public boolean isAlreadyAwardedTo(Player player) {
		if (!(player instanceof ServerPlayer sp))
			return true;
		// 26.3: ServerPlayer#getServer() was removed; the level() covariantly returns ServerLevel.
		AdvancementHolder advancement = sp.level()
			.getServer()
			.getAdvancements()
			.get(Create.asResource(id));
		if (advancement == null)
			return true;
		return sp.getAdvancements()
			.getOrStartProgress(advancement)
			.isDone();
	}

	public void awardTo(Player player) {
		if (!(player instanceof ServerPlayer sp))
			return;
		if (builtinTrigger == null)
			throw new UnsupportedOperationException(
				"Advancement " + id + " uses external Triggers, it cannot be awarded directly");
		builtinTrigger.trigger(sp);
	}

	void save(Consumer<AdvancementHolder> t, HolderLookup.Provider registries) {
		if (parent != null)
			mcBuilder.parent(parent.datagenResult);

		if (createBuilder.iconFunc != null)
			createBuilder.icon = createBuilder.iconFunc.apply(registries);
		else if (createBuilder.func != null)
			createBuilder.icon = ItemStackTemplate.fromStack(createBuilder.func.apply(registries));

		if (createBuilder.pendingItemTag != null) {
			createBuilder.externalTrigger(InventoryChangeTrigger.TriggerInstance.hasItems(
				ItemPredicate.Builder.item()
					.of(BuiltInRegistries.ITEM, createBuilder.pendingItemTag)
					.build()));
			createBuilder.pendingItemTag = null;
		}

		if (createBuilder.iconCollectedTrigger) {
			createBuilder.iconCollectedTrigger = false;
			createBuilder.externalTrigger(InventoryChangeTrigger.TriggerInstance
				.hasItems(createBuilder.icon.item().value()));
		}

		// 26.3: display(...) no longer takes a background; only rootDisplay/DisplayInfo do.
		mcBuilder.display(new DisplayInfo(createBuilder.icon,
			Component.translatable(titleKey()),
			Component.translatable(descriptionKey()).withStyle(s -> s.withColor(0xDBA213)),
			id.equals("root") ? Optional.of(new ClientAsset.ResourceTexture(BACKGROUND)) : Optional.empty(),
			createBuilder.type.advancementType, createBuilder.type.toast, createBuilder.type.announce,
			createBuilder.type.hide));

		// 26.3: Builder#save needs a BootstrapContext; Create's own provider serialises the
		// advancement itself, so build() + the consumer is the equivalent.
		datagenResult = mcBuilder.build(Create.asResource(id));
		t.accept(datagenResult);
	}

	void provideLang(BiConsumer<String, String> consumer) {
		consumer.accept(titleKey(), title);
		consumer.accept(descriptionKey(), description);
	}

	static enum TaskType {

		SILENT(AdvancementType.TASK, false, false, false),
		NORMAL(AdvancementType.TASK, true, false, false),
		NOISY(AdvancementType.TASK, true, true, false),
		EXPERT(AdvancementType.GOAL, true, true, false),
		SECRET(AdvancementType.GOAL, true, true, true),

		;

		private final AdvancementType advancementType;
		private final boolean toast;
		private final boolean announce;
		private final boolean hide;

		TaskType(AdvancementType advancementType, boolean toast, boolean announce, boolean hide) {
			this.advancementType = advancementType;
			this.toast = toast;
			this.announce = announce;
			this.hide = hide;
		}
	}

	class Builder {

		private TaskType type = TaskType.NORMAL;
		private boolean externalTrigger;
		private int keyIndex;
		/**
		 * mc26.3: an ItemStack cannot be built during data generation (data components are not
		 * bound yet - not even inside save()). DisplayInfo only needs an ItemStackTemplate, which
		 * is a plain (Holder<Item>, count, patch) record and needs no components at all.
		 */
		private ItemStackTemplate icon;
		private Function<Provider, ItemStack> func;
		/**
		 * mc26.3: building an ItemStack needs the item's data components to be bound, which has not
		 * happened yet while AllAdvancements is being statically initialised. Icons are therefore
		 * recorded as suppliers and resolved in {@link #save}, where the registries are live.
		 */
		private Function<Provider, ItemStackTemplate> iconFunc;
		/** Same reason: hasItems(icon) also needs a real stack, so it is deferred to save(). */
		private boolean iconCollectedTrigger;
		/** Tag-keyed items can't be resolved before the tag data is bound either. */
		private TagKey<Item> pendingItemTag;

		Builder special(TaskType type) {
			this.type = type;
			return this;
		}

		Builder after(CreateAdvancement other) {
			CreateAdvancement.this.parent = other;
			return this;
		}

		Builder icon(ItemProviderEntry<?, ?> item) {
			// BlockEntry#get() yields a Block, ItemEntry#get() yields an Item - both are ItemLike.
			icon = new ItemStackTemplate(((ItemLike) item.get()).asItem());
			return this;
		}

		Builder icon(ItemLike item) {
			icon = new ItemStackTemplate(item.asItem());
			return this;
		}

		Builder icon(ItemStack stack) {
			icon = ItemStackTemplate.fromStack(stack);
			return this;
		}

		Builder icon(Function<Provider, ItemStack> func) {
			this.func = func;
			return this;
		}

		Builder iconTemplate(Function<Provider, ItemStackTemplate> func) {
			this.iconFunc = func;
			return this;
		}

		Builder title(String title) {
			CreateAdvancement.this.title = title;
			return this;
		}

		Builder description(String description) {
			CreateAdvancement.this.description = description;
			return this;
		}

		Builder whenBlockPlaced(Block block) {
			// 26.3: placedBlock now needs an explicit HolderGetter<Block>; the built-in block registry
			// is itself a RegistryLookup (and thus a HolderGetter).
			return externalTrigger(ItemUsedOnLocationTrigger.TriggerInstance.placedBlock(BuiltInRegistries.BLOCK, block));
		}

		Builder whenIconCollected() {
			iconCollectedTrigger = true;
			// claim the external-trigger slot now so the constructor does not also register its
			// builtin trigger under the key "0" - the deferred criterion below would collide
			externalTrigger = true;
			return this;
		}

		Builder whenItemCollected(ItemProviderEntry<?, ?> item) {
			// mc26.3: only the Item is needed here, and building an ItemStack would require the
			// item's data components to be bound (not the case during static initialisation).
			return whenItemCollected((ItemLike) item.get());
		}

		Builder whenItemCollected(ItemLike itemProvider) {
			return externalTrigger(InventoryChangeTrigger.TriggerInstance.hasItems(itemProvider));
		}

		Builder whenItemCollected(TagKey<Item> tag) {
			// mc26.3: ItemPredicate.Builder#of resolves the tag through the HolderGetter immediately,
			// which throws "Tags not bound" during static initialisation. Defer to save().
			pendingItemTag = tag;
			externalTrigger = true; // see whenIconCollected
			return this;
		}

		Builder awardedForFree() {
			return externalTrigger(InventoryChangeTrigger.TriggerInstance.hasItems(new ItemLike[] {}));
		}

		Builder externalTrigger(Criterion<?> trigger) {
			mcBuilder.addCriterion(String.valueOf(keyIndex), trigger);
			externalTrigger = true;
			keyIndex++;
			return this;
		}

	}

}
