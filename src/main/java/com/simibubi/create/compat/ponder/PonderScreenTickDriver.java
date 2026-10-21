package com.simibubi.create.compat.ponder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * 驱动 Ponder 界面的 tick。
 *
 * <h3>为什么需要它</h3>
 * 26.3 的 GUI 重构之后，{@code Minecraft} <b>不再通用地调用 {@code Screen#tick()}</b> ——
 * 反编译可见它只对 {@code LevelLoadingScreen} / {@code Overlay} / {@code PresenceHandler}
 * 这几类显式调用，普通屏幕的 {@code tick()} 再也不会被执行。
 *
 * <p>Ponder 的 {@code PonderUI#tick()} 正是靠这个被驱动的，它内部会：
 * <ul>
 *   <li>{@code activeScene.tick()} —— 推进场景时间、执行指令（showSection 等）；</li>
 *   <li>各种 {@code LerpedFloat#tickChaser()} —— 淡入、切换、进度。</li>
 * </ul>
 * 不执行 ⇒ {@code currentTime} 停在起始值（实测 2 / 540）⇒ 元素的 fade 一直是 0 ⇒
 * {@code renderLayer} 里 {@code light = lightCoordsFromFade(0) = 0} ⇒ 几何被画出来但是全黑，
 * 看上去就是"思索界面里什么都没有"。
 *
 * <h3>做法</h3>
 * 客户端 tick 时，若当前打开的是 Ponder 的界面，就替它调一次 {@code tick()}。
 * 只针对 Ponder 自己的界面（按包名判断，避免编译期依赖其内部类），不影响其它屏幕。
 */
public final class PonderScreenTickDriver {

	private static final String PONDER_PACKAGE = "net.createmod.ponder.";

	private PonderScreenTickDriver() {
	}

	/** 在 {@code ClientTickEvent.Pre} 里调用。 */
	public static void tickActiveScreen() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null)
			return;

		// 26.3: 当前屏幕改由 Gui 持有（Minecraft 上已经没有 screen 字段了）
		Screen screen = minecraft.gui == null ? null : minecraft.gui.screen();
		if (screen == null || !isPonderScreen(screen))
			return;

		screen.tick();
	}

	/** 逐级查父类，命中 Ponder 的包名才算（兼容 PonderUI / 其它 Ponder 屏幕）。 */
	private static boolean isPonderScreen(Screen screen) {
		for (Class<?> type = screen.getClass(); type != null; type = type.getSuperclass())
			if (type.getName()
				.startsWith(PONDER_PACKAGE))
				return true;
		return false;
	}
}
