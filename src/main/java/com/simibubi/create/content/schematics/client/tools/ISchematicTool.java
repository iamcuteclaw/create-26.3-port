package com.simibubi.create.content.schematics.client.tools;

import com.mojang.blaze3d.vertex.PoseStack;

import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;

public interface ISchematicTool {

	public void init();
	public void updateSelection();

	public boolean handleRightClick();
	public boolean handleMouseWheel(double delta);

	public void renderTool(PoseStack ms, DeferredBufferSource buffer, Vec3 camera);
	public void renderOverlay(Gui gui, GuiGraphicsExtractor graphics, float partialTicks, int width, int height);
	public void renderOnSchematic(PoseStack ms, DeferredBufferSource buffer);

}
