package com.simibubi.create.foundation.render;

import net.minecraft.client.Minecraft;

import net.minecraft.world.level.Level;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.api.distmarker.Dist;

/**
 * mc26.3：Flywheel 后端为 {@code flywheel:off} 时的渲染兜底。
 *
 * <p>背景：flywheel:off 时 {@link VisualizationManager#supportsVisualization(Level)}
 * 返回 false，于是：
 * <ul>
 *   <li>方块的 BER（{@code KineticBlockEntityRenderer} 系列）兜底渲染旋转模型 ——
 *       对水车/飞轮/阀门这类「整块都是旋转体」的方块，BER 画的就是整个方块；</li>
 *   <li>而 chunk 网格里的静态方块模型照常渲染
 *       （{@code visual(factory, renderNormally=false)} 的 skipVanillaRender
 *       只在 Visual 运行时生效）。</li>
 * </ul>
 * 两者叠加 = 「运动化 + 方块化」同时渲染。
 *
 * <p>修法：这些方块在 {@code getRenderShape} 里询问本工具，
 * flywheel:off 时返回 {@code INVISIBLE} 让静态模型让位，只留 BER 的旋转渲染。
 */
public class StaticModelSuppressor {

	/** flywheel:off（BER 兜底）时，整块由 BER 渲染的方块应隐藏静态模型。 */
	public static boolean shouldSuppress() {
		try {
			if (!net.createmod.catnip.api.platform.services.PlatformHelper.INSTANCE.getEnv().isClient())
				return false;
			// mc26.3 第二版：不能再用 supportsVisualization 判断。
			// Create 通过 compat.flywheel.SimpleBackendMixin 给 Flywheel 装了兜底后端，
			// 所以即使后端显示 flywheel:off，supportsVisualization 仍可能返回 true
			// —— 此时渲染由 Visual/SimpleBackend（内部走 BER）完成，
			// 静态模型也在画 → 依旧重叠。
			// 对这些「整块都是旋转体」的方块，客户端一律让静态模型让位。
			return Minecraft.getInstance().level != null;
		} catch (Throwable t) {
			// 客户端实例尚未就绪等任何意外情况：一律按「不抑制」处理，
			// 保证最坏情况只是回到原来的双重渲染，绝不影响加载/崩溃。
			return false;
		}
	}
}