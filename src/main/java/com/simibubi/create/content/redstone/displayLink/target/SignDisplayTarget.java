package com.simibubi.create.content.redstone.displayLink.target;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.api.behaviour.display.DisplayTarget;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;

public class SignDisplayTarget extends DisplayTarget {

	@Override
	public void acceptText(int line, List<MutableComponent> text, DisplayLinkContext context) {
		BlockEntity be = context.getTargetBlockEntity();
		if (!(be instanceof SignBlockEntity sign))
			return;

		SignTextSlot slot = SignTextSlot.FRONT;

		List<Component> lines = new ArrayList<>(sign.getText(slot)
			.getMessages(false));
		boolean changed = false;
		for (int i = 0; i < text.size() && i + line < 4; i++) {
			if (i == 0)
				reserve(i + line, sign, context);
			if (i > 0 && isReserved(i + line, sign, context))
				break;

			final int iFinal = i;
			String content = text.get(iFinal).getString(sign.getMaxTextLineWidth());
			lines.set(iFinal + line, Component.literal(content));
			changed = true;
		}

		if (changed) {
			List<Component> updated = List.copyOf(lines);
			sign.updateText(st -> new SignText(updated, updated, st.getColor(), st.hasGlowingText()), slot);
			context.level()
				.sendBlockUpdated(context.getTargetPos(), sign.getBlockState(), sign.getBlockState(), 2);
		}
	}

	@Override
	public DisplayTargetStats provideStats(DisplayLinkContext context) {
		return new DisplayTargetStats(4, 15, this);
	}

	@Override
	public boolean requiresComponentSanitization() {
		return true;
	}

}
