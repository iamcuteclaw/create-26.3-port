package com.simibubi.create.content.equipment.sandPaper;

import net.minecraft.world.item.ItemStackTemplate;
import com.simibubi.create.foundation.item.render.CustomRenderedItems;
import com.simibubi.create.foundation.item.ItemHelper;
import java.util.function.Consumer;

import javax.annotation.ParametersAreNonnullByDefault;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.foundation.item.CustomUseEffectsItem;
import com.simibubi.create.foundation.item.render.SimpleCustomRenderer;

import net.minecraft.util.TriState;
import net.createmod.catnip.api.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.common.ItemAbility;
import net.minecraft.util.Prediction;


@ParametersAreNonnullByDefault
public class SandPaperItem extends Item implements CustomUseEffectsItem {

	public SandPaperItem(Properties properties) {
		super(properties.durability(8));
	}

	@Override
	public InteractionResult use(Level worldIn, Player playerIn, InteractionHand handIn) {
		ItemStack itemstack = playerIn.getItemInHand(handIn);
		InteractionResult FAIL = InteractionResult.FAIL;

		if (itemstack.has(AllDataComponents.SAND_PAPER_POLISHING)) {
			playerIn.startUsingItem(handIn);
			return InteractionResult.PASS;
		}

		InteractionHand otherHand =
			handIn == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
		ItemStack itemInOtherHand = playerIn.getItemInHand(otherHand);
		if (SandPaperPolishingRecipe.canPolish(worldIn, itemInOtherHand)) {
			ItemStack item = itemInOtherHand.copy();
			ItemStack toPolish = item.split(1);
			playerIn.startUsingItem(handIn);
			itemstack.set(AllDataComponents.SAND_PAPER_POLISHING, new SandPaperItemComponent(toPolish));
			playerIn.setItemInHand(otherHand, item);
			return InteractionResult.SUCCESS.heldItemTransformedTo(itemstack);
		}

		BlockHitResult raytraceresult = getPlayerPOVHitResult(worldIn, playerIn, ClipContext.Fluid.NONE);
		Vec3 hitVec = raytraceresult.getLocation();

		AABB bb = new AABB(hitVec, hitVec).inflate(1f);
		ItemEntity pickUp = null;
		for (ItemEntity itemEntity : worldIn.getEntitiesOfClass(ItemEntity.class, bb)) {
			if (!itemEntity.isAlive())
				continue;
			if (itemEntity.position()
				.distanceTo(playerIn.position()) > 3)
				continue;
			ItemStack stack = itemEntity.getItem();
			if (!SandPaperPolishingRecipe.canPolish(worldIn, stack))
				continue;
			pickUp = itemEntity;
			break;
		}

		if (pickUp == null)
			return FAIL;

		ItemStack item = pickUp.getItem()
			.copy();
		ItemStack toPolish = item.split(1);

		playerIn.startUsingItem(handIn);

		if (!worldIn.isClientSide()) {
			itemstack.set(AllDataComponents.SAND_PAPER_POLISHING, new SandPaperItemComponent(toPolish));
			if (item.isEmpty())
				pickUp.discard();
			else
				pickUp.setItem(item);
		}

		return InteractionResult.SUCCESS.heldItemTransformedTo(itemstack);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entityLiving) {
		if (!(entityLiving instanceof Player player))
			return stack;
		if (stack.has(AllDataComponents.SAND_PAPER_POLISHING)) {
			ItemStack toPolish = stack.get(AllDataComponents.SAND_PAPER_POLISHING).item();
			//noinspection DataFlowIssue - toPolish won't be null as we do call .has before calling .get
			ItemStack polished =
				SandPaperPolishingRecipe.applyPolish(level, entityLiving.position(), toPolish, stack);

			if (level.isClientSide()) {
				spawnParticles(entityLiving.getEyePosition(1)
					.add(entityLiving.getLookAngle().scale(.5f)), toPolish, level);
				return stack;
			}

			Inventory playerInv = player.getInventory();
			if (!polished.isEmpty()) {
				playerInv.placeItemBackInInventory(polished, Prediction.SERVER_ONLY);
			}

			if (ItemHelper.hasCraftingRemainder(toPolish)) {
				playerInv.placeItemBackInInventory(ItemHelper.craftingRemainder(toPolish), Prediction.SERVER_ONLY);
			}

			stack.remove(AllDataComponents.SAND_PAPER_POLISHING);
			stack.hurtAndBreak(1, entityLiving, entityLiving.getUsedItemHand());
		}

		return stack;
	}

	public static void spawnParticles(Vec3 location, ItemStack polishedStack, Level world) {
		for (int i = 0; i < 20; i++) {
			Vec3 motion = VecHelper.offsetRandomly(Vec3.ZERO, world.getRandom(), 1 / 8f);
			world.addParticle(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(polishedStack)), location.x, location.y,
				location.z, motion.x, motion.y, motion.z);
		}
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level worldIn, LivingEntity entityLiving, int timeLeft) {
		if (!(entityLiving instanceof Player player))
			return false;
		if (stack.has(AllDataComponents.SAND_PAPER_POLISHING)) {
			ItemStack toPolish = stack.get(AllDataComponents.SAND_PAPER_POLISHING).item();
			//noinspection DataFlowIssue - toPolish won't be null as we do call .has before calling .get
			player.getInventory()
				.placeItemBackInInventory(toPolish, Prediction.SERVER_ONLY);
			stack.remove(AllDataComponents.SAND_PAPER_POLISHING);
		}
		return false;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		ItemStack stack = context.getItemInHand();
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockState state = level.getBlockState(pos);

		// mc26.3: the SCRAPED/WAXED block states and their item abilities no longer exist, so the
		// sandpaper can no longer strip wax or scrape blocks - polishing is the only remaining mode.
		BlockState newState = null;

		if (newState != null) {
			level.setBlockAndUpdate(pos, newState);
			if (player != null)
				stack.hurtAndBreak(1, player, player.getUsedItemHand());
			return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER);
		}

		return InteractionResult.PASS;
	}

	@Override
	public boolean canPerformAction(ItemInstance stack, ItemAbility itemAbility) {
		// mc26.3: neither AXE_SCRAPE nor AXE_WAX_OFF exist any more, so the sandpaper advertises
		// no tool actions and only keeps its polishing item-use behaviour.
		return false;
	}

	@Override
	public TriState shouldTriggerUseEffects(ItemStack stack, LivingEntity entity) {
		// Trigger every tick so that we have more fine grain control over the animation
		return TriState.TRUE;
	}

	/**
	 * mc26.3: {@code LivingEntity#shouldTriggerItemUseEffects} / {@code #triggerItemUseEffects} were
	 * removed together with the whole use-effects dispatch, so the mixin that drove this is gone.
	 * {@code Item#onUseTick} is called every tick while the item is in use, which is exactly the
	 * "fine grained control over the animation" this wanted.
	 */
	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int ticksRemaining) {
		triggerUseEffects(stack, entity, 1, entity.getRandom());
	}

	@Override
	public boolean triggerUseEffects(ItemStack stack, LivingEntity entity, int count, RandomSource random) {
		if (stack.has(AllDataComponents.SAND_PAPER_POLISHING)) {
			ItemStack polishing = stack.get(AllDataComponents.SAND_PAPER_POLISHING).item();
			// mc26.3: spawnItemParticles is public now, the mixin accessor is no longer needed
			if (!polishing.isEmpty())
				entity.spawnItemParticles(polishing, 1);
		}

		// After 6 ticks play the sound every 7th
		if ((entity.getTicksUsingItem() - 6) % 7 == 0)
			entity.playSound(AllSoundEvents.SANDING_SHORT.getMainEvent(), 0.9F + 0.2F * random.nextFloat(),
				random.nextFloat() * 0.2F + 0.9F);

		return true;
	}

	// mc26.3: Item#getEatingSound was removed; the sound is now played directly in triggerUseEffects.

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.EAT;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return 32;
	}

	// mc26.3: Item#getEnchantmentValue was removed; enchantability now comes from the
	// DataComponents.ENCHANTABLE component applied at registration time.

	// mc26.3: NeoForge removed Item#initializeClient(Consumer<IClientItemExtensions>); registration has to
	// mc26.3: NeoForge removed Item#initializeClient, so the renderer is registered explicitly
	// instead; CreateClient picks it up during RegisterClientExtensionsEvent.
	public void registerCustomRenderer() {
		CustomRenderedItems.register(this, () -> new SandPaperItemRenderer());
	}
}
