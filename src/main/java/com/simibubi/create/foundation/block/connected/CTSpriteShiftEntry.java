package com.simibubi.create.foundation.block.connected;

import net.createmod.catnip.api.client.render.SpriteShiftEntry;
import net.minecraft.resources.Identifier;

public class CTSpriteShiftEntry extends SpriteShiftEntry {

	protected final CTType type;

	/**
	 * Identifiers passed at construction time. {@link SpriteShiftEntry#set} is only called on the
	 * physical client, so during datagen (a server environment) {@code original}/{@code target} stay
	 * null and every accessor on this class would throw. Model datagen still needs the block texture
	 * names, so keep them here and fall back to them.
	 */
	private final Identifier originalId;
	private final Identifier targetId;

	public CTSpriteShiftEntry(CTType type, Identifier originalId, Identifier targetId) {
		this.type = type;
		this.originalId = originalId;
		this.targetId = targetId;
	}

	public CTType getType() {
		return type;
	}

	@Override
	public Identifier getOriginalIdentifier() {
		return original != null ? original.getId() : originalId;
	}

	@Override
	public Identifier getTargetIdentifier() {
		return target != null ? target.getId() : targetId;
	}

	public float getTargetU(float localU, int index) {
		float uOffset = (index % type.getSheetSize());
		return getTarget().getU(
			(getUnInterpolatedU(getOriginal(), localU) + uOffset) / ((float) type.getSheetSize()));
	}

	public float getTargetV(float localV, int index) {
		float vOffset = (index / type.getSheetSize());
		return getTarget().getV(
			(getUnInterpolatedV(getOriginal(), localV) + vOffset) / ((float) type.getSheetSize()));
	}

}
