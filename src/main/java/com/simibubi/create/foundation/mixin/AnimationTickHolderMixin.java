package com.simibubi.create.foundation.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.foundation.mixin.accessor.TimerAccessor;

import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.minecraft.client.Minecraft;

/**
 * <b>恢复 1.21.1 的 {@code AnimationTickHolder#getGuiPartialTicks()}。</b>
 *
 * <h3>1.21.1 的原始实现</h3>
 * <pre>
 * public static float getPartialTicksUI() {
 *     DeltaTracker timer = mc.getTimer();
 *     if (timer instanceof TimerAccessor timerAccessor) {
 *         return timerAccessor.catnip$getDeltaTickResidual();   // ← 不受游戏暂停影响
 *     } else {
 *         return getPartialTicks();
 *     }
 * }
 * </pre>
 *
 * <h3>26.3 发生了什么</h3>
 * 26.3 的 catnip 把它改名成 {@code getGuiPartialTicks()}，但实现退化成：
 * <pre>
 * public static float getGuiPartialTicks() {
 *     return getPartialTicks();     // 注释明写 "frozen during game pause"
 * }
 * </pre>
 * 而 {@code getPartialTicks()} 走
 * {@code getDeltaTracker().getGameTimeDeltaPartialTick(false)} —— <b>游戏暂停时冻结</b>。
 *
 * <h3>后果</h3>
 * {@code PonderUI#isPauseScreen()} 返回 {@code true} ⇒ 打开思索界面游戏被暂停
 * ⇒ 所有 GUI 动画的 partialTicks 冻结 ⇒ {@code PonderUI#getPartialTicks()} 也是常数
 * ⇒ 即使 tick 推进了，动画仍然一跳一跳（每个 tick 跳一格，完全不插值）。
 *
 * <p>本 mixin 用 Create 自己的 {@link TimerAccessor}（已注册，{@code @Accessor float
 * getDeltaTickResidual()}）取回**不受暂停影响的帧残差**，恢复 1.21.1 的行为。
 *
 * <p>受益方全部是 GUI 动画，取非冻结残差正是它们想要的：
 * {@code PonderUI#getPartialTicks()}、{@code NavigatableSimiScreen} 的过渡动画、
 * {@code PonderTooltipHandler}、Create 的三个容器界面。
 */
@Mixin(AnimationTickHolder.class)
public class AnimationTickHolderMixin {

	@Inject(method = "getGuiPartialTicks()F", at = @At("HEAD"), cancellable = true)
	private static void create$unfreezeGuiPartialTicks(CallbackInfoReturnable<Float> cir) {
		var tracker = Minecraft.getInstance().getDeltaTracker();
		if (tracker instanceof TimerAccessor accessor) {
			cir.setReturnValue(accessor.getDeltaTickResidual());
		}
		// tracker 不是 DeltaTracker.Timer 时保持原逻辑
	}
}
