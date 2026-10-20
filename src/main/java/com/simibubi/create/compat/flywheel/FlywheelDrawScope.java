package com.simibubi.create.compat.flywheel;

/**
 * 让 Flywheel 的绘制沿用「游戏当前绑定的帧缓冲」，而不是它自己按 mainRenderTarget 重建的那个。
 *
 * <h3>为什么要这么做</h3>
 * {@code TextureBinder#bindRenderTarget} 会从 {@code RenderTarget#getDepthTexture()} 取深度，
 * 只有当该纹理是 {@code FrameBufferAttachment} 时才挂进 FBO，否则<b>静默丢弃深度附件</b>。
 * 实测在这一环境里我们画的时候 {@code fbo=0、depthBits=0}——目标上没有深度，
 * 深度测试形同虚设，于是构件要么无视遮挡浮在最前面，要么按错误的比较结果时隐时现。
 *
 * <p>而 26.3 的关卡绘制全部走 {@code FrameGraph}，主 pass 内部（{@code executeSolid} 期间）
 * 绑定的帧缓冲是带正确深度附件的。所以：<b>在 pass 内绘制时，把 Flywheel 的重新绑定拦掉</b>，
 * 它就会画在游戏已经绑好的那个目标上，深度、视口、状态全都对。
 */
public final class FlywheelDrawScope {

	private static boolean insideFrameGraphPass;

	private FlywheelDrawScope() {
	}

	public static boolean isInsideFrameGraphPass() {
		return insideFrameGraphPass;
	}

	public static void setInsideFrameGraphPass(boolean value) {
		insideFrameGraphPass = value;
	}
}
