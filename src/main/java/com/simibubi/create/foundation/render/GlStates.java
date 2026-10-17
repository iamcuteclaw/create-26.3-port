package com.simibubi.create.foundation.render;

import net.minecraft.resources.Identifier;

/**
 * 26.3 起 {@code RenderSystem} 上的即时 GL 状态开关（blend / depth / colorMask /
 * setShaderColor ...）被彻底移除，混合与深度行为改由 {@code RenderPipeline} 静态描述。
 *
 * Create 里这些调用点大多只是 UI 绘制时的历史遗留状态设置，这里提供同名的空操作兜底，
 * 让代码保持原结构；真正需要混合效果的 UI 后续要按新管线逐个重写。
 */
public class GlStates {

	public static void enableBlend() {}

	public static void disableBlend() {}

	public static void defaultBlendFunc() {}

	public static void enableDepthTest() {}

	public static void disableDepthTest() {}

	public static void depthMask(boolean flag) {}

	public static void colorMask(boolean r, boolean g, boolean b, boolean a) {}

	public static void enableCull() {}

	public static void enableColorLogicOp() {}

	public static void disableColorLogicOp() {}

	public static void setShaderColor(float r, float g, float b, float a) {}

	public static void setShaderTexture(int unit, Identifier texture) {}

	public static void applyModelViewMatrix() {}
}
