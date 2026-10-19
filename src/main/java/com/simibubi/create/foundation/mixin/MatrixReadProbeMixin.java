package com.simibubi.create.foundation.mixin;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import com.simibubi.create.foundation.render.CreateBuffer;

import net.minecraft.world.level.block.state.BlockState;

/**
 * 临时调试探针：只看，不改任何状态。
 *
 * 目的：验证「blockstate 的 x/y 旋转有没有到达 renderInto 的 ms 上」。
 * 在 HEAD 与 RETURN 各打印一次 ms.last().pose() 的列向量，
 * 对比「进来时的朝向」与「渲染时被 catnip 覆盖后的朝向」。
 *
 * 关键判据：
 *   若 HEAD 的列向量已含 blockstate 旋转（如 facing=north 对应 180° 的 Y），
 *   说明旋转确实加在 ms 上 → 问题在 catnip 覆盖；
 *   若 HEAD 的列向量是单位阵，说明 blockstate 旋转根本没进 ms，
 *   那就要回头看 blockstate 是怎么被应用到渲染的。
 */
@Mixin(CreateBuffer.class)
public class MatrixReadProbeMixin {

	private static final Logger LOGGER = LoggerFactory.getLogger("MatrixProbe");

	private static final java.util.Set<String> PRINTED = java.util.Collections.newSetFromMap(
		new java.util.concurrent.ConcurrentHashMap<>());

	// CreateBuffer#renderInto 是重写自 SuperByteBuffer 的接口方法
	@Inject(method = "renderInto", at = @At("HEAD"))
	private void matrixProbe$head(PoseStack ms,
								  com.mojang.blaze3d.vertex.VertexConsumer consumer, CallbackInfo ci) {
		logOnce("HEAD", ms);
	}

	@Inject(method = "renderInto", at = @At("RETURN"))
	private void matrixProbe$ret(PoseStack ms,
								 com.mojang.blaze3d.vertex.VertexConsumer consumer, CallbackInfo ci) {
		logOnce("RETURN", ms);
	}

	private static void logOnce(String stage, PoseStack ms) {
		String col = columns(ms);
		// 每个不同的列向量组合只打一次，避免刷屏
		if (!PRINTED.add(stage + "|" + col))
			return;
		LOGGER.info("[MatrixProbe] {} pose={}", stage, col);
	}

	/**
	 * 打印 PoseStack 当前矩阵的三个列向量（局部 X/Y/Z 轴在世界里的指向）。
	 * Matrix4f 布局：m00..m33 为列优先，列向量分别是
	 *   X 轴 = (m00, m10, m20, m30)
	 *   Y 轴 = (m01, m11, m21, m31)
	 *   Z 轴 = (m02, m12, m22, m32)
	 * 单位阵之外的部分能直接看出 Y 轴旋转了多少度。
	 */
	private static String columns(PoseStack ms) {
		try {
			org.joml.Matrix4f m = ms.last().pose();
			return String.format(
				"X=(%.2f,%.2f,%.2f) Y=(%.2f,%.2f,%.2f) Z=(%.2f,%.2f,%.2f)",
				m.m00(), m.m10(), m.m20(),
				m.m01(), m.m11(), m.m21(),
				m.m02(), m.m12(), m.m22());
		} catch (Throwable t) {
			return "n/a(" + t.getClass().getSimpleName() + ")";
		}
	}
}