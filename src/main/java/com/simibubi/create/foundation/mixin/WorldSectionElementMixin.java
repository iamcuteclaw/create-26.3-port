package com.simibubi.create.foundation.mixin;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.vertex.PoseStack;

import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.ponder.api.client.level.PonderLevel;
import net.createmod.ponder.impl.client.element.WorldSectionElementImpl;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 思索场景「方块不显示 / BER 位置错」的修复。
 *
 * <h3>修复</h3>
 * <ul>
 *   <li>{@link #create$submitWithoutPreTransform}：顶点被 modelview 二次变换 —
 *       退掉 pose 里的场景变换，只保留语义性的 fadeVec 平移。</li>
 *   <li>{@link #create$submitBlockEntity}：BER 同一病根，另需补回
 *       animatedOffset（{@link #create$blockEntityPose}）与 fadeVec 平移。</li>
 * </ul>
 */
@Mixin(WorldSectionElementImpl.class)
public class WorldSectionElementMixin {

	private static final String BUILD_BUFFER = "buildStructureBuffer(Lnet/createmod/ponder/api/client/level/PonderLevel;"
		+ "Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;)"
		+ "Lnet/createmod/catnip/api/client/render/SuperByteBuffer;";

	private static final String RENDER_LAYER = "renderLayer(Lnet/createmod/ponder/api/client/level/PonderLevel;"
		+ "Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;"
		+ "Lnet/minecraft/client/renderer/SubmitNodeCollector;"
		+ "Lnet/minecraft/client/Camera;"
		+ "Lnet/minecraft/client/renderer/state/level/CameraRenderState;"
		+ "Lcom/mojang/blaze3d/vertex/PoseStack;FF)V";

	private static float create$fade = 1f;
	private static float create$pt;

	/** {@code renderBlockEntities} 里当前正在渲染的方块实体位置/状态（由 getBlockPos 的 redirect 捕获）。 */
	private BlockPos create$currentBlockEntityPos;
	private net.minecraft.world.level.block.state.BlockState create$currentBlockState;

	/**
	 * 直接复用 ponder 自己的 {@code transformMS}，把 animatedOffset / animatedRotation
	 * 应用到我们构造的局部 pose 上。
	 *
	 * <p>{@code renderFirst} 原本就是把 {@code transformMS(poseStack, pt)} 的结果交给 BER 的，
	 * 所以这里的语义与原来完全一致。
	 */
	@Shadow
	public void transformMS(PoseStack ms, float pt) {
	}

	private static final String RENDER_BES = "renderBlockEntities(Lnet/createmod/ponder/api/client/level/PonderLevel;"
		+ "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;"
		+ "Lnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/state/level/CameraRenderState;"
		+ "Lcom/mojang/blaze3d/vertex/PoseStack;F)V";

	/**
	 * 复刻 {@code AnimatedSceneElementBase#applyFade} 的 fadeVec 平移。
	 *
	 * <p>{@code applyFade} 原本把 {@code fadeVec.scale(-1 + fade)} translate 进 poseStack，
	 * 而顶点是按 pose 预变换的。我们把 pose 退掉时把这个平移一起丢了，
	 * 导致依赖 {@code setFadeVec} 的部件位置整体偏移、滑入动画消失。
	 */
	private PoseStack create$fadeVecPose() {
		PoseStack local = new PoseStack();
		Object fadeVec = create$field(this, "fadeVec");
		if (fadeVec instanceof net.minecraft.world.phys.Vec3 v) {
			float scale = -1f + create$fade;
			local.translate(v.x * scale, v.y * scale, v.z * scale);
		}
		return local;
	}

	/**
	 * BER 用的局部 pose：fadeVec 平移 + {@code transformMS}（animatedOffset / animatedRotation）
	 * + 方块位置。
	 *
	 * <p>顺序必须与 ponder 原本的一致：{@code renderFirst} 里先
	 * {@code applyFade}（fadeVec），再 {@code transformMS}（animatedOffset），
	 * 最后 {@code renderBlockEntities} 里 {@code translate(pos)}。
	 *
	 * <p>blocks 那边**不能**再套 transformMS —— 它的 animatedOffset 已经由
	 * {@code renderLayer} 里的 {@code transformMS(structureBuffer.getTransforms(), pt)}
	 * 写进 buffer 的内部 transform 了，重复套会偏移两次。
	 */
	private PoseStack create$blockEntityPose() {
		PoseStack local = create$fadeVecPose();
		transformMS(local, create$pt);
		BlockPos pos = create$currentBlockEntityPos;
		if (pos != null)
			local.translate(pos.getX(), pos.getY(), pos.getZ());
		return local;
	}

	/**
	 * 捕获当前方块实体的位置，供下面的 submit redirect 构造局部 pose。
	 *
	 * <p>{@code renderBlockEntities} 里 {@code getBlockPos()} 只被调用一次，
	 * 且一定在 {@code submit()} 之前，所以这里存下来的值总是新鲜的。
	 */
	@Redirect(method = RENDER_BES,
		at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/block/entity/BlockEntity;getBlockPos()Lnet/minecraft/core/BlockPos;"))
	private BlockPos create$captureBlockEntityPos(BlockEntity blockEntity) {
		create$currentBlockEntityPos = blockEntity.getBlockPos();
		create$currentBlockState = blockEntity.getBlockState();
		return create$currentBlockEntityPos;
	}

	/**
	 * BER 与方块模型走的是同一条病根。
	 *
	 * <p>{@code ModelFeatureRenderer#prepareModel} 会用 {@code submit.pose()} 渲染模型，
	 * 即顶点已按 pose <b>预变换</b>；而 {@code getVertexBuilder} 里的
	 * {@code RenderType#prepare()} 又把 modelview（= 粒子 mul 进去的场景pose）烘焙了一遍
	 * ⇒ 二次变换 ⇒ 动画部件整体飞出屏幕。
	 *
	 * <p> ponder 原本传的 poseStack 是「场景pose · translate(方块位置)」，
	 * 这里退成「identity · translate(方块位置)」：顶点停在场景局部坐标，
	 * 场景变换完全交给 modelview。方块位置必须保留，否则所有 BER 会叠到原点。
	 */
	@Redirect(method = RENDER_BES,
		at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;submit("
				+ "Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;"
				+ "Lcom/mojang/blaze3d/vertex/PoseStack;"
				+ "Lnet/minecraft/client/renderer/SubmitNodeCollector;"
				+ "Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
	private void create$submitBlockEntity(
		net.minecraft.client.renderer.blockentity.BlockEntityRenderer<BlockEntity, net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState> renderer,
		net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState state,
		PoseStack poseStack,
		SubmitNodeCollector queue,
		CameraRenderState camera) {
		PoseStack local = create$blockEntityPose();
		renderer.submit(state, local, queue, camera);
	}

	/**
	 * 26.3 的 {@code RenderType#prepare()} 会把 {@code RenderSystem} 的 modelview 烘焙进
	 * dynamic transforms，而它是在 {@code prepareFrame}（{@code renderToTexture} 返回<b>之后</b>）
	 * 才被调用的。
	 *
	 * <p>而 {@code ShadeSeparatingSuperByteBuffer#renderInto} 已经按传入的 pose 把顶点
	 * <b>预变换</b>过了 —— pose 里含着整套场景变换。于是顶点被变换两次：
	 * 一次在 CPU 上按 pose，一次在 GPU 上按 modelview。结果就是几何被推飞出屏幕，
	 * 表现为「buffer 里有 600 个顶点却什么都不显示」。
	 *
	 * <p>这里把 pose 退掉「场景变换」那一部分：顶点保持场景局部坐标，场景变换完全交给 modelview
	 * （由 {@code PonderPipRendererFix} 负责把 modelview 复位并把粒子 mul 进去的场景 pose 留下）。
	 *
	 * <p>但 pose 里还有两段是**语义的一部分**，必须原样复刻，否则部件位置就错了：
	 * <ul>
	 *   <li>{@code applyFade} 注入的 fadeVec 平移（见 {@link #create$fadeVecPose}）</li>
	 *   <li>blocks 的 animatedOffset —— 它由 {@code renderLayer} 里的
	 *       {@code transformMS(structureBuffer.getTransforms(), pt)} 写进 buffer 的<b>内部 transform</b>，
	 *       renderInto 时照样生效，所以这里<b>不要</b>再套一遍</li>
	 *   <li>BER 的 animatedOffset —— 它在 {@code renderFirst} 里是加到 poseStack 上的，
	 *       所以必须由 {@link #create$blockEntityPose} 补上</li>
	 * </ul>
	 */
	@Redirect(method = RENDER_LAYER,
		at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitCustomGeometry"
				+ "(Lcom/mojang/blaze3d/vertex/PoseStack;"
				+ "Lnet/minecraft/client/renderer/rendertype/RenderType;"
				+ "Lnet/minecraft/client/renderer/SubmitNodeCollector$CustomGeometryRenderer;)V"))
	private void create$submitWithoutPreTransform(SubmitNodeCollector queue, PoseStack poseStack,
												  RenderType renderType,
												  SubmitNodeCollector.CustomGeometryRenderer renderer) {
		queue.submitCustomGeometry(create$fadeVecPose(), renderType, renderer);
	}

	@Inject(method = RENDER_LAYER, at = @At("HEAD"))
	private void create$captureLayerParams(PonderLevel world, ChunkSectionLayer layer,
										  SubmitNodeCollector queue, Camera camera,
										  CameraRenderState cameraRenderState, PoseStack poseStack,
										  float fade, float pt,
										  CallbackInfo cir) {
		create$fade = fade;
		create$pt = pt;
	}

	/**
	 * 捕获 {@code renderBlockEntities} 的 partialTicks，并用它算当前的 fade 值
	 * （与 {@code AnimatedSceneElementBase#applyFade} 完全同源），供 BER 的 redirect 补 fadeVec 平移。
	 */
	@Inject(method = RENDER_BES, at = @At("HEAD"))
	private void create$captureBePt(PonderLevel world, PoseStack ms, SubmitNodeCollector queue,
									Camera camera, CameraRenderState cameraRenderState,
									PoseStack poseStack, float pt, CallbackInfo ci) {
		create$pt = pt;
		Object fade = create$field(this, "fade");
		if (fade == null) {
			create$fade = 1f;
			return;
		}
		try {
			create$fade = ((Number) fade.getClass()
				.getMethod("getValue", float.class)
				.invoke(fade, pt))
				.floatValue();
		} catch (Throwable t) {
			create$fade = 1f;
		}
	}

	private static Object create$field(Object target, String name) {
		for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
			try {
				Field field = type.getDeclaredField(name);
				field.setAccessible(true);
				return field.get(target);
			} catch (NoSuchFieldException ignored) {
			} catch (Throwable t) {
				return null;
			}
		}
		return null;
	}
}
