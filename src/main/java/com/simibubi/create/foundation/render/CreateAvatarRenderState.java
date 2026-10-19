package com.simibubi.create.foundation.render;

/**
 * mc26.3: {@code HumanoidModel#setupAnim} lost all of its float parameters <em>and</em> its entity -
 * it now takes a {@code RenderState}. Create's "player is hanging from a chain conveyor" flag needs
 * the {@code Player} to evaluate, so it is computed in {@code extractRenderState} (the last point
 * where the entity exists) and carried here into the model.
 *
 * @see com.simibubi.create.foundation.mixin.client.AvatarRendererMixin writes the flags
 * @see com.simibubi.create.foundation.mixin.client.HumanoidModelMixin reads them
 */
public interface CreateAvatarRenderState {

	boolean create$isSkyhookHanging();

	void create$setSkyhookHanging(boolean hanging, boolean leftArmMain);

	boolean create$isSkyhookLeftArmMain();

}