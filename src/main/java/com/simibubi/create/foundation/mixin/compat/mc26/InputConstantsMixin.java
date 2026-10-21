package com.simibubi.create.foundation.mixin.compat.mc26;

import org.lwjgl.sdl.SDLMouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;

/**
 * mc26.3：鼠标键按住时打开界面，不要瞬移 OS 光标。
 *
 * <p>26.3 把窗口后端从 GLFW 换成了 SDL，于是「释放鼠标」的实现变成：
 * <pre>
 * SDLMouse.SDL_WarpMouseInWindow(window, x, y);   // ← 瞬移 OS 光标
 * SDLMouse.SDL_SetWindowRelativeMouseMode(window, false);
 * </pre>
 * 1.21.1（GLFW）只是关掉相对鼠标模式，**不移动光标**。
 *
 * <p>SDL 的 warp 在**鼠标键按住时**会被系统当成「拖动窗口」——
 * Create 的径向扳手菜单恰好是**右键按住时打开**的，
 * 于是光标一被瞬移，整个游戏窗口就被 Windows 拖走。
 *
 * <p>这里在按钮按住时跳过 warp（仍然关闭相对鼠标模式），
 * 这样光标停在原处、窗口不会被拖动。
 */
@Mixin(InputConstants.class)
public class InputConstantsMixin {

	/**
	 * 释放鼠标（打开界面）时：按钮按住就别瞬移光标。
	 *
	 * <p>径向菜单是「右键按住打开」，此刻右键仍处于按下状态。
	 */
	@Redirect(method = "releaseMouse", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLMouse;SDL_WarpMouseInWindow(JFF)V"))
	private static void create$skipWarpWhileMouseButtonHeld(long window, float x, float y) {
		if (mouseButtonHeld())
			return;
		SDLMouse.SDL_WarpMouseInWindow(window, x, y);
	}

	/**
	 * 重新抓取鼠标（关闭界面）时同样别瞬移光标。
	 *
	 * <p>径向菜单是「右键按住打开、松开关闭」，关闭时按钮往往还处于按下状态，
	 * 此时的 warp 同样会被系统当成拖动窗口。
	 */
	@Redirect(method = "grabMouse", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLMouse;SDL_WarpMouseInWindow(JFF)V"))
	private static void create$skipWarpWhileMouseButtonHeldOnGrab(long window, float x, float y) {
		if (mouseButtonHeld())
			return;
		SDLMouse.SDL_WarpMouseInWindow(window, x, y);
	}

	/**
	 * 关键：<b>关闭相对鼠标模式本身也会移动系统光标</b>。
	 *
	 * <p>只拦 warp 是不够的 —— {@code SDL_SetWindowRelativeMouseMode(window, false)}
	 * 在退出相对模式时会把光标恢复到窗口内某处（Windows 上表现为一次位置突变），
	 * 此刻若鼠标键仍按着，系统就把它当成<b>拖动窗口</b>。
	 *
	 * <p>所以按键按住期间，relative mode 的切换也要一并跳过：
	 * 相对模式保持开启 ⇒ 光标被 SDL 锁在窗口内、不产生系统级位移 ⇒ 窗口不会被拖走。
	 * 等按钮松开后的下一次 grab/release 再正常切换即可。
	 */
	@Redirect(method = "releaseMouse", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLMouse;SDL_SetWindowRelativeMouseMode:(JZ)Z"))
	private static boolean create$skipRelativeModeOffWhileMouseButtonHeld(long window, boolean enabled) {
		if (mouseButtonHeld())
			return true;
		return SDLMouse.SDL_SetWindowRelativeMouseMode(window, enabled);
	}

	@Redirect(method = "grabMouse", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLMouse;SDL_SetWindowRelativeMouseMode:(JZ)Z"))
	private static boolean create$skipRelativeModeOnWhileMouseButtonHeld(long window, boolean enabled) {
		if (mouseButtonHeld())
			return true;
		return SDLMouse.SDL_SetWindowRelativeMouseMode(window, enabled);
	}

	private static boolean mouseButtonHeld() {
		MouseHandler mouse = Minecraft.getInstance().mouseHandler;
		return mouse.isLeftPressed() || mouse.isMiddlePressed() || mouse.isRightPressed();
	}
}
