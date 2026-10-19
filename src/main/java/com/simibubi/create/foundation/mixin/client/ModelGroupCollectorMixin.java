package com.simibubi.create.foundation.mixin.client;

import com.simibubi.create.foundation.render.BerRenderedBlocks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.resources.model.BlockStateModelLoader;
import net.minecraft.world.level.block.state.BlockState;

/**
 * mc26.3 删除了 {@code RenderShape.ENTITYBLOCK_ANIMATED}，只剩 {@code INVISIBLE} /
 * {@code MODEL}，而区块渲染器只认 {@code RenderShape.MODEL}（见
 * {@code ModelGroupCollector#build} 与 {@code LevelRenderer}）。移植时那批方块被降级成
 * {@code MODEL}，导致区块渲染器把静态本体也画一遍，与 BER 画的旋转部件叠加。
 * <p>
 * 这里在 {@code ModelGroupCollector#build} 出口把 BER 渲染的方块标成
 * {@code INVISIBLE_MODEL_GROUP}（0），即「不分配区块模型分组」，
 * <b>完全不动 {@code RenderShape}</b>，因此不会影响实体落地判定、刷怪 AI、
 * 粒子等其他系统。结构渲染（contraption / schematic）也不受影响。
 * <p>
 * 判定清单见 {@link BerRenderedBlocks}。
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
		// Object2IntMap 的 keySet 是 backing map 的视图，put 已有 key 只改值、不结构性修改，
		// 所以可以边遍历边 put。
		for (BlockState state : groups.keySet()) {
			if (BerRenderedBlocks.bodyRenderedByBer(state)) {
				groups.put(state, INVISIBLE_MODEL_GROUP);
			}
		}
	}
}