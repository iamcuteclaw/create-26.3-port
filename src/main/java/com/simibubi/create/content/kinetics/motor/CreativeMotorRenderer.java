package com.simibubi.create.content.kinetics.motor;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;

import com.simibubi.create.foundation.render.CreateBuffers;
import com.simibubi.create.foundation.render.CreateBuffer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;

public class CreativeMotorRenderer extends KineticBlockEntityRenderer<CreativeMotorBlockEntity> {

	public CreativeMotorRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected CreateBuffer getRotatedModel(CreativeMotorBlockEntity be, BlockState state) {
		// SHAFT_HALF 补的是本体轴缺失的中段：模型元素 from[6,6,8] to[10,10,16]，
		// 即 x6~10 / y6~10 / z8~16 —— 一根 4×4 方柱从方块中心（z=8）向 **+Z 伸出**，
		// 只覆盖后半截。本体 block.json 的四根角柱（x2~4、x12~14）留出的正是这个中段。
		//
		// 所以模型的「自身朝向」是 +Z（朝南），而 blockstate 的 facing 语义是
		// 「轴指向的方向」—— 两者差一个反向。rotateToFace 内部用
		// Direction.toYRot()，对 facing=south 会得到 180°，把 +Z 转成 -Z（朝北），
		// 于是马达朝南时轴却朝北、朝北时朝南 —— 正是用户看到的「朝向反了」。
		//
		// 参考 BearingRenderer#getRotatedModel 用的是 facing.getOpposite()，
		// 因为它用的也是同一根 SHAFT_HALF。
		return CreateBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state,
			state.getValue(CreativeMotorBlock.FACING).getOpposite());
	}

}
