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
		// mc26.3 移植修复：SHAFT_HALF 是固定朝向的 partial 模型（模型元素沿 Z 拉长，
		// 即竖直的一根轴），partial() 不会做任何朝向变换 —— 马达朝北/南/西/东时
		// 渲染出来的轴依然是竖直的。
		// 参照 PumpRenderer#getRotatedModel 的正确用法：partialFacing 会调用
		// rotateToFace 把模型转到指定的 facing。
		return CreateBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state,
			state.getValue(CreativeMotorBlock.FACING));
	}

}
