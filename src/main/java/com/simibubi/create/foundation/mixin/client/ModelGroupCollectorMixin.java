package com.simibubi.create.foundation.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.foundation.render.BerRenderedBlocks;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.resources.model.BlockStateModelLoader;
import net.minecraft.world.level.block.state.BlockState;

/**
 * mc26.3 删除了 {@code RenderShape.ENTITYBLOCK_ANIMATED}。
 * <p>
 * 1.21.1 上游有一批方块返回 {@code ENTITYBLOCK_ANIMATED}，语义是「方块本体
 * <b>不</b>参与区块渲染，但方块本身仍要存在（碰撞、光照、结构）」—— 因为它们的
 * 可见几何完全由 {@code BlockEntityRenderer} / Flywheel visual 绘制。
 * <p>
 * 移植时这批方块被降级成了 {@code RenderShape.MODEL}，于是区块渲染器把静态本体
 * 也画一遍，与 BER 画的旋转部件叠加（用户观察到的「构件在旋转，但方块化建模还留着」）。
 * <p>
 * 这里不能改成 {@code RenderShape.INVISIBLE}：26.3 里 {@code INVISIBLE} 不只影响
 * 区块渲染，还会影响实体落地判定（{@code Entity}）、刷怪 AI（Breeze / Warden / Sniffer）
 * 和刷漆粒子（{@code BrushItem}）。
 * <p>
 * 正确的落点是 {@code ModelGroupCollector#build} —— 它给每个 {@link BlockState} 分配
 * 「区块模型分组」，值 {@code 0}（{@code INVISIBLE_MODEL_GROUP}）表示不进区块渲染。
 * 把 BER 渲染的方块标成 {@code 0} 即可只跳过区块渲染，完全不碰 {@code RenderShape}。
 */
@Mixin(targets = "net.minecraft.client.resources.model.ModelGroupCollector")
public class ModelGroupCollectorMixin {

	/** {@code ModelGroupCollector.INVISIBLE_MODEL_GROUP}。 */
	private static final int INVISIBLE_MODEL_GROUP = 0;

	@Inject(method = "build", at = @At("RETURN"))
	private static void create$excludeBerRenderedBlocks(BlockColors blockColors,
													   BlockStateModelLoader.LoadedModels input,
													   CallbackInfoReturnable<Object2IntMap<BlockState>> cir) {
		Object2IntMap<BlockState> groups = cir.getReturnValue();
		// Object2IntMap 的 keySet 是 backing map 的视图，put 已有 key 只是改值、不会结构性修改，
		// 所以这里可以安全地边遍历边 put。
		for (BlockState state : groups.keySet()) {
			if (BerRenderedBlocks.bodyRenderedByBer(state)) {
				groups.put(state, INVISIBLE_MODEL_GROUP);
			}
		}
	}
}