package com.simibubi.create.foundation.mixin;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.Create;

import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.ponder.api.client.level.PonderLevel;
import net.createmod.ponder.api.client.scene.Selection;
import net.createmod.ponder.impl.client.element.WorldSectionElementImpl;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 思索场景「方块不显示」的定位探针。
 *
 * <h3>已静态排除的假设</h3>
 * <ul>
 *   <li>注册 / 提交流程：粒子、弹窗、注释都能显示 ⇒ PiP 框架与 blit 完全正常</li>
 *   <li>schematic 装载：{@code NbtUtilsMixin} 修完后虚拟世界里是真方块</li>
 *   <li>顶点格式：26.3 的 {@code DefaultVertexFormat.BLOCK} = Position/Color/UV0/UV2（无 Normal），
 *       与 {@code ShadeSeparatingSuperByteBuffer#renderInto} 写的四个属性完全一致</li>
 *   <li>pipeline 过滤：{@code ChunkSectionLayer#pipeline(boolean)} 返回 final 字段，标识相等成立</li>
 *   <li>缓存 compartment：{@code PonderClient} 有注册，未注册会直接抛异常而不是静默</li>
 *   <li>mask / 坐标系：{@code SchematicLevel#blocks} 以本地坐标键，mask 用
 *       {@code globalPos.subtract(anchor)}，与 section 迭代出来的坐标一致</li>
 *   <li>fade / light：{@code lightCoordsFromFade} 的值域是 5..15，不存在"全黑"</li>
 * </ul>
 *
 * <h3>这一轮测两件事</h3>
 * <ol>
 *   <li><b>建模上游</b>：{@code buildStructureBuffer} 里逐个方块打印
 *       {@code getRenderShape()} / {@code collectParts} 得到的 parts 数 / quad 数。
 *       全为 0 ⇒ 模型根本没被收集，与渲染无关。</li>
 *   <li><b>产出</b>：{@code buildStructureBuffer} 返回的 buffer 有多少顶点。
 *       上游有货而这里是 0 ⇒ 数据在 {@code ShadeSeparatedResultConsumer} 那条链上被丢了
 *       （pipeline 过滤 / MeshData 为 null 等）。</li>
 * </ol>
 */
@Mixin(WorldSectionElementImpl.class)
public class WorldSectionElementMixin {

	private static final String BUILD_BUFFER = "buildStructureBuffer(Lnet/createmod/ponder/api/client/level/PonderLevel;"
		+ "Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;)"
		+ "Lnet/createmod/catnip/api/client/render/SuperByteBuffer;";

	private static int logged;

	@Inject(method = BUILD_BUFFER, at = @At("HEAD"))
	private void create$probeModel(PonderLevel world, ChunkSectionLayer layer,
								   CallbackInfoReturnable<SuperByteBuffer> cir) {
		if (logged > 3)
			return;
		logged++;
		Selection section = (Selection) create$field(this, "section");
		if (section == null) {
			Create.LOGGER.info("[ponder] 建模探针 section=null");
			return;
		}

		int[] shown = { 0 };
		int[] air = { 0 };
		int[] total = { 0 };
		section.forEach(pos -> {
			total[0]++;
			if (shown[0] >= 4)
				return;
			BlockState state = world.getBlockState(pos);
			if (state.isAir()) {
				air[0]++;
				if (shown[0] < 4) {
					shown[0]++;
					Create.LOGGER.info("[ponder] 建模 {} = AIR", pos);
				}
				return;
			}
			shown[0]++;
			int parts = -1;
			int quads = -1;
			String renderShape = state.getRenderShape()
				.name();
			try {
				BlockStateModel model = Minecraft.getInstance()
					.getModelManager()
					.getBlockStateModelSet()
					.get(state);
				List<BlockStateModelPart> collected = new ArrayList<>();
				model.collectParts(RandomSource.create(state.getSeed(pos)), collected);
				parts = collected.size();
				quads = 0;
				for (Direction d : Direction.values())
					for (BlockStateModelPart part : collected)
						quads += part.getQuads(d)
							.size();
				for (BlockStateModelPart part : collected)
					quads += part.getQuads(null)
						.size();
			} catch (Throwable t) {
				parts = -2;
				quads = -2;
			}
			Create.LOGGER.info("[ponder] 建模 {} = {} renderShape={} parts={} quads={}",
				pos, state.getBlock(), renderShape, parts, quads);
		});
		Create.LOGGER.info("[ponder] 建模小结 layer={} 位置总数={} 空气数(仅统计前4个之后的跳过)={}",
			layer, total[0], air[0]);
	}

	@Inject(method = BUILD_BUFFER, at = @At("RETURN"))
	private void create$reportBuffer(PonderLevel world, ChunkSectionLayer layer,
									 CallbackInfoReturnable<SuperByteBuffer> cir) {
		SuperByteBuffer buffer = cir.getReturnValue();
		if (buffer == null) {
			Create.LOGGER.info("[ponder] buildStructureBuffer layer={} 返回 null", layer);
			return;
		}
		int vertices = -1;
		try {
			Object template = create$field(buffer, "template");
			vertices = (int) template.getClass()
				.getMethod("vertexCount")
				.invoke(template);
		} catch (Throwable t) {
			vertices = -2;
		}
		Create.LOGGER.info("[ponder] buildStructureBuffer layer={} isEmpty={} 顶点数={}",
			layer, buffer.isEmpty(), vertices);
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
