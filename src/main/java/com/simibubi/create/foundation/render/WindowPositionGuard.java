package com.simibubi.create.foundation.render;

import java.nio.IntBuffer;

import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.system.MemoryStack;

import com.mojang.blaze3d.platform.Window;
import com.simibubi.create.Create;

import net.minecraft.client.Minecraft;

/**
 * mc26.3：无边框全屏下，按住右键打开的界面会让**整个游戏窗口跳到一个位置**。
 *
 * <p>现象（用户实测）：面板展开的一瞬间窗口位移一次，之后不再跟随，松手也不回来；
 * 最大化 / 普通窗口 / 独占全屏都正常。
 *
 * <p>Java 侧已经排除干净：
 * <ul>
 *   <li>{@code MouseHandler.releaseMouse/grabMouse} 里唯一会动光标的两处 SDL 调用
 *       都已被 {@code MouseHandlerMixin} 拦下（日志证实走的是 skip 分支）；</li>
 *   <li>{@code resyncMousePosition} 只读不写；</li>
 *   <li>窗口位置唯一的入口 {@code Window#setWindowSizeAndPosition} 只被显示模式切换调用。</li>
 * </ul>
 * 也就是说这一下位移是系统（Windows）在无边框窗口上做的。
 *
 * <p>所以在「按住右键开界面」的瞬间记下窗口位置，随后几帧内如果窗口被挪走就复位。
 * 时限很短（几帧），正常移动窗口/切换显示模式不会受影响。
 */
public class WindowPositionGuard {

	/** 校验窗口位置的帧数（10 帧 ≈ 160ms，足够覆盖系统那一下位移）。 */
	private static final int FRAMES = 10;

	private static int lockX;
	private static int lockY;
	private static int framesLeft;

	/**
	 * 全屏时安装的命中测试回调：**整窗都返回普通客户区**。
	 *
	 * <p>系统的「点击窗口任意处就拖动整个窗口」来自 WM_NCHITTEST 被判定为非客户区。
	 * 让 SDL 对任何位置都回答 {@code SDL_HITTEST_NORMAL}（= HTCLIENT），
	 * 系统就不会再把这次点击当成抓标题栏 —— 从源头掐掉那一下窗口位移。
	 *
	 * <p>只在 {@code options.fullscreen()} 为真时安装：窗口模式下必须保留默认行为，
	 * 否则标题栏拖不动、边框也拖不动（无法调整窗口大小）。
	 */
	private static final org.lwjgl.sdl.SDL_HitTest HIT_TEST =
		org.lwjgl.sdl.SDL_HitTest.create((win, area, data) -> org.lwjgl.sdl.SDLVideo.SDL_HITTEST_NORMAL);

	/** null = 尚未同步过；用于只在状态变化时调用 SDL。 */
	private static Boolean hitTestInstalled;

	/** 记下当前窗口位置；随后 {@link #onClientTick()} 会在几帧内把它按住。 */
	public static void snapshot(Window window) {
		if (window == null)
			return;
		int[] pos = readPosition(window);
		if (pos == null)
			return;
		lockX = pos[0];
		lockY = pos[1];
		framesLeft = FRAMES;
	}

	/**
	 * 每帧调用（{@code RenderFrameEvent.Pre}）。
	 *
	 * <p>必须**每帧**检查而不是每 tick：系统把窗口挪走是在输入处理阶段发生的，
	 * 若拖到下一个 tick（最多 50ms）才复位，中间那几帧就会露出桌面 —— 也就是
	 * 「闪一下桌面」。放在帧首检查，位移与复位发生在同一帧渲染之前，肉眼看不到。
	 */
	public static void onRenderFrame() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getWindow() == null)
			return;
		syncHitTest(mc);
		if (framesLeft <= 0)
			return;
		framesLeft--;
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null)
			return;
		Window window = minecraft.getWindow();
		if (window == null)
			return;
		int[] pos = readPosition(window);
		if (pos == null)
			return;
		if (pos[0] == lockX && pos[1] == lockY)
			return;
		// 被挪走了：复位，并记下位移量（用于确认诊断）
		SDLVideo.SDL_SetWindowPosition(window.handle(), lockX, lockY);
		Create.LOGGER.info("[mouse] window moved by {},{} → restored to {},{}", pos[0] - lockX,
			pos[1] - lockY, lockX, lockY);
		framesLeft = 1;
	}

	/** 全屏时把整窗标成普通客户区（阻断系统的「拖动窗口」判定）。 */
	private static void syncHitTest(Minecraft mc) {
		boolean want;
		try {
			want = mc.options != null && Boolean.TRUE.equals(mc.options.fullscreen()
				.get());
		} catch (Throwable t) {
			return;
		}
		if (hitTestInstalled != null && hitTestInstalled == want)
			return;
		try {
			org.lwjgl.sdl.SDLVideo.SDL_SetWindowHitTest(mc.getWindow()
				.handle(), want ? HIT_TEST : null, 0L);
			hitTestInstalled = want;
			Create.LOGGER.info("[mouse] window hit-test {}", want ? "on (entire window = client area)" : "off");
		} catch (Throwable ignored) {
		}
	}

	private static int[] readPosition(Window window) {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			IntBuffer xBuf = stack.mallocInt(1);
			IntBuffer yBuf = stack.mallocInt(1);
			if (!SDLVideo.SDL_GetWindowPosition(window.handle(), xBuf, yBuf))
				return null;
			return new int[] { xBuf.get(0), yBuf.get(0) };
		} catch (Throwable t) {
			return null;
		}
	}
}
