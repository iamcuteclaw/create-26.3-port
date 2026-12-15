package com.simibubi.create.compat.vulkan;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.DeviceInfo;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.simibubi.create.Create;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import com.simibubi.create.Create;
import com.simibubi.create.compat.flywheel.FlywheelRenderContext;

import dev.engine_room.flywheel.api.model.IndexSequence;
import dev.engine_room.flywheel.api.model.Mesh;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;

import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.data.Iterate;
import net.createmod.catnip.api.math.AngleHelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

/**
 * Vulkan 路线 D —「Flywheel Bake → Vulkan Draw」全线版。
 *
 * <p>在 M3（单网格小齿轮）基础上扩展为<b>多桶实例化</b>：把 Create 的旋转运动学家族
 * （轴/大小齿轮/包裹齿轮/齿轮箱/离合器·齿轮切换器/创意马达/泵/磨石/碎轮/钻头）
 * 的旋转几何全部从 BER 搬到自建 renderpearl 管线上画。
 *
 * <h3>数据流</h3>
 * <pre>
 * Bake（懒加载，按 (模型来源, 朝向) 缓存）:
 *   Models.block(state) / Models.partial(partial, facing, TransformStack 风格旋转)
 *     → Mesh → CpuVertexList → 顶点减 0.5（枢轴 = 方块中心）→ 静态 GpuBuffer + 索引 GpuBuffer
 *
 * 实例（每帧，pass 之外）:
 *   LevelRenderState.blockEntityRenderStates（引擎已视锥剔除）
 *     → 过滤 KineticBlockEntity → 按类型选 mesh 桶
 *     → 角度公式与 BER 完全一致（getAngleForBe / getAngleForLargeCogShaft / gearbox 方向修正）
 *     → 实例缓冲（相机相对坐标 + 四元数 + packed light）
 *
 * Draw（每帧，pass 之内，solid 几何之后）:
 *   每个 mesh 桶一次 drawIndexed(instanceCount)
 * </pre>
 *
 * <h3>必须遵守的约束（M1~M3 踩过的坑，全线版继续有效）</h3>
 * <ul>
 *   <li>不能在 RenderPass 打开期间上传资源 — 一切上传/写入都在 pass 之外；</li>
 *   <li>深度比较必须 {@link CompareOp#GREATER_THAN_OR_EQUAL}（26.3 反向 Z），不写深度；</li>
 *   <li>颜色目标格式必须与 pass 附件完全一致 — 按格式备管线变体；</li>
 *   <li>顶点必须是相机相对坐标（ModelViewMat 只含旋转）；</li>
 *   <li>speed == 0 的构件也要画 — 否则静止时跳回 BER 造成「突然方块化」。</li>
 * </ul>
 */
public final class VulkanProbe {

	public static final Identifier PIPELINE_ID = Create.asResource("vulkan_probe");

	/**
	 * 总开关。M1 在 Intel Iris Xe（驱动 1.3.240）上会触发<b>原生崩溃</b>：
	 * JVM 以 NTSTATUS 0xFFFFFFFF 退出，没有 Java 异常、没有 crash-report，
	 * 时间点正好是第一次 draw 之后。疑似管线颜色附件格式与真实主目标不匹配，
	 * 无校验层时属未定义行为。
	 * 因此默认关闭，等在有校验层/更稳驱动的机器（N 卡）上继续 M1。
	 */
	private static final boolean ENABLED = true;

	private static final int RING = 2;

	/** 单帧、单个 mesh 桶最多提交的实例数。 */
	private static final int MAX_INSTANCES = 1024;

	/** 本帧由 Vulkan 路径接管的方块实体位置（BER 要给它们让位）。 */
	private static final java.util.Set<BlockPos> handledPositions = new java.util.HashSet<>();

	/** BER 查询：这个方块实体是不是已经被 Vulkan 路径接管了。 */
	public static boolean handles(BlockEntity be) {
		return !handledPositions.isEmpty() && handledPositions.contains(be.getBlockPos());
	}

	private static RenderPipeline pipeline;

	/** 按颜色格式准备的管线变体；绘制时按 pass 附件的真实格式挑选。 */
	private static final java.util.Map<com.mojang.renderpearl.api.GpuFormat, RenderPipeline> variants =
		new java.util.LinkedHashMap<>();

	/** 在 pass 之外写好的 DynamicTransforms 切片，pass 内只做绑定。 */
	private static com.mojang.renderpearl.api.buffers.GpuBufferSlice pendingTransforms;

	// ------------------------------------------------------------------
	// 网格桶：每个桶 = 一份静态几何 + 独立索引缓冲
	// ------------------------------------------------------------------

	/** 一个 mesh 桶：烘焙好的静态几何。 */
	private static class MeshBucket {
		final Object key;
		GpuBuffer vertexBuffer;
		GpuBuffer indexBuffer;
		int indexCount;
		/** 顶点是否已减 0.5（block 模型已减、partial 烘焙时已减，总归是中心枢轴）。 */
		final List<Instance> instances = new ArrayList<>();

		MeshBucket(Object key) {
			this.key = key;
		}
	}

	/** 每帧实例：相机相对位置 + 旋转 + packed light。 */
	private record Instance(float x, float y, float z, float qx, float qy, float qz, float qw, int light) {}

	private static final Map<Object, MeshBucket> buckets = new HashMap<>();
	private static boolean bakeFailedAny;

	private static final GpuBuffer[] ring = new GpuBuffer[RING];
	private static int ringIndex;
	private static int instanceTotal;

	private static boolean loggedOnce;
	private static boolean loggedBackend;

	private VulkanProbe() {
	}

	// ------------------------------------------------------------------
	// 注册
	// ------------------------------------------------------------------

	public static void registerPipelines(RegisterRenderPipelinesEvent event) {
		// stepRate 语义（Vulkan 后端 VulkanRenderPipeline 的字节码为准）：
		//   stepRate > 0  -> VK_VERTEX_INPUT_RATE_INSTANCE，divisor = stepRate（每实例数据）
		//   stepRate == 0 -> VK_VERTEX_INPUT_RATE_VERTEX（每顶点数据）
		// 每顶点属性必须用 builder(0)；写成 builder(1) 会让所有顶点读同一个实例，
		// 几何体塌成一个点 —— 表现为「draw 下发了、也不崩，但一个像素都没有」。
		// slot 0：每顶点（stepRate = 0）
		VertexFormat meshFormat = VertexFormat.builder(0)
			.addAttribute("Position", GpuFormat.RGB32_FLOAT)
			.addAttribute("Normal", GpuFormat.RGB32_FLOAT)
			.addAttribute("UV0", GpuFormat.RG32_FLOAT)
			.build();

		// slot 1：每实例（stepRate = 1 -> divisor 1）
		VertexFormat instanceFormat = VertexFormat.builder(1)
			.addAttribute("InstancePos", GpuFormat.RGB32_FLOAT)
			.addAttribute("InstanceQuat", GpuFormat.RGBA32_FLOAT)
			.addAttribute("InstanceLight", GpuFormat.R32_SINT)
			.build();

		// 关键：颜色目标格式必须与 pass 的颜色附件**完全一致**（Vulkan 硬性要求）。
		// 主渲染目标的格式取决于 HDR/OIT 配置，运行期才能确定，
		// 所以这里为每种可能格式各注册一条管线，绘制时按附件的真实格式挑。
		for (GpuFormat colorFormat : new GpuFormat[] { GpuFormat.RGBA8_UNORM, GpuFormat.RGBA16_FLOAT,
			GpuFormat.RGBA32_FLOAT }) {
			RenderPipeline variant = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
				.withLocation(Create.asResource("vulkan_probe_" + colorFormat.name()
					.toLowerCase(java.util.Locale.ROOT)))
				.withVertexShader(Create.asResource("core/vulkan_instance"))
				.withFragmentShader(Create.asResource("core/vulkan_instance"))
				.withVertexBinding(0, meshFormat)
				.withVertexBinding(1, instanceFormat)
				// 追加（不是替换）一个 combined image sampler，用来绑方块图集
				.withBindGroupLayout(com.mojang.renderpearl.api.pipeline.BindGroupLayout.builder()
					.withUniform("DiffuseTexture", com.mojang.renderpearl.api.pipeline.UniformType.COMBINED_IMAGE_SAMPLER)
					.build())
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
				.withColorTargetState(new ColorTargetState(Optional.empty(), colorFormat,
					ColorTargetState.WRITE_ALL))
				// 26.3 用反向 Z（近=1 远=0）→ 比较是 GEQUAL。
				// 必须写深度：不写的话同一桶内三角形互相不遮挡（画序决定层级），
				// 表现为齿轮箱/泵的传动杆侧面盖住顶面等透视错乱。
				// 「上一帧残留深度」只威胁 render RETURN（无深度附件）的旧绘制点，
				// 现在实际绘制在 executeSolid RETURN（pass 内，深度是本帧固体几何刚写的）。
				.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
				.withCull(false)
				.build();
			variants.put(colorFormat, variant);
			event.registerOptionalPipeline(variant);
		}

		pipeline = variants.get(GpuFormat.RGBA8_UNORM);
		Create.LOGGER.info("[vulkan] registered {} probe pipeline variants (full-line)", variants.size());
	}

	// ------------------------------------------------------------------
	// Bake：按 (来源, 朝向) 烘焙静态几何
	// ------------------------------------------------------------------

	/**
	 * 烘焙一个 mesh 桶。顶点统一转成「方块中心枢轴、相机无关」的局部空间：
	 * 坐标减 0.5，<b>不</b>预乘任何旋转 — 旋转完全由实例属性承担。
	 */
	private static MeshBucket bake(Object key, Model model) {
		MeshBucket bucket = new MeshBucket(key);
		if (model.meshes()
			.isEmpty()) {
			Create.LOGGER.warn("[vulkan] model has no meshes: {}", key);
			bakeFailedAny = true;
			return bucket;
		}

		Mesh mesh = model.meshes()
			.get(0)
			.mesh();

		CpuVertexList list = new CpuVertexList(mesh.vertexCount());
		mesh.write(list);

		int vc = mesh.vertexCount();
		ByteBuffer data = MemoryUtil.memAlloc(vc * 8 * Float.BYTES);
		data.order(ByteOrder.nativeOrder());
		for (int i = 0; i < vc; i++) {
			// 顶点减去 0.5，让模型绕自身中心旋转
			data.putFloat(list.x(i) - 0.5f);
			data.putFloat(list.y(i) - 0.5f);
			data.putFloat(list.z(i) - 0.5f);
			data.putFloat(list.normalX(i));
			data.putFloat(list.normalY(i));
			data.putFloat(list.normalZ(i));
			data.putFloat(list.u(i));
			data.putFloat(list.v(i));
		}
		data.flip();

		GpuDevice device = RenderSystem.getDevice();
		bucket.vertexBuffer = device.createBuffer(() -> "create-vulkan-mesh", GpuBuffer.USAGE_VERTEX, data);
		MemoryUtil.memFree(data);

		IndexSequence sequence = mesh.indexSequence();
		ByteBuffer indices = MemoryUtil.memAlloc(mesh.indexCount() * Integer.BYTES);
		sequence.fill(MemoryUtil.memAddress(indices), mesh.indexCount());
		bucket.indexBuffer =
			device.createBuffer(() -> "create-vulkan-index", GpuBuffer.USAGE_INDEX, indices);
		MemoryUtil.memFree(indices);
		bucket.indexCount = mesh.indexCount();

		Create.LOGGER.info("[vulkan] baked bucket '{}' -> {} vertices", key, vc);
		return bucket;
	}

	/**
	 * 取或烘焙「按方块状态烘焙的方块模型」桶（blockstate 轴向旋转已在几何里）。
	 * key 必须是<b>完整 BlockState</b>：同一方块的 axis=x / axis=y 烘焙出的几何不同，
	 * 按 Block 做 key 会让后到的轴错用先到的旋转。
	 */
	private static MeshBucket blockBucket(BlockState state) {
		return buckets.computeIfAbsent(state, $ -> bake(state, Models.block(state)));
	}

	/**
	 * 取或烘焙 partial 模型桶，把 {@code CreateBuffers.rotateToFace} 的朝向变换
	 * 在<b>烘焙时</b>应用到顶点上（运行时零 CPU 变换）。
	 *
	 * <p>与 {@code CreateBuffers#rotateToFace} 完全同序：
	 * {@code T(0.5) · rotY(horizontalAngle(facing)) · rotX(verticalAngle + extraVertical) · T(-0.5)}。
	 */
	private static MeshBucket partialBucket(Object key, PartialModel model, BlockState referenceState,
		Direction facing, float extraVertical) {
		return buckets.computeIfAbsent(key, $ -> {
			Model raw = Models.partial(model);
			Mesh mesh = raw.meshes()
				.get(0)
				.mesh();
			CpuVertexList list = new CpuVertexList(mesh.vertexCount());
			mesh.write(list);

			int vc = mesh.vertexCount();
			float hy = AngleHelper.horizontalAngle(facing);
			float vx = AngleHelper.verticalAngle(facing) + extraVertical;
			float radY = (float) Math.toRadians(hy);
			float radX = (float) Math.toRadians(vx);
			float cosY = (float) Math.cos(radY), sinY = (float) Math.sin(radY);
			float cosX = (float) Math.cos(radX), sinX = (float) Math.sin(radX);

			float[] out = new float[vc * 3];
			for (int i = 0; i < vc; i++) {
				float x = list.x(i) - 0.5f;
				float y = list.y(i) - 0.5f;
				float z = list.z(i) - 0.5f;
				// rotY
				float x1 = cosY * x + sinY * z;
				float z1 = -sinY * x + cosY * z;
				// rotX
				float y2 = cosX * y - sinX * z1;
				float z2 = sinX * y + cosX * z1;
				out[i * 3] = x1;
				out[i * 3 + 1] = y2;
				out[i * 3 + 2] = z2;
			}

			// 复用 bake 的缓冲布局，但顶点用烘焙后的
			MeshBucket bucket = new MeshBucket(key);
			ByteBuffer data = MemoryUtil.memAlloc(vc * 8 * Float.BYTES);
			data.order(ByteOrder.nativeOrder());
			for (int i = 0; i < vc; i++) {
				data.putFloat(out[i * 3]);
				data.putFloat(out[i * 3 + 1]);
				data.putFloat(out[i * 3 + 2]);
				data.putFloat(list.normalX(i));
				data.putFloat(list.normalY(i));
				data.putFloat(list.normalZ(i));
				data.putFloat(list.u(i));
				data.putFloat(list.v(i));
			}
			data.flip();
			GpuDevice device = RenderSystem.getDevice();
			bucket.vertexBuffer = device.createBuffer(() -> "create-vulkan-mesh", GpuBuffer.USAGE_VERTEX, data);
			MemoryUtil.memFree(data);

			IndexSequence sequence = mesh.indexSequence();
			ByteBuffer indices = MemoryUtil.memAlloc(mesh.indexCount() * Integer.BYTES);
			sequence.fill(MemoryUtil.memAddress(indices), mesh.indexCount());
			bucket.indexBuffer =
				device.createBuffer(() -> "create-vulkan-index", GpuBuffer.USAGE_INDEX, indices);
			MemoryUtil.memFree(indices);
			bucket.indexCount = mesh.indexCount();

			Create.LOGGER.info("[vulkan] baked partial bucket '{}' facing={} -> {} vertices", key, facing, vc);
			return bucket;
		});
	}

	// ------------------------------------------------------------------
	// 每帧：pass 之外收集实例
	// ------------------------------------------------------------------

	public static void prepareFrame(FlywheelRenderContext context) {
		if (!ENABLED)
			return;

		if (!loggedBackend) {
			loggedBackend = true;
			Create.LOGGER.info("[vulkan] backend check: name='{}' vulkanActive={} pipelineRegistered={}",
				backendName(), isVulkanActive(), pipeline != null);
		}

		if (!isVulkanActive() || pipeline == null)
			return;

		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null)
			return;

		// 关键：DynamicTransforms 必须在 pass 之外写好（等同资源上传）。
		pendingTransforms = RenderSystem.getDynamicUniforms()
			.writeTransform(new org.joml.Matrix4f(context.modelView()));

		for (MeshBucket bucket : buckets.values()) {
			if (bucket.vertexBuffer == null)
				continue;
			bucket.instances.clear();
		}
		handledPositions.clear();
		instanceTotal = 0;

		Vec3 camPos = context.cameraRenderState().pos;
		float time = AnimationTickHolder.getRenderTime();
		Frustum frustum = context.cameraRenderState().cullFrustum;

		for (BlockEntityRenderState renderState : context.levelRenderState().blockEntityRenderStates) {
			BlockPos p = renderState.blockPos;
			BlockEntity be = minecraft.level.getBlockEntity(p);
			if (!(be instanceof KineticBlockEntity kbe))
				continue;

			BlockState state = kbe.getBlockState();
			Axis axis;
			try {
				axis = KineticBlockEntityRenderer.getRotationAxisOf(kbe);
			} catch (Throwable t) {
				continue;
			}
			if (axis == null)
				continue;

			// 兜底剔除（正常情况下引擎已经剔过了）
			if (frustum != null && !frustum.isVisible(new AABB(p)))
				continue;

			// ⚠️ 不能因为 speed == 0 就跳过：那样构件一失去动力源，本路径就不再画它，
			// 而 handledPositions 少了这个位置 ⇒ BER 不再让位 ⇒ 同一个方块换成了
			// BER 那条渲染路径（另一套光照 + angle 突变成 offset 角），
			// 表现就是「失去动力源后直接方块化、没有过渡」。静止的构件也要继续画。
			int light = com.simibubi.create.foundation.render.LightHelper.getLightColor(minecraft.level, p);

			if (AllBlocks.COGWHEEL.has(state) || AllBlocks.LARGE_COGWHEEL.has(state)) {
				// 大小齿轮：blockstate 烘焙模型（轴向旋转已在几何里）
				// 大齿轮的齿要偏 11.25°（与 BER 的 getAngleForLargeCogShaft 一致）
				boolean large = ((CogWheelBlock) state.getBlock()).isLargeCog();
				MeshBucket bucket = blockBucket(state);
				if (bucket.vertexBuffer == null)
					continue;
				float angle = KineticBlockEntityRenderer.getAngleForBe(kbe, p, axis);
				addInstance(bucket, p, camPos, axis, angle, light);
				handledPositions.add(p.immutable());
				instanceTotal++;

			} else if (AllBlocks.SHAFT.has(state) || AllBlocks.ANDESITE_ENCASED_SHAFT.has(state)
				|| AllBlocks.BRASS_ENCASED_SHAFT.has(state) || AllBlocks.ENCASED_CHAIN_DRIVE.has(state)
				|| AllBlocks.METAL_GIRDER_ENCASED_SHAFT.has(state)
				|| AllBlocks.ADJUSTABLE_CHAIN_GEARSHIFT.has(state)) {
				// 轴家族：blockstate 烘焙模型
				MeshBucket bucket = blockBucket(state);
				if (bucket.vertexBuffer == null)
					continue;
				float angle = KineticBlockEntityRenderer.getAngleForBe(kbe, p, axis);
				addInstance(bucket, p, camPos, axis, angle, light);
				handledPositions.add(p.immutable());
				instanceTotal++;

			} else if (AllBlocks.GEARBOX.has(state)) {
				// 齿轮箱：四个半轴，各按 GearboxRenderer 的方向修正转
				addShaftHalves(kbe, p, state, camPos, time, light, true);
				handledPositions.add(p.immutable());
				instanceTotal++;

			} else if (AllBlocks.CLUTCH.has(state) || AllBlocks.GEARSHIFT.has(state)) {
				// 离合器/齿轮切换器：箱轴上的两个半轴，速度按 getRotationSpeedModifier 分
				addShaftHalves(kbe, p, state, camPos, time, light, false);
				handledPositions.add(p.immutable());
				instanceTotal++;

			} else if (AllBlocks.MECHANICAL_PUMP.has(state)) {
				// 泵：cog 桶按 FACING 朝向烘焙
				Direction facing = state.getValue(PumpBlock.FACING);
				MeshBucket bucket = partialBucket(key("pump_cog", facing), AllPartialModels.MECHANICAL_PUMP_COG,
					state, facing, 0);
				if (bucket.vertexBuffer == null)
					continue;
				float angle = KineticBlockEntityRenderer.getAngleForBe(kbe, p, axis);
				addInstance(bucket, p, camPos, axis, angle, light);
				handledPositions.add(p.immutable());
				instanceTotal++;

			} else if (AllBlocks.MILLSTONE.has(state)) {
				// 磨石：单 partial，无朝向
				MeshBucket bucket = partialBucket(key("millstone_cog", null), AllPartialModels.MILLSTONE_COG, state,
					Direction.SOUTH, 0);
				if (bucket.vertexBuffer == null)
					continue;
				float angle = KineticBlockEntityRenderer.getAngleForBe(kbe, p, axis);
				addInstance(bucket, p, camPos, axis, angle, light);
				handledPositions.add(p.immutable());
				instanceTotal++;

			} else if (AllBlocks.CRUSHING_WHEEL.has(state)) {
				// 碎轮：单 partial，无朝向
				MeshBucket bucket = partialBucket(key("crushing_wheel", null), AllPartialModels.CRUSHING_WHEEL, state,
					Direction.SOUTH, 0);
				if (bucket.vertexBuffer == null)
					continue;
				float angle = KineticBlockEntityRenderer.getAngleForBe(kbe, p, axis);
				addInstance(bucket, p, camPos, axis, angle, light);
				handledPositions.add(p.immutable());
				instanceTotal++;

			} else if (AllBlocks.MECHANICAL_DRILL.has(state)) {
				// 钻头：DRILL_HEAD 按 FACING 朝向烘焙
				Direction facing = state.getValue(com.simibubi.create.content.kinetics.drill.DrillBlock.FACING);
				MeshBucket bucket = partialBucket(key("drill_head", facing), AllPartialModels.DRILL_HEAD, state,
					facing, 0);
				if (bucket.vertexBuffer == null)
					continue;
				float angle = KineticBlockEntityRenderer.getAngleForBe(kbe, p, axis);
				addInstance(bucket, p, camPos, axis, angle, light);
				handledPositions.add(p.immutable());
				instanceTotal++;

			} else if (AllBlocks.TURNTABLE.has(state)) {
				// 转盘：单 partial
				MeshBucket bucket = partialBucket(key("turntable", null), AllPartialModels.TURNTABLE, state,
					Direction.SOUTH, 0);
				if (bucket.vertexBuffer == null)
					continue;
				float angle = KineticBlockEntityRenderer.getAngleForBe(kbe, p, axis);
				addInstance(bucket, p, camPos, axis, angle, light);
				handledPositions.add(p.immutable());
				instanceTotal++;
			}
		}

		if (isVulkanActive())
			Create.LOGGER.debug("[vulkan] frame instances: {} across buckets", instanceTotal);
	}

	/** 齿轮箱 / 离合器·切换器的半轴：SHAFT_HALF 桶按 facing 烘焙，逐方向提交。 */
	private static void addShaftHalves(KineticBlockEntity be, BlockPos p, BlockState state, Vec3 camPos,
		float time, int light, boolean gearbox) {
		Axis boxAxis = state.getValue(BlockStateProperties.AXIS);
		for (Direction direction : Iterate.directions) {
			Axis axis = direction.getAxis();
			if (gearbox ? boxAxis == axis : boxAxis != axis)
				continue;

			MeshBucket bucket = partialBucket(key("shaft_half", direction), AllPartialModels.SHAFT_HALF, state,
				direction, 0);
			if (bucket.vertexBuffer == null)
				continue;

			float angle;
			if (gearbox) {
				// GearboxRenderer 的方向修正
				float offset = KineticBlockEntityRenderer.getRotationOffsetForPosition(be, p, axis);
				angle = (time * be.getSpeed() * 3f / 10) % 360;
				if (be.getSpeed() != 0 && be.hasSource()) {
					BlockPos source = be.source.subtract(be.getBlockPos());
					Direction sourceFacing = Direction.getApproximateNearest(source.getX(), source.getY(),
						source.getZ());
					if (sourceFacing.getAxis() == axis)
						angle *= sourceFacing == direction ? 1 : -1;
					else if (sourceFacing.getAxisDirection() == direction.getAxisDirection())
						angle *= -1;
				}
				angle += offset;
				angle = angle / 180f * (float) Math.PI;
			} else {
				// SplitShaftRenderer：速度按 modifier 分
				float offset = KineticBlockEntityRenderer.getRotationOffsetForPosition(be, p, axis);
				angle = (time * be.getSpeed() * 3f / 10) % 360;
				float modifier = be instanceof com.simibubi.create.content.kinetics.transmission.SplitShaftBlockEntity ss
					? ss.getRotationSpeedModifier(direction) : 1f;
				angle *= modifier;
				angle += offset;
				angle = angle / 180f * (float) Math.PI;
			}

			addInstance(bucket, p, camPos, axis, angle, light);
			instanceTotal++;
		}
	}

	private static Object key(String family, Direction facing) {
		return facing == null ? family : family + ":" + facing.name();
	}

	private static void addInstance(MeshBucket bucket, BlockPos p, Vec3 camPos, Axis axis, float angle, int light) {
		if (bucket.instances.size() >= MAX_INSTANCES)
			return;
		org.joml.Quaternionf total = new org.joml.Quaternionf();
		if (axis == Axis.X)
			total.rotateX(angle);
		else if (axis == Axis.Z)
			total.rotateZ(angle);
		else
			total.rotateY(angle);
		bucket.instances.add(new Instance(
			(float) (p.getX() + 0.5 - camPos.x),
			(float) (p.getY() + 0.5 - camPos.y),
			(float) (p.getZ() + 0.5 - camPos.z),
			total.x(), total.y(), total.z(), total.w(), light));
	}

	// ------------------------------------------------------------------
	// pass 之内：只做绘制
	// ------------------------------------------------------------------

	public static void draw(RenderPass pass) {
		if (!ENABLED || !isVulkanActive())
			return;

		if (pendingTransforms == null)
			return;

		// 从 pass 的颜色附件里读出真实格式，按格式挑对应的管线变体。
		com.mojang.renderpearl.api.GpuFormat passFormat = null;
		try {
			java.util.List<com.mojang.renderpearl.api.commands.RenderPassDescriptor.Attachment<java.util.Optional<org.joml.Vector4fc>>> attachments =
				((com.simibubi.create.foundation.mixin.compat.vulkan.FrontendRenderPassAccessor) pass)
					.create$colorAttachments();
			if (!attachments.isEmpty() && attachments.get(0)
				.textureView() != null && attachments.get(0)
					.textureView()
					.texture() != null)
				passFormat = attachments.get(0)
					.textureView()
					.texture()
					.getFormat();
		} catch (Throwable t) {
			return;
		}

		RenderPipeline chosen = passFormat == null ? null : variants.get(passFormat);
		if (chosen == null) {
			if (!loggedOnce) {
				loggedOnce = true;
				Create.LOGGER.info("[vulkan] no pipeline variant for pass format {} -> skipping draw", passFormat);
			}
			return;
		}

		CompiledRenderPipeline compiledChosen = RenderSystem.getCompiledPipelineNullable(chosen);
		if (compiledChosen == null)
			return;

		// 逐桶绘制
		pass.setPipeline(compiledChosen);
		// snippet 的 bind group layout 里包含 DynamicTransforms（ModelViewMat/ModelOffset/TextureMat
		// 都在这个 UBO 里），而 RenderSystem.bindDefaultUniforms 只绑 Projection/Fog/Globals，
		// 所以必须自己绑。切片已在 prepareFrame（pass 外）写入。
		pass.setUniform("DynamicTransforms", pendingTransforms);

		// 绑定方块图集
		net.minecraft.client.renderer.texture.AbstractTexture atlas =
			Minecraft.getInstance()
				.getTextureManager()
				.getTexture(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS);
		if (atlas != null)
			pass.setUniform("DiffuseTexture", atlas.getTextureView(), atlas.getSampler());

		int drawnBuckets = 0;
		for (MeshBucket bucket : buckets.values()) {
			if (bucket.vertexBuffer == null || bucket.instances.isEmpty())
				continue;

			// 实例缓冲：本帧数据，环形复用
			ByteBuffer inst = MemoryUtil.memAlloc(bucket.instances.size() * 8 * Float.BYTES);
			inst.order(ByteOrder.nativeOrder());
			for (Instance in : bucket.instances) {
				inst.putFloat(in.x());
				inst.putFloat(in.y());
				inst.putFloat(in.z());
				inst.putFloat(in.qx());
				inst.putFloat(in.qy());
				inst.putFloat(in.qz());
				inst.putFloat(in.qw());
				inst.putInt(in.light()); // R32_SINT，直接写 int（putFloat 会写错字节）
			}
			inst.flip();

			try {
				GpuBuffer buffer = RenderSystem.getDevice()
					.createBuffer(() -> "create-vulkan-instances", GpuBuffer.USAGE_VERTEX, inst);
				int previous = ringIndex;
				ring[previous] = closeAndReplace(buffer, ring[previous]);
				ringIndex = (ringIndex + 1) % RING;

				pass.setVertexBuffer(0, bucket.vertexBuffer.slice());
				pass.setVertexBuffer(1, ring[previous].slice());
				pass.setIndexBuffer(bucket.indexBuffer, com.mojang.renderpearl.api.pipeline.IndexType.INT);
				pass.drawIndexed(bucket.indexCount, bucket.instances.size(), 0, 0, 0);
				drawnBuckets++;
			} finally {
				MemoryUtil.memFree(inst);
			}
		}

		if (!loggedOnce) {
			loggedOnce = true;
			Create.LOGGER.info("[vulkan] full-line draw: {} buckets this frame", drawnBuckets);
		}
	}

	// ------------------------------------------------------------------
	// 工具
	// ------------------------------------------------------------------

	/** Vulkan 后端才启用；OpenGL 下走 Flywheel，不需要这条路径。 */
	public static boolean isVulkanActive() {
		String backend = backendName();
		return backend != null && backend.toLowerCase(Locale.ROOT)
			.contains("vulkan");
	}

	private static String backendName() {
		try {
			DeviceInfo info = RenderSystem.getDevice()
				.getDeviceInfo();
			return String.valueOf(info.backendName());
		} catch (Throwable t) {
			return "<unavailable: " + t.getClass()
				.getSimpleName() + ">";
		}
	}

	private static GpuBuffer closeAndReplace(GpuBuffer fresh, GpuBuffer old) {
		if (old != null && !old.isClosed())
			old.close();
		return fresh;
	}

}
