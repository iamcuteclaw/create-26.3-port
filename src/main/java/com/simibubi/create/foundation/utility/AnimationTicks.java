package com.simibubi.create.foundation.utility;

import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.client.level.wrapper.WrappedClientLevel;
import net.createmod.ponder.api.client.level.PonderLevel;
import net.createmod.ponder.impl.client.gui.PonderUI;
import net.minecraft.world.level.Level;

/**
 * <b>level 感知的动画时间轴</b>。
 *
 * <h3>为什么需要它</h3>
 * 1.21.1 的 catnip {@code AnimationTickHolder} 有一组<b>带 level</b> 的重载：
 * <pre>
 * public static int getTicks(LevelAccessor level) {
 *     if (level instanceof WrappedClientLevel)
 *         return getTicks(((WrappedClientLevel) level).getWrappedLevel());
 *     return level instanceof PonderLevel ? PonderUI.ponderTicks : getTicks();
 * }
 * public static float getPartialTicks(LevelAccessor level) {
 *     return level instanceof PonderLevel ? PonderUI.getPartialTicks() : getPartialTicks();
 * }
 * public static float getRenderTime(LevelAccessor level) {
 *     return getTicks(level) + getPartialTicks(level);
 * }
 * </pre>
 *
 * <p>26.3 的 catnip 把这三个方法<b>删掉了</b>，Create 移植时相应地把
 * {@code getRenderTime(be.getLevel())} 全部改成了无参的 {@code getRenderTime()}。
 *
 * <h3>后果：思索界面里所有动画静止</h3>
 * {@code AnimationTickHolder#tick()} 是这样的：
 * <pre>
 * if (!Minecraft.getInstance().isPaused()) ticks = (ticks + 1) % 1_728_000;
 * else pausedTicks = (pausedTicks + 1) % 1_728_000;
 * </pre>
 * 而 {@code PonderUI#isPauseScreen()} 返回 {@code true} ⇒ 打开思索界面<b>游戏被暂停</b>
 * ⇒ {@code ticks} 冻结 ⇒ 无参的 {@code getRenderTime()} 是常数
 * ⇒ 齿轮、泵、传送带、机械臂……<b>全部一动不动</b>。
 *
 * <p>而且插值用的 {@code getPartialTicks()} 同样冻结 ⇒ 依赖 {@code setAnimatedOffset} /
 * {@code setAnimatedRotation} 的「滑入 / 转向」动画停在 <b>t=0</b> ⇒
 * 部件停在动画起点，看起来就像<b>朝向不对</b>。
 *
 * <p>本类恢复了 1.21.1 的语义：Ponder 场景用 {@code PonderUI} 自己的时间轴
 * （它受 skip 快进 / identify 识别模式影响），其余场景用全局时间轴。
 *
 * @see KineticBlockEntityRenderer#getAngleForBe
 */
public final class AnimationTicks {

	private AnimationTicks() {
	}

	/**
	 * @return 该 level 下的动画 tick 数；Ponder 场景返回 {@code PonderUI.ponderTicks}
	 */
	public static int getTicks(Level level) {
		if (level == null)
			return AnimationTickHolder.getTicks();
		if (level instanceof WrappedClientLevel wrapped)
			return getTicks(wrapped.getWrappedLevel());
		return level instanceof PonderLevel ? PonderUI.ponderTicks : AnimationTickHolder.getTicks();
	}

	/**
	 * @return 该 level 下的动画小数部分；Ponder 场景返回 {@code PonderUI.getPartialTicks()}
	 */
	public static float getPartialTicks(Level level) {
		if (level == null)
			return AnimationTickHolder.getPartialTicks();
		return level instanceof PonderLevel ? PonderUI.getPartialTicks() : AnimationTickHolder.getPartialTicks();
	}

	/**
	 * @return 该 level 下的动画总时间（tick + partial），用于算旋转角度
	 */
	public static float getRenderTime(Level level) {
		return getTicks(level) + getPartialTicks(level);
	}
}
