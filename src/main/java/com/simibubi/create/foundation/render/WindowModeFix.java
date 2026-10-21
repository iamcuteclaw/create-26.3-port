package com.simibubi.create.foundation.render;

import com.mojang.blaze3d.platform.Window;
import com.simibubi.create.Create;

import net.minecraft.client.Minecraft;

/**
 * mc26.3：**已作废的「禁用无边框全屏」补丁，这里只负责还原**。
 *
 * <h3>历史</h3>
 * 曾经这里的逻辑是「强制 {@code exclusiveFullscreen = true}」，用来绕过
 * 「按住右键打开数值面板时整个窗口被搬到光标位置」的问题。当时判断是
 * Windows 在无边框窗口上搞鬼，于是把无边框全屏这个显示模式直接禁掉了。
 *
 * <p><b>那个判断是错的</b>：真因是 {@code ValueSettingsScreen#setCursor} 把
 * {@code glfwSetCursorPos}（移动光标）错译成了 {@code SDL_SetWindowPosition}（移动窗口）。
 * 该 bug 已在 {@code 740158f69} 修掉 —— 面板打开时只会挪光标，不再挪窗口。
 * 所以无边框全屏可以放心恢复。
 *
 * <h3>现在做什么</h3>
 * 只做一次性还原：把当初被我们强行写成 {@code true} 的
 * {@code options.exclusiveFullscreen} 改回 {@code false} 并保存，
 * 让「关 / 无边框 / 独占」三种选择回到原样。之后不再干预用户的显示设置。
 *
 * <p>注意：{@code Options} 把这个选项实时转发给
 * {@code Window#setExclusiveFullscreen}，所以改选项会立即切换模式；
 * 切换后窗口会短暂失焦，因此随后补一次鼠标锁定。
 */
public class WindowModeFix {

	private static boolean restored;

	/** 切换显示模式后补锁鼠标：切模式会让窗口短暂失焦，grabMouse 会直接 return。 */
	private static int regrabFramesLeft;

	/** 每帧调用（挂在 {@code RenderFrameEvent.Pre} 上）。 */
	public static void restoreBorderless(Minecraft mc) {
		if (mc == null || mc.options == null)
			return;
		Window window = mc.getWindow();
		if (window == null)
			return;

		if (!restored) {
			restored = true;
			try {
				if (Boolean.TRUE.equals(mc.options.exclusiveFullscreen()
					.get())) {
					mc.options.exclusiveFullscreen()
						.set(false);
					mc.options.save();
					regrabFramesLeft = 40;
					Create.LOGGER.info("[window] borderless fullscreen restored (reverted our forced exclusive)");
				}
			} catch (Throwable ignored) {
			}
		}

		if (regrabFramesLeft > 0) {
			regrabFramesLeft--;
			if (mc.gui != null && mc.gui.screen() == null && mc.isWindowActive()) {
				regrabFramesLeft = 0;
				try {
					mc.mouseHandler.grabMouse();
				} catch (Throwable ignored) {
				}
			}
		}
	}
}
