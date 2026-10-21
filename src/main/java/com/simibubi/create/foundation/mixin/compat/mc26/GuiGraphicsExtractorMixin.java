package com.simibubi.create.foundation.mixin.compat.mc26;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;

/**
 * mc26.3：**让「6 位 RGB 颜色」的文字照常显示**。
 *
 * <p>26.3 的 {@code GuiGraphicsExtractor#text(...)} 第一件事就是判透明度：
 * <pre>
 *   if (ARGB.alpha(color) == 0) return;   // 直接跳过，一个像素都不画
 * </pre>
 *
 * <p>而 Create（沿用 1.21.1 的写法）大量使用 {@code 0x442000}、{@code 0xFFFFFF}、
 * {@code 0x888888} 这种**不带 alpha 的 6 位颜色** —— 在 1.21.1 里它们被当成不透明，
 * 在 26.3 里 alpha == 0 ⇒ <b>整段文字消失</b>。
 * 典型症状：数值面板里跟随光标的 RPM 数字不显示（面板其余部分正常）。
 *
 * <p>这里对「alpha 为 0」的调用补成不透明，等价于 1.21.1 的语义。
 * 原版自己全部使用 {@code 0xFF......}，因此不受影响。
 */
@Mixin(GuiGraphicsExtractor.class)
public class GuiGraphicsExtractorMixin {

	@ModifyVariable(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V",
					at = @At("HEAD"), argsOnly = true, index = 5)
	private int create$forceOpaqueTextColor(int color) {
		return ARGB.alpha(color) == 0 ? color | 0xFF000000 : color;
	}
}
