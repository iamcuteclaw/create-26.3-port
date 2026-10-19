package com.simibubi.create.foundation.mixin;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.simibubi.create.content.kinetics.base.OrientedRotatingVisual;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;

import net.minecraft.core.Direction;

/**
 * 临时调试探针：OrientedRotatingVisual 构造器。
 *
 * 马达实际渲染走的是 Flywheel Visual（AllBlockEntityTypes:263
 * `.visual(() -> OrientedRotatingVisual.of(SHAFT_HALF), false)`），
 * **不是** CreativeMotorRenderer —— 前面几轮查的 BER 那条路方向本来就对，
 * 所以一直没找到问题。
 *
 * 构造器参数 from/to 就是 rotateToFace(from, to) 的两个入参，
 * 打印它们可确认模型的朝向变换是否拿到了正确的 facing。
 */
@Mixin(OrientedRotatingVisual.class)
public class OrientedVisualProbeMixin {

	private static final Logger LOGGER = LoggerFactory.getLogger("OrientedProbe");

	private static final java.util.Set<String> PRINTED = new java.util.HashSet<>();

	@Inject(method = "<init>", at = @At("RETURN"))
	private void orientedProbe$init(
			dev.engine_room.flywheel.api.visualization.VisualizationContext context,
			KineticBlockEntity blockEntity, float partialTick,
			Direction from, Direction to,
			dev.engine_room.flywheel.api.model.Model model, CallbackInfo ci) {
		if (!(blockEntity instanceof CreativeMotorBlockEntity))
			return;
		String key = from + "->" + to;
		if (!PRINTED.add(key))
			return;
		LOGGER.info("[OrientedProbe] rotateToFace({} -> {}) state={}", from, to, blockEntity.getBlockState());
	}
}