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
		if (!net.createmod.catnip.api.platform.services.PlatformHelper.INSTANCE.getEnv().isClient())
			return false;
		Level level = Minecraft.getInstance().level;
		return level != null && !VisualizationManager.supportsVisualization(level);
	}
}