package com.simibubi.create.foundation.render;

import com.mojang.blaze3d.platform.Window;
import com.simibubi.create.Create;

import net.minecraft.client.Minecraft;

/**
 * mc26.3：**禁掉「无边框全屏」**，只保留 关 / 独占全屏。
 *
 * <p>原因：26.3 的无边框全屏是自实现的普通窗口（{@code Window} 里有
 * {@code BORDERLESS_FULLSCREEN_PADDING} / {@code borderlessFullscreen}），
 * 在这种模式下「按住右键打开的界面」会让**系统把整个窗口挪到光标位置**
 * —— 已用日志确认位移量恰好等于点击时的光标坐标。
 * 模块层只能事后复位（SDL3 的窗口操作还是异步的，复位必然可见地闪一下），
 * 所以按用户要求直接取消这个显示模式。
 *
 * <p>实现：{@code Window#useBorderlessFullscreenWindow()} 的判定是
 * {@code Windows && !exclusiveFullscreen} ⇒ 只要把 {@code exclusiveFullscreen} 置真，
 * 任何全屏请求都会走独占模式。{@code setExclusiveFullscreen(true)} 在已全屏时
 * 会立刻 {@code setMode()} 重新应用，无需重启。
 *
 * <p>同时把选项持久化成 true，下次启动直接就是独占全屏。
 */
public class WindowModeFix {

	private static boolean optionSynced;

	/** 切换显示模式后需要补一次鼠标锁定：切模式会让窗口短暂失焦，
	 *  而 {@code MouseHandler#grabMouse} 在窗口非激活时会直接 return ⇒ 鼠标不锁定。 */
	private static int regrabFramesLeft;

	/** 每帧调用（挂在 {@code RenderFrameEvent.Pre} 上）。 */
	public static void enforce(Minecraft mc) {
		if (mc == null || mc.options == null)
			return;
		Window window = mc.getWindow();
		if (window == null)
			return;

		if (!optionSynced) {
			optionSynced = true;
			try {
				// 持久化：下次启动时 Window 构造器读到的就是 true
				mc.options.exclusiveFullscreen()
					.set(Boolean.TRUE);
				mc.options.save();
				Create.LOGGER.info("[window] exclusiveFullscreen option forced to true (borderless disabled)");
			} catch (Throwable ignored) {
			}
			regrabFramesLeft = 40;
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

		boolean fullscreen;
		try {
			fullscreen = Boolean.TRUE.equals(mc.options.fullscreen()
				.get());
		} catch (Throwable t) {
			return;
		}
		if (!fullscreen || window.isExclusiveFullscreen())
			return;
		// 还在无边框全屏：立刻切成独占（setMode 会重新应用并通知 framebufferSizeChanged）
		try {
			window.setExclusiveFullscreen(true);
			regrabFramesLeft = 20;
			Create.LOGGER.info("[window] borderless fullscreen detected → switched to exclusive");
		} catch (Throwable ignored) {
		}
	}
}
