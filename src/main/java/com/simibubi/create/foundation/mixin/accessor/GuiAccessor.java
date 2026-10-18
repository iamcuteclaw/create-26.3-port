package com.simibubi.create.foundation.mixin.accessor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.SubtitleOverlay;
import net.minecraft.resources.Identifier;

/**
 * mc26.3: 这三个成员全部从 {@code Gui} 搬到了 {@code Hud}（GUI 拆成 {@code Gui} + {@code Hud} 之后
 * HUD 相关状态都归 {@code Hud} 管）：
 * <ul>
 * <li>{@code Gui.subtitleOverlay} → {@code Hud.subtitleOverlay}</li>
 * <li>{@code Gui.toolHighlightTimer} → {@code Hud.toolHighlightTimer}</li>
 * <li>{@code Gui.renderTextureOverlay(GuiGraphicsExtractor, Identifier, float)}
 * → {@code Hud.extractTextureOverlay(GuiGraphicsExtractor, Identifier, float)}（render→extract）</li>
 * </ul>
 *
 * <p>{@code Hud} 本身通过 {@code Minecraft#gui.hud} 拿到（public final 字段），所以调用点要改成
 * 对 {@code mc.gui.hud} 做 cast，而不是 {@code mc.gui}。
 */
@Mixin(Hud.class)
public interface GuiAccessor {
	@Accessor("subtitleOverlay")
	SubtitleOverlay create$getSubtitleOverlay();

	@Accessor("toolHighlightTimer")
	int create$getToolHighlightTimer();

	@Invoker("extractTextureOverlay")
	void create$renderTextureOverlay(GuiGraphicsExtractor guiGraphics, Identifier texture, float alpha);
}