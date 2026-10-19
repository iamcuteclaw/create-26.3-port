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
		// 真正的根因在 CreateBuffer#renderInto —— catnip 会用模型矩阵覆盖 ms 的矩阵，
		// 把 blockstate 的 x/y 旋转丢掉。已在 CreateBuffer 里统一修复，
		// 这里恢复上游写法：partial() 只取缓存的 SHAFT_HALF，朝向由 blockstate 变换决定。
		return CreateBuffers.partial(AllPartialModels.SHAFT_HALF, state);
	}

}
