package com.simibubi.create.foundation.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/**
 * mc26.3 删除了 {@code RenderShape.ENTITYBLOCK_ANIMATED}。
 * <p>
 * 1.21.1 上游有一批方块返回 {@code ENTITYBLOCK_ANIMATED}，语义是
 * 「方块本体<b>不</b>参与区块渲染，但方块本身仍要存在（碰撞、光照、结构）」
 * —— 因为它们的可见几何完全由 {@code BlockEntityRenderer} / Flywheel visual 绘制。
 * <p>
 * 26.3 只剩 {@code INVISIBLE} 和 {@code MODEL}，而区块渲染器
 * （{@code ModelGroupCollector#build}、{@code LevelRenderer}）只认
 * {@code RenderShape.MODEL}，没有第三种状态：
 * <ul>
 *   <li>保持 {@code MODEL} → 区块渲染器把静态本体也画一遍，与 BER/Flywheel
 *       画的旋转部件叠加，即「构件在旋转，但方块化建模还留着」。</li>
 *   <li>改成 {@code INVISIBLE} → 区块渲染是修好了，但 contraption / schematic
 *       同样按 {@code RenderShape.MODEL} 过滤，这些方块会在结构里整个消失。</li>
 * </ul>
 * 两条路都不通，所以在 {@code Block} 这一层恢复第三态：只让<b>区块渲染</b>跳过，
 * 结构渲染（contraption / schematic）保持 {@code MODEL} 判定不变。
 */
@Mixin(Block.class)
public class BlockRenderShapeMixin {

	@Inject(method = "getRenderShape", at = @At("RETURN"), cancellable = true)
	private void create$skipChunkRenderForBerRenderedBlocks(BlockState state, CallbackInfoReturnable<RenderShape> cir) {
		if (cir.getReturnValue() != RenderShape.MODEL)
			return;
		if (BerRenderedBlocks.bodyRenderedByBer(state))
			cir.setReturnValue(RenderShape.INVISIBLE);
	}
}