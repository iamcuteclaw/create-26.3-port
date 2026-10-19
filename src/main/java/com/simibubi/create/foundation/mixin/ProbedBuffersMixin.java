package com.simibubi.create.foundation.mixin;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.foundation.render.CreateBuffer;
import com.simibubi.create.foundation.render.CreateBuffers;

import net.minecraft.core.Direction;

/**
 * 临时调试探针：顺着 render 链逐步打印实际变换。
 *
 * 链条：
 *   partialFacing(model, state, facing)
 *     -> rotateToFace(partial(model, state), facing, 0)
 *       -> partial(model, state)            [ProbedBuffers P1]
 *         = blockStateModel(model.get(), referenceState)
 *         = wrap(SuperByteBufferCache.getInstance().get(PARTIAL_MODEL, key, supplier))
 *       -> buffer.getTransforms()          [ProbedBuffers P2]
 *       -> translate/rotateDegrees/translate
 *
 * 关键疑点：SuperByteBufferCache 返回的是**共享实例**，
 * rotateToFace 直接改它的 PoseStack —— 需要确认每次调用拿到的是不是同一个对象、
 * 变换是否被后续调用覆盖。
 */
@Mixin(CreateBuffers.class)
public class ProbedBuffersMixin {

	private static final Logger LOGGER = LoggerFactory.getLogger("ChainProbe");

	private static final java.util.Set<String> PRINTED = java.util.Collections.newSetFromMap(
		new java.util.concurrent.ConcurrentHashMap<>());

	// partialFacing(PartialModel, BlockState, Direction)
	@Inject(method = "partialFacing", at = @At("RETURN"))
	private static void chainProbe$partialFacing(dev.engine_room.flywheel.lib.model.baked.PartialModel model,
												 net.minecraft.world.level.block.state.BlockState referenceState,
												 Direction facing,
												 CallbackInfoReturnable<CreateBuffer> cir) {
		CreateBuffer r = cir.getReturnValue();
		LOGGER.info("[ChainProbe] P0 partialFacing facing={} -> buffer@{} matrixZ={}",
			facing, System.identityHashCode(r), quatOf(r));
	}

	// partial(PartialModel, BlockState)
	@Inject(method = "partial(Ldev/engine_room/flywheel/lib/model/baked/PartialModel;"
		+ "Lnet/minecraft/world/level/block/state/BlockState;)"
		+ "Lcom/simibubi/create/foundation/render/CreateBuffer;", at = @At("RETURN"))
	private static void chainProbe$partial(dev.engine_room.flywheel.lib.model.baked.PartialModel model,
										   net.minecraft.world.level.block.state.BlockState referenceState,
										   CallbackInfoReturnable<CreateBuffer> cir) {
		CreateBuffer r = cir.getReturnValue();
		String key = String.valueOf(referenceState);
		if (!PRINTED.add("partial:" + key))
			return;
		LOGGER.info("[ChainProbe] P1 partial state={} -> buffer@{} matrixZ={}",
			key, System.identityHashCode(r), quatOf(r));
	}

	// rotateToFace(CreateBuffer, Direction, float)
	@Inject(method = "rotateToFace", at = @At("RETURN"))
	private static void chainProbe$rotateToFace(CreateBuffer buffer, Direction facing, float extraVertical,
											   CallbackInfoReturnable<CreateBuffer> cir) {
		LOGGER.info("[ChainProbe] P3 rotateToFace facing={} extra={} -> buffer@{} matrixZ={}",
			facing, extraVertical, System.identityHashCode(buffer), quatOf(cir.getReturnValue()));
	}

	private static String quatOf(CreateBuffer b) {
		// 26.3 的 PoseStack 不暴露 last()。
		// PoseStack.Pose.pose() 存在（javap 已核对），拿 Matrix4f 后读它的列向量。
		// Matrix4f 的 m00..m33 是 **package-private**，必须用 getDeclaredField，
		// 用 getField 会抛 NoSuchFieldException（踩过一次）。
		// 局部 Z 轴 (0,0,1) 变换后的世界方向 = (m13, m23, m33)。
		try {
			java.lang.reflect.Field pf = com.mojang.blaze3d.vertex.PoseStack.class.getDeclaredField("poses");
			pf.setAccessible(true);
			java.util.List<?> list = (java.util.List<?>) pf.get(b.getTransforms());
			Object top = list.get(list.size() - 1);
			java.lang.reflect.Method poseM = top.getClass().getMethod("pose");
			Object m4 = poseM.invoke(top);

			java.lang.reflect.Field f13 = m4.getClass().getDeclaredField("m13");
			java.lang.reflect.Field f23 = m4.getClass().getDeclaredField("m23");
			java.lang.reflect.Field f33 = m4.getClass().getDeclaredField("m33");
			f13.setAccessible(true); f23.setAccessible(true); f33.setAccessible(true);
			return String.format("Zaxis=(%.2f,%.2f,%.2f)",
				f13.getFloat(m4), f23.getFloat(m4), f33.getFloat(m4));
		} catch (Throwable t) {
			return "n/a(" + t.getClass().getSimpleName() + ")";
		}
	}
}