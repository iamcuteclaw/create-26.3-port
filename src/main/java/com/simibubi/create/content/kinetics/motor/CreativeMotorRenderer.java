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
		// SHAFT_HALF 是 PartialModel，blockstate 的 x/y 旋转对它不生效（那只作用于
		// 方块本体模型），必须手动 rotateToFace。
		//
		// 模型几何（shaft_half.json）：from[6,6,8] to[10,10,16]，轴沿 +Z 从中心向南伸出
		// —— 默认朝向 = south。
		// rotateToFace 用 AngleHelper.horizontalAngle(facing)：south=0 / west=-90 /
		// north=180 / east=90。用 JOML rotateY 语义验证：+Z 模型转 θ 后指向
		// (sinθ, 0, cosθ) —— south→(0,0,1)南 / west→(-1,0,0)西 / north→(0,0,-1)北 /
		// east→(1,0,0)东，与 facing 一一对应，**不需要 getOpposite**。
		// （此前传 getOpposite 导致轴全部指向反方向。）
		//
		// 注意必须传 facing 而不是省略：partial() 对 PartialModel 不做任何朝向变换。
		return CreateBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state,
			state.getValue(CreativeMotorBlock.FACING));
	}

}
