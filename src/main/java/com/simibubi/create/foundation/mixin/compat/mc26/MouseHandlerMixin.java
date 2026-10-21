package com.simibubi.create.foundation.mixin.compat.mc26;

import org.lwjgl.sdl.SDLMouse;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;

import net.minecraft.client.MouseHandler;

/**
 * mc26.3：鼠标键按住时释放鼠标，不要让系统光标发生位置突变。
 *
 * <p><b>背景</b>：26.3 把窗口后端从 GLFW 换成了 SDL，于是「释放鼠标」的实现变成
 * <pre>
 * SDLMouse.SDL_WarpMouseInWindow(handle, x, y);          // ← 把 OS 光标瞬移到窗口中心
 * SDLMouse.SDL_SetWindowRelativeMouseMode(handle, false);
 * </pre>
 * 1.21.1（GLFW）只是关掉相对鼠标模式，<b>不移动光标</b>。
 *
 * <p><b>症状</b>：Create 的径向扳手菜单是「按住右键」打开的 —— 此刻右键仍处于按下状态，
 * OS 光标却突然被瞬移到窗口中心，Windows 判定这是「按住鼠标键拖动」⇒
 * <b>整个游戏窗口被拖走</b>。
 *
 * <p><b>为什么这个 warp 是多余的</b>：26.3 的 {@code Gui.setScreen} 末尾会调用
 * {@code MouseHandler#resyncMousePosition()}，它用 {@code SDL_GetGlobalMouseState} +
 * {@code SDL_GetWindowPosition} 重新计算 xpos/ypos。也就是说 MC 自己就能拿到真实光标位置，
 * 根本不需要靠 warp 来定位。
 *
 * <p><b>为什么要用 SDL 的按键状态而不是 MC 的字段</b>：
 * {@code MouseHandler#onButton} 里 {@code isRightPressed} 的写入发生在
 * {@code Screen.mouseClicked} <b>之后</b>（字节码偏移 595 vs 325），
 * 而菜单正是在 mouseClicked 里打开的 ⇒ 此刻读到的 {@code isRightPressed} 还是上一帧的陈旧值。
 * 所以必须问操作系统要真实状态。
 *
 * <p>注意：mixin 目标是 {@link MouseHandler} 而不是 {@link InputConstants} ——
 * 后者有 3 个 nest member（Key/Type/Value），mixin 顶层类会破坏 nest 宿主解析。
 */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

	/**
	 * 释放鼠标（打开界面）时：鼠标键还按着就别瞬移光标。
	 *
	 * <p>只关相对鼠标模式（光标位置由 SDL 自己维持），不动 OS 光标的位置。
	 */
	@Redirect(method = "releaseMouse", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/platform/InputConstants;releaseMouse(Lcom/mojang/blaze3d/platform/Window;DD)V"))
	private static void create$releaseMouseWithoutWarp(Window window, double x, double y) {
		if (mouseButtonHeld()) {
			SDLMouse.SDL_SetWindowRelativeMouseMode(window.handle(), false);
			return;
		}
		InputConstants.releaseMouse(window, x, y);
	}

	/**
	 * 重新抓取鼠标（关闭界面）时同理：按键按住就别瞬移光标。
	 */
	@Redirect(method = "grabMouse", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/platform/InputConstants;grabMouse(Lcom/mojang/blaze3d/platform/Window;DD)V"))
	private static void create$grabMouseWithoutWarp(Window window, double x, double y) {
		if (mouseButtonHeld()) {
			SDLMouse.SDL_SetWindowRelativeMouseMode(window.handle(), true);
			return;
		}
		InputConstants.grabMouse(window, x, y);
	}

	/**
	 * 查询操作系统的真实鼠标按键状态。
	 *
	 * <p>不能用 {@code MouseHandler#isRightPressed()}：那个字段在
	 * {@code onButton} 的末尾才更新，而菜单打开发生得更早 ⇒ 读到的是陈旧值。
	 *
	 * <p>SDL3 的返回值是位掩码：LEFT=bit0、MIDDLE=bit1、RIGHT=bit2。
	 */
	private static boolean mouseButtonHeld() {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			int buttons = SDLMouse.SDL_GetGlobalMouseState(stack.mallocFloat(1), stack.mallocFloat(1));
			return (buttons & 0b111) != 0;
		}
	}
}
