package com.simibubi.create.foundation.mixin.compat.flywheel;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.engine_room.flywheel.api.material.DepthTest;

/**
 * 把 Flywheel 材质的深度比较按<b>反向 Z</b>重映射。
 *
 * <h3>为什么</h3>
 * 26.3 用的是反向 Z 投影（无限远平面）：实测 {@code projM22 ≈ 4.9e-5 ≈ 0}、
 * {@code projM32 ≈ 0.05000244 ≈ near plane}，对着天空的深度读数是 {@code 0.0}，
 * 而主 pass 里的比较函数是 {@code GL_GEQUAL(518)} —— 全都是反向 Z 的标准特征。
 *
 * <p>但 Flywheel 的材质仍按<b>标准 Z</b> 声明 {@code DepthTest.LEQUAL / LESS}，
 * 直接映射成 {@code GL_LEQUAL / GL_LESS} 后含义完全反了，于是：
 * <ul>
 *   <li>对着天空（深度 0.0）：{@code fragZ <= 0} 不成立 → <b>看不见</b>；</li>
 *   <li>隔着方块（深度较大）：{@code fragZ <= blockZ} 成立 → <b>能看见</b>。</li>
 * </ul>
 * 正是「air see ×、block see √」那个症状。
 *
 * <h3>做法</h3>
 * 拦截 {@code setupDepthTest}，按反向 Z 翻转比较方向，并用<b>裸 GL</b> 落地
 * （renderpearl 的 {@code GlStateManager} 在绘制路径上不一定能及时生效）。
 * {@code OFF / NEVER / EQUAL / NOTEQUAL / ALWAYS} 与方向无关，原样保留。
 */
@Mixin(targets = "dev.engine_room.flywheel.backend.engine.MaterialRenderState", remap = false)
public abstract class FlywheelDepthTestMixin {

	@Inject(method = "setupDepthTest", at = @At("HEAD"), cancellable = true)
	private static void create$reverseZMappedDepthTest(DepthTest depthTest, CallbackInfo ci) {
		switch (depthTest) {
			case OFF -> GL11.glDisable(GL11.GL_DEPTH_TEST);
			case NEVER -> {
				GL11.glEnable(GL11.GL_DEPTH_TEST);
				GL11.glDepthFunc(GL11.GL_NEVER);
			}
			case LESS -> {
				GL11.glEnable(GL11.GL_DEPTH_TEST);
				GL11.glDepthFunc(GL11.GL_GREATER);
			}
			case EQUAL -> {
				GL11.glEnable(GL11.GL_DEPTH_TEST);
				GL11.glDepthFunc(GL11.GL_EQUAL);
			}
			case LEQUAL -> {
				GL11.glEnable(GL11.GL_DEPTH_TEST);
				GL11.glDepthFunc(GL11.GL_GEQUAL);
			}
			case GREATER -> {
				GL11.glEnable(GL11.GL_DEPTH_TEST);
				GL11.glDepthFunc(GL11.GL_LESS);
			}
			case NOTEQUAL -> {
				GL11.glEnable(GL11.GL_DEPTH_TEST);
				GL11.glDepthFunc(GL11.GL_NOTEQUAL);
			}
			case GEQUAL -> {
				GL11.glEnable(GL11.GL_DEPTH_TEST);
				GL11.glDepthFunc(GL11.GL_LEQUAL);
			}
			case ALWAYS -> {
				GL11.glEnable(GL11.GL_DEPTH_TEST);
				GL11.glDepthFunc(GL11.GL_ALWAYS);
			}
		}
		ci.cancel();
	}
}
