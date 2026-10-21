package com.simibubi.create.foundation.mixin.compat.mc26;

import org.lwjgl.sdl.SDLMouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;

/**
 * mc26.3：**鼠标键按住时打开的界面，不要让系统光标动一下**。
 *
 * <p><b>背景</b>：26.3 把窗口后端从 GLFW 换成 SDL，「释放鼠标」变成
 * <pre>
 * SDLMouse.SDL_WarpMouseInWindow(handle, x, y);            // 直接把 OS 光标瞬移到窗口中心
 * SDLMouse.SDL_SetWindowRelativeMouseMode(handle, false);  // 退出相对模式时 SDL 还会把光标"还原"到进入前的绝对位置
 * </pre>
 * 两条都会造成**系统级光标位移**。Create 的径向扳手菜单是「按住右键打开」的，
 * 此刻右键还按着 ⇒ Windows 把这次位移当成「按住鼠标拖动窗口」⇒ 整个游戏窗口被拖走。
 *
 * <p><b>修法</b>：按键按住期间，这两步**一步都不做**（保留相对模式、绝不 warp）——
 * 不动 OS 光标，就不可能触发系统级拖动。等按键松开时再把相对模式关掉（见
 * {@link #create$trackButton}），光标自然恢复可见。
 *
 * <p><b>为什么要自己记录按键状态</b>：{@code onButton} 里
 * {@code Screen.mouseClicked} 在字节码偏移 325 处调用（径向菜单就在这里打开），
 * 而 {@code isRightPressed} 字段要到偏移 595 才更新 ⇒ 守卫里读 MC 的字段只能读到陈旧值。
 * 早先试过问 SDL 要 {@code SDL_GetGlobalMouseState}，实测也拿不到按下状态。
 * 这里直接在 {@code onButton} 的 <b>HEAD</b> 自己记（早于 mouseClicked）。
 */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

	/** 当前按下的鼠标键位掩码（bit = 键索引：0 左 / 1 右 / 2 中）。 */
	@Unique
	private static int create$pressedMask;

	/**
	 * 在事件分发**之前**记录按键状态。
	 *
	 * <p>顺便在「最后一个键也松开了」且当前有界面打开时，把相对模式关掉，
	 * 让系统光标恢复可见 —— 这一步发生在按键松开之后，不会再被判成拖窗。
	 */
	@Inject(method = "onButton", at = @At("HEAD"))
	private void create$trackButton(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
		int button = info.button();
		if (button < 0 || button > 30)
			return;
		int bit = 1 << button;
		if (action == 1) {
			create$pressedMask |= bit;
			return;
		}
		create$pressedMask &= ~bit;
		if (create$pressedMask != 0)
			return;
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null || minecraft.gui == null || minecraft.gui.screen() == null)
			return;
		Window window2 = minecraft.getWindow();
		if (window2 == null)
			return;
		// 只在「界面还开着」时恢复：此时按键已松开，光标归位不会拖窗
		SDLMouse.SDL_SetWindowRelativeMouseMode(window2.handle(), false);
	}

	/**
	 * 打开界面时（{@code releaseMouse}）：按住键就什么都不做。
	 *
	 * <p>注意 {@code MouseHandler#releaseMouse} 自身仍会完成
	 * {@code mouseGrabbed = false} 与 xpos/ypos 归中，所以输入逻辑不受影响。
	 */
	@Redirect(method = "releaseMouse", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/platform/InputConstants;releaseMouse(Lcom/mojang/blaze3d/platform/Window;DD)V"))
	private static void create$releaseMouseWithoutMovingCursor(Window window, double x, double y) {
		if (create$pressedMask != 0) {
			// 无边框全屏下，系统会在这个瞬间把窗口挪走一格 —— 记下位置，随后几帧按住它
			com.simibubi.create.foundation.render.WindowPositionGuard.snapshot(window);
			return;
		}
		InputConstants.releaseMouse(window, x, y);
	}

	/**
	 * 关闭界面时（{@code grabMouse}）：**一律照常锁定鼠标**，并清掉按键掩码。
	 *
	 * <p>曾经这里也按掩码跳过，结果引出一个更严重的回归：如果掩码里残留了某个按下位
	 * （例如「点窗口拿焦点」那次按下没有配对的 release 事件），{@code grabMouse} 会被
	 * 永久跳过 ⇒ <b>回到游戏后鼠标永远不锁定</b>，必须按一次 ESC 或开关背包才恢复
	 * （那些操作会再触发一次 grabMouse）。
	 *
	 * <p>而"关闭界面时按键还按着"引发的拖窗问题已经通过禁用无边框全屏解决，
	 * 所以这里没有理由再跳过。顺便把掩码清零当作自愈。
	 */
	@Redirect(method = "grabMouse", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/platform/InputConstants;grabMouse(Lcom/mojang/blaze3d/platform/Window;DD)V"))
	private static void create$grabMouseAlways(Window window, double x, double y) {
		create$pressedMask = 0;
		InputConstants.grabMouse(window, x, y);
	}
}
