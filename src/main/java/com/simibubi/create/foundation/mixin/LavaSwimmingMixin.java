package com.simibubi.create.foundation.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.simibubi.create.AllItems;
import com.simibubi.create.content.equipment.armor.DivingBootsItem;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

@Mixin(LivingEntity.class)
public abstract class LavaSwimmingMixin extends Entity {
	private LavaSwimmingMixin(EntityType<?> type, Level level) {
		super(type, level);
	}

	// mc26.3: LivingEntity#travel was split into travelInFluid / travelInAir, and the lava branch
	// now lives in its own private travelInLava. Injecting at the tail of that method applies the
	// boots multiplier right after vanilla has finished the lava movement for this tick.
	@Inject(method = "travelInLava(Lnet/minecraft/world/phys/Vec3;DZD)V", at = @At("TAIL"))
	private void create$onLavaTravel(Vec3 travelVector, double baseGravity, boolean isFalling, double oldY,
		CallbackInfo ci) {
		ItemStack bootsStack = DivingBootsItem.getWornItem(this);
		if (AllItems.NETHERITE_DIVING_BOOTS.isIn(bootsStack))
			setDeltaMovement(getDeltaMovement().multiply(DivingBootsItem.getMovementMultiplier((LivingEntity) (Object) this)));
	}
}
