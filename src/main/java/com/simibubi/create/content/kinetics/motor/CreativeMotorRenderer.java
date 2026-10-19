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
		// SHAFT_HALF 是个半截轴模型，元素 from[6,6,8] to[10,10,16]：
		// X跨度=4 Y跨度=4 Z跨度=8，即沿 Z 轴、且只覆盖后半截 —— 它的默认朝向是「朝南」。
		// blockstates/creative_motor.json 里 facing=south 正是无旋转的默认变体，
		// 与该模型的默认朝向一致。
		//
		// partial() 只把模型丢进缓存、**不做任何朝向变换**，
		// 于是马达朝北/西/东时，BER 渲染出来的轴依然是朝南的。
		// partialFacing 内部调 rotateToFace，把模型转到 blockstate 的实际 facing。
		// 参照 PumpRenderer#getRotatedModel 的同样写法。
		return CreateBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state,
			state.getValue(CreativeMotorBlock.FACING));
	}

}
