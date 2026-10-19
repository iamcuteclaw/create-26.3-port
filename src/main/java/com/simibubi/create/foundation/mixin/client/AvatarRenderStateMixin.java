package com.simibubi.create.foundation.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import com.simibubi.create.foundation.render.CreateAvatarRenderState;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/**
 * @see CreateAvatarRenderState
 */
@Mixin(AvatarRenderState.class)
public abstract class AvatarRenderStateMixin implements CreateAvatarRenderState {

	@Unique
	private boolean create$skyhookHanging;

	@Unique
	private boolean create$skyhookLeftArmMain;

	@Override
	public boolean create$isSkyhookHanging() {
		return create$skyhookHanging;
	}

	@Override
	public void create$setSkyhookHanging(boolean hanging, boolean leftArmMain) {
		this.create$skyhookHanging = hanging;
		this.create$skyhookLeftArmMain = leftArmMain;
	}

	@Override
	public boolean create$isSkyhookLeftArmMain() {
		return create$skyhookLeftArmMain;
	}

}