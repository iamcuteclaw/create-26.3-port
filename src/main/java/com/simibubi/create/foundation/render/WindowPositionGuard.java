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
		//
		// 关键：**SDL3 的窗口操作是异步的** —— `SDL_SetWindowPosition` 只是把操作
		// 排进队列，要等后续事件泵才真正生效。所以之前复位永远晚 1~2 帧，
		// 合成器已经把"窗口被挪走"那一瞬画出来了 = 仍然闪。
		// `SDL_SyncWindow` 会强制把队列里的窗口操作立刻完成，复位因此落在本帧渲染之前。
		SDLVideo.SDL_SetWindowPosition(window.handle(), lockX, lockY);
		SDLVideo.SDL_SyncWindow(window.handle());
		Create.LOGGER.info("[mouse] window moved by {},{} → restored to {},{}", pos[0] - lockX,
			pos[1] - lockY, lockX, lockY);
		framesLeft = 1;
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
