package com.simibubi.create.foundation.mixin.compat.catnip;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Makes Catnip's Ponder bufferer call the context-aware NeoForge
 * {@link net.neoforged.neoforge.client.extensions.BlockStateModelExtension#collectParts(BlockAndTintGetter, BlockPos, BlockState, RandomSource, List)}
 * overload instead of the deprecated, context-free one.
 *
 * <p>26.3 ported Catnip still invokes {@code collectParts(RandomSource, List)} directly. Models that decorate
 * the baked geometry at render time - Create's {@code PipeAttachmentModel}, copycats, etc. - only override the
 * context-aware overload, which the default context-free path never reaches. In Ponder that leaves pipes
 * showing only their base multipart shell (no rims, connectors or casing), i.e. they look disconnected.
 */
@Mixin(targets = "net.createmod.catnip.impl.neoforge.render.BakedModelBuffererImpl", remap = false)
public class BakedModelBuffererContextMixin {

	private static final String COLLECT_PARTS =
		"Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;collectParts(Lnet/minecraft/util/RandomSource;Ljava/util/List;)V";

	@WrapOperation(method = "bufferModel(Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;"
		+ "Lnet/minecraft/core/BlockPos;Lnet/minecraft/client/renderer/block/BlockAndTintGetter;"
		+ "Lnet/minecraft/world/level/block/state/BlockState;Lcom/mojang/blaze3d/vertex/PoseStack;"
		+ "Lnet/createmod/catnip/api/client/render/model/ShadeSeparatedBufferSource;)V",
		at = @At(value = "INVOKE", target = COLLECT_PARTS))
	private static void create$collectModelPartsWithContext(BlockStateModel model, RandomSource random,
		List<BlockStateModelPart> parts, Operation<Void> original,
		@Local(argsOnly = true) BlockPos pos,
		@Local(argsOnly = true) BlockAndTintGetter level,
		@Local(argsOnly = true) BlockState state) {
		model.collectParts(level, pos, state, random, parts);
	}

	@WrapOperation(method = "bufferBlocks(Ljava/util/Iterator;Lnet/minecraft/client/renderer/block/BlockAndTintGetter;"
		+ "Lcom/mojang/blaze3d/vertex/PoseStack;Z"
		+ "Lnet/createmod/catnip/api/client/render/model/ShadeSeparatedBufferSource;)V",
		at = @At(value = "INVOKE", target = COLLECT_PARTS))
	private static void create$collectBlockPartsWithContext(BlockStateModel model, RandomSource random,
		List<BlockStateModelPart> parts, Operation<Void> original,
		@Local(argsOnly = true) BlockAndTintGetter level,
		@Local BlockPos pos,
		@Local BlockState state) {
		model.collectParts(level, pos, state, random, parts);
	}
}
