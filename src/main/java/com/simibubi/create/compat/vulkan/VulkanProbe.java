package com.simibubi.create.compat.vulkan;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Locale;
import java.util.Optional;

import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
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
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityVisual;
import com.simibubi.create.Create;
import com.simibubi.create.compat.flywheel.FlywheelRenderContext;

import dev.engine_room.flywheel.api.model.IndexSequence;
import dev.engine_room.flywheel.api.model.Mesh;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;

import net.createmod.catnip.api.client.animation.AnimationTickHolder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * Vulkan 路线 D 的里程碑 M1：用 26.3 原生 renderpearl API 画一个立方体，
 * 证明「自定义 RenderPipeline + 顶点缓冲 + 实例化绘制」在 Vulkan 下能跑通、深度正确。
 *
 * <h3>为什么需要这一层</h3>
 * Flywheel 只有 GL 后端（`backend/gl`），在 Vulkan 上跑不了；它的 GLSL 文本生成器也无法
 * 直接产 SPIR-V。所以 Vulkan 下必须由 Create 自己用 renderpearl 画。
 *
 * <h3>M1 的取舍</h3>
 * 顶点在 CPU 侧按世界坐标算好、每帧上传一个小缓冲，shader 只做
 * {@code ProjMat * ModelViewMat}。这样不需要自己接管实例缓冲，
 * 只验证三件事：<b>管线能编译、能画、深度与主 pass 一致</b>。
 *
 * <p>M3 会把变换搬到实例属性里（`VertexFormat.builder(stepRate)`），
 * 网格也会改成按 `(模型, 方块状态)` 缓存的静态缓冲。
 *
 * <h3>必须遵守的约束（今天踩过的坑）</h3>
 * <ul>
 *   <li><b>不能在 RenderPass 打开期间上传资源</b>，所以顶点上传放在
 *       {@code LevelRenderer#render} 开头（pass 之外），绘制才在 pass 内；</li>
 *   <li>深度比较必须是 {@link CompareOp#GREATER_THAN_OR_EQUAL} —— 26.3 用反向 Z；</li>
 *   <li>资源要显式释放，按帧轮换两个缓冲，避免用的是 GPU 还在读的那块。</li>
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

	/** 单帧最多提交的实例数。 */
	private static final int MAX_INSTANCES = 512;

	/** 本帧由 Vulkan 路径接管的方块实体位置（BER 要给它们让位）。 */
	private static final java.util.Set<BlockPos> handledPositions = new java.util.HashSet<>();

	/** BER 查询：这个方块实体是不是已经被 Vulkan 路径接管了。 */
	public static boolean handles(BlockEntity be) {
		return !handledPositions.isEmpty() && handledPositions.contains(be.getBlockPos());
	}

	/** 每帧顶点数据：立方体 12 个三角形 = 36 顶点。 */
	private static final int VERTEX_COUNT = 36;
	private static final int FLOATS_PER_VERTEX = 7; // xyz + rgba

	private static RenderPipeline pipeline;

	/** 按颜色格式准备的管线变体；绘制时按 pass 附件的真实格式挑选。 */
	private static final java.util.Map<com.mojang.renderpearl.api.GpuFormat, RenderPipeline> variants =
		new java.util.LinkedHashMap<>();

	/** 在 pass 之外写好的 DynamicTransforms 切片，pass 内只做绑定。 */
	private static com.mojang.renderpearl.api.buffers.GpuBufferSlice pendingTransforms;

	private static final GpuBuffer[] ring = new GpuBuffer[RING];
	private static int ringIndex;

	/** 网格缓冲：静态，只上传一次。 */
	private static GpuBuffer meshBuffer;
	/** 本帧的实例数量。 */
	private static int instanceCount;

	private static boolean loggedOnce;
	private static boolean loggedMismatch;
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
				// **不写深度**：写深度会让上一帧残留的深度把这一帧的齿轮挡住，
				// 表现为「停下后动效不清除 / 贴图对不上」。我们之间互不遮挡，不需要写。
				.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
				.withCull(false)
				.build();
			variants.put(colorFormat, variant);
			event.registerOptionalPipeline(variant);
		}

		pipeline = variants.get(GpuFormat.RGBA8_UNORM);
		Create.LOGGER.info("[vulkan] registered {} probe pipeline variants: {}", variants.size(),
			variants.keySet());
	}

	// ------------------------------------------------------------------
	// 每帧：pass 之外准备顶点
	// ------------------------------------------------------------------

	public static void prepareFrame(FlywheelRenderContext context) {
		if (!ENABLED)
			return;

		if (!loggedBackend) {
			loggedBackend = true;
			String name = backendName();
			Create.LOGGER.info("[vulkan] backend check: name='{}' vulkanActive={} pipelineRegistered={}",
				name, isVulkanActive(), pipeline != null);
		}

		if (!isVulkanActive() || pipeline == null)
			return;

		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null)
			return;

		// 关键：ModelViewMat 是 cameraState.viewRotationMatrix —— **只旋转、不含平移**，
		// 也就是说顶点必须是「相机相对坐标」（Flywheel 自己的实例数据也是这么做的）。
		// 之前传绝对世界坐标，模型会被丢到 ~|世界原点| 格外。
		Vec3 look = minecraft.player.getLookAngle();

		// 关键：DynamicTransforms 必须在 pass 之外写好。
		// writeTransform 是 CPU->GPU 的内存写入（等同资源上传），
		// 在 RenderPass 打开期间做会出问题（之前 Uploading texture 崩溃就是同一类原因）。
		pendingTransforms = RenderSystem.getDynamicUniforms()
			.writeTransform(new org.joml.Matrix4f(context.modelView()));

		// M3：网格是静态的（只上传一次），每帧只更新实例数据。
		BakedMesh mesh = bakedMesh();
		if (mesh == null)
			return;

		if (meshBuffer == null) {
			ByteBuffer data = MemoryUtil.memAlloc(mesh.vertexCount * 8 * Float.BYTES);
			data.order(java.nio.ByteOrder.nativeOrder());
			float[] pos = mesh.positions;
			float[] nrm = mesh.normals;
			float[] uv = mesh.uvs;
			for (int i = 0; i < mesh.vertexCount; i++) {
				// 顶点减去 0.5，让模型绕自身中心旋转
				data.putFloat(pos[i * 3] - 0.5f);
				data.putFloat(pos[i * 3 + 1] - 0.5f);
				data.putFloat(pos[i * 3 + 2] - 0.5f);
				data.putFloat(nrm[i * 3]);
				data.putFloat(nrm[i * 3 + 1]);
				data.putFloat(nrm[i * 3 + 2]);
				data.putFloat(uv[i * 2]);
				data.putFloat(uv[i * 2 + 1]);
			}
			data.flip();
			meshBuffer = RenderSystem.getDevice()
				.createBuffer(() -> "create-vulkan-mesh", GpuBuffer.USAGE_VERTEX, data);
			MemoryUtil.memFree(data);
			Create.LOGGER.info("[vulkan] mesh buffer uploaded: {} vertices", mesh.vertexCount);
		}

		// M3b：扫描玩家附近的**真实**齿轮，用 Create 自己的角度算法驱动。
		// 角度公式与 KineticBlockEntityRenderer#getAngleForBe 完全一致，
		// 所以画出来的转速/朝向和原版 BER 渲染分毫不差。
		Vec3 camPos = context.cameraRenderState().pos;
		float time = AnimationTickHolder.getRenderTime();

		net.minecraft.client.renderer.culling.Frustum frustum = context.cameraRenderState().cullFrustum;
		handledPositions.clear();

		// Plan D+ 第 2 步：数据源从「玩家周围固定半径的方块扫描」换成
		// **引擎每帧算好的 blockEntityRenderStates**（LevelRenderState）。
		// 好处：
		//   - 覆盖整个已渲染视野，不受固定半径限制（大工厂几千个方块实体都能画到）
		//   - 引擎已经做过了 section 级视锥剔除，我们不用再自己筛
		int count = 0;
		ByteBuffer inst = MemoryUtil.memAlloc(MAX_INSTANCES * 7 * Float.BYTES);
		inst.order(java.nio.ByteOrder.nativeOrder());
		for (net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState renderState :
			context.levelRenderState().blockEntityRenderStates) {
			if (count >= MAX_INSTANCES)
				break;
			BlockPos p = renderState.blockPos;
			BlockEntity be = minecraft.level.getBlockEntity(p);
			if (!(be instanceof KineticBlockEntity kbe))
				continue;
			BlockState state = kbe.getBlockState();
			if (!AllBlocks.COGWHEEL.has(state))
				continue;
			// 兜底剔除（正常情况下引擎已经剔过了）
			if (frustum != null && !frustum.isVisible(new net.minecraft.world.phys.AABB(p)))
				continue;
			// ⚠️ 不能因为 speed == 0 就跳过：那样构件一失去动力源，本路径就不再画它，
			// 而 handledPositions 少了这个位置 ⇒ BER 的 mixin 不再让位 ⇒ **同一个方块
			// 换成了 BER 那条渲染路径**（另一套光照 + 公式里 angle 突变成 offset 角），
			// 表现就是「失去动力源后直接方块化、没有过渡」。
			// 静止的构件也要继续由本路径画，角度自然停在原地。
			Direction.Axis axis = state.getValue(BlockStateProperties.AXIS);

			// 角度用与 BER 完全相同的公式（含 partial tick），
			// 这样两条路径在交接时角度一致，不会跳。
			float angle = KineticBlockEntityRenderer.getAngleForBe(kbe, p, axis);

			// 位置：方块中心，转成相机相对坐标
			inst.putFloat((float) (p.getX() + 0.5 - camPos.x));
			inst.putFloat((float) (p.getY() + 0.5 - camPos.y));
			inst.putFloat((float) (p.getZ() + 0.5 - camPos.z));

			// 旋转：**照抄 Create 小齿轮的实际做法**
			// (KineticBlockEntityRenderer#standardKineticRotationTransform)：
			//   模型 = 按方块状态烘焙的普通方块模型（blockstate 的轴向旋转已在里面）
			//   旋转 = 绕**世界轴**（Direction.get(POSITIVE, axis)），
			//         rotateCentered(angle, dir) = T(0.5)·rotateAxis(angle, dir)·T(-0.5)
			// 我们顶点已减去 0.5（枢轴就是方块中心），所以只需要绕世界轴转。
			//
			// 之前错误：模型用 partial（不含 blockstate 旋转）+ 额外套 R_face + 绕模型自身轴
			//           → X/Z 轴的齿轮歪 90°、转向相反。
			org.joml.Quaternionf total = new org.joml.Quaternionf();
			if (axis == Direction.Axis.X)
				total.rotateX(angle);
			else if (axis == Direction.Axis.Z)
				total.rotateZ(angle);
			else
				total.rotateY(angle);
			inst.putFloat(total.x());
			inst.putFloat(total.y());
			inst.putFloat(total.z());
			inst.putFloat(total.w());
			handledPositions.add(p.immutable());
			count++;
		}
		inst.flip();
		if (count == 0) {
			MemoryUtil.memFree(inst);
			Create.LOGGER.info("[vulkan] no spinning cogwheels found near player");
			return;
		}
		Create.LOGGER.info("[vulkan] found {} spinning cogwheels", count);

		try {
			GpuBuffer buffer = RenderSystem.getDevice()
				.createBuffer(() -> "create-vulkan-instances", GpuBuffer.USAGE_VERTEX, inst);
			int previous = ringIndex;
			ring[previous] = closeAndReplace(buffer, ring[previous]);
			ringIndex = (ringIndex + 1) % RING;
			instanceCount = count;
		} finally {
			MemoryUtil.memFree(inst);
		}
	}

	// ------------------------------------------------------------------
	// M2a：烘焙 Create 的方块模型
	// ------------------------------------------------------------------

	/** 烘焙结果：顶点坐标（方块空间）+ 索引缓冲。 */
	private static class BakedMesh {
		final float[] positions;
		final float[] normals;
		final float[] uvs;
		final int vertexCount;
		final ByteBuffer indices;
		final int indexCount;
		float[] min;
		float[] max;
		/** 顶点坐标的缩放：若烘焙出来是 vanilla 的 0..16 单位，需要 /16 才是一个方块。 */
		float scale = 1.0f;

		BakedMesh(float[] positions, float[] normals, float[] uvs, int vertexCount, ByteBuffer indices,
				   int indexCount) {
			this.positions = positions;
			this.normals = normals;
			this.uvs = uvs;
			this.vertexCount = vertexCount;
			this.indices = indices;
			this.indexCount = indexCount;
		}
	}

	private static BakedMesh cachedMesh;
	private static GpuBuffer indexBuffer;
	private static boolean bakeFailed;

	private static BakedMesh bakedMesh() {
		if (cachedMesh != null)
			return cachedMesh;
		if (bakeFailed)
			return null;

		try {
			// 用「按方块状态烘焙的方块模型」：和 Create 的 CachedBuffers.block(state) 同源，
			// blockstate 的轴向旋转（x/y rotation）已经在几何里了。
			// 之前用 partial 模型（无状态）→ X/Z 轴的齿轮模型没摆正。
			BlockState state = AllBlocks.COGWHEEL.getDefaultState();
			Model model = Models.block(state);
			if (model.meshes()
				.isEmpty()) {
				bakeFailed = true;
				Create.LOGGER.warn("[vulkan] model has no meshes: {}", state);
				return null;
			}

			Model.ConfiguredMesh configured = model.meshes()
				.get(0);
			Mesh mesh = configured.mesh();

			CpuVertexList list = new CpuVertexList(mesh.vertexCount());
			mesh.write(list);

			IndexSequence sequence = mesh.indexSequence();
			ByteBuffer indices = MemoryUtil.memAlloc(mesh.indexCount() * Integer.BYTES);
			sequence.fill(MemoryUtil.memAddress(indices), mesh.indexCount());

			cachedMesh = new BakedMesh(list.positions(), list.normals(), list.uvs(), mesh.vertexCount(), indices,
				mesh.indexCount());

			// 诊断：顶点的坐标空间到底是 0..1 还是 vanilla 的 0..16
			float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
			float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
			for (int i = 0; i < cachedMesh.vertexCount; i++) {
				minX = Math.min(minX, cachedMesh.positions[i * 3]);
				minY = Math.min(minY, cachedMesh.positions[i * 3 + 1]);
				minZ = Math.min(minZ, cachedMesh.positions[i * 3 + 2]);
				maxX = Math.max(maxX, cachedMesh.positions[i * 3]);
				maxY = Math.max(maxY, cachedMesh.positions[i * 3 + 1]);
				maxZ = Math.max(maxZ, cachedMesh.positions[i * 3 + 2]);
			}
			cachedMesh.min = new float[] { minX, minY, minZ };
			cachedMesh.max = new float[] { maxX, maxY, maxZ };
			Create.LOGGER.info(
				"[vulkan] baked {} -> {} vertices, {} indices, bounds min=({},{},{}) max=({},{},{})",
				state, cachedMesh.vertexCount, cachedMesh.indexCount, minX, minY, minZ, maxX, maxY, maxZ);
			return cachedMesh;
		} catch (Throwable t) {
			bakeFailed = true;
			Create.LOGGER.warn("[vulkan] baking failed: {}", t.toString());
			return null;
		}
	}

	// ------------------------------------------------------------------
	// pass 之内：只做绘制
	// ------------------------------------------------------------------

	public static void draw(RenderPass pass) {
		if (!ENABLED || !isVulkanActive())
			return;

		GpuBuffer buffer = ring[ringIndex];
		if (buffer == null || buffer.isClosed())
			return;

		CompiledRenderPipeline compiled = RenderSystem.getCompiledPipelineNullable(pipeline);
		if (compiled == null) {
			if (!loggedOnce) {
				loggedOnce = true;
				Create.LOGGER.warn("[vulkan] probe pipeline is not compiled yet - skipping draw");
			}
			return;
		}

		if (!loggedOnce) {
			loggedOnce = true;
			Create.LOGGER.info("[vulkan] probe pipeline compiled, drawing {} vertices", VERTEX_COUNT);
		}

		// renderpearl 在 setPipeline 时校验「管线颜色目标数 == pass 颜色附件数」，
		// 不匹配会直接抛 IllegalStateException（进而让游戏崩溃）。
		// 这里先比对，不匹配就跳过绘制，把数据打印出来再说。
		// 从 pass 的颜色附件里读出真实格式，按格式挑对应的管线变体。
		com.mojang.renderpearl.api.GpuFormat passFormat = null;
		int attachmentCount = -1;
		try {
			java.util.List<com.mojang.renderpearl.api.commands.RenderPassDescriptor.Attachment<java.util.Optional<org.joml.Vector4fc>>> attachments =
				((com.simibubi.create.foundation.mixin.compat.vulkan.FrontendRenderPassAccessor) pass)
					.create$colorAttachments();
			attachmentCount = attachments.size();
			if (attachmentCount > 0 && attachments.get(0)
				.textureView() != null && attachments.get(0)
					.textureView()
					.texture() != null)
				passFormat = attachments.get(0)
					.textureView()
					.texture()
					.getFormat();
		} catch (Throwable t) {
			attachmentCount = -1;
		}

		RenderPipeline chosen = passFormat == null ? null : variants.get(passFormat);
		if (chosen == null) {
			if (!loggedMismatch) {
				loggedMismatch = true;
				Create.LOGGER.info(
					"[vulkan] no pipeline variant for pass format {} (attachments={}, known={}) -> skipping draw",
					passFormat, attachmentCount, variants.keySet());
			}
			return;
		}

		CompiledRenderPipeline compiledChosen = RenderSystem.getCompiledPipelineNullable(chosen);
		if (compiledChosen == null) {
			if (!loggedOnce) {
				loggedOnce = true;
				Create.LOGGER.info("[vulkan] chosen variant is not compiled yet - skipping draw");
			}
			return;
		}
		compiled = compiledChosen;

		pass.setPipeline(compiled);
		// snippet 的 bind group layout 里包含 DynamicTransforms（ModelViewMat/ModelOffset/TextureMat
		// 都在这个 UBO 里），而 RenderSystem.bindDefaultUniforms 只绑 Projection/Fog/Globals，
		// 所以必须自己绑。切片已在 prepareFrame（pass 外）写入。
		if (pendingTransforms != null)
			pass.setUniform("DynamicTransforms", pendingTransforms);

		BakedMesh mesh = bakedMesh();
		if (mesh == null || meshBuffer == null || instanceCount <= 0)
			return;
		if (indexBuffer == null) {
			indexBuffer = RenderSystem.getDevice()
				.createBuffer(() -> "create-vulkan-probe-index", GpuBuffer.USAGE_INDEX, mesh.indices);
		}

		// 绑定方块图集（vanilla 把所有命名空间的 textures/block/*.png 拼进这张图集）
		net.minecraft.client.renderer.texture.AbstractTexture atlas =
			Minecraft.getInstance()
				.getTextureManager()
				.getTexture(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS);
		if (atlas != null)
			pass.setUniform("DiffuseTexture", atlas.getTextureView(), atlas.getSampler());

		// slot 0 = 网格（每顶点），slot 1 = 实例（每实例）
		pass.setVertexBuffer(0, meshBuffer.slice());
		pass.setVertexBuffer(1, buffer.slice());
		pass.setIndexBuffer(indexBuffer, com.mojang.renderpearl.api.pipeline.IndexType.INT);
		pass.drawIndexed(mesh.indexCount, instanceCount, 0, 0, 0);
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

	/** 轴对齐立方体的 12 个三角形，顶点为世界坐标，颜色橙色。 */
	private static ByteBuffer buildCube(Vector3fc c, float half) {
		ByteBuffer out = MemoryUtil.memAlloc(VERTEX_COUNT * FLOATS_PER_VERTEX * Float.BYTES);
		out.order(ByteOrder.nativeOrder());

		float x0 = c.x() - half, x1 = c.x() + half;
		float y0 = c.y() - half, y1 = c.y() + half;
		float z0 = c.z() - half, z1 = c.z() + half;

		// +X
		quad(out, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
		// -X
		quad(out, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
		// +Y
		quad(out, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
		// -Y
		quad(out, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
		// +Z
		quad(out, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
		// -Z
		quad(out, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);

		out.flip();
		return out;
	}

	private static void quad(ByteBuffer out, float ax, float ay, float az, float bx, float by, float bz,
							 float cx, float cy, float cz, float dx, float dy, float dz) {
		vertex(out, ax, ay, az);
		vertex(out, bx, by, bz);
		vertex(out, cx, cy, cz);
		vertex(out, ax, ay, az);
		vertex(out, cx, cy, cz);
		vertex(out, dx, dy, dz);
	}

	private static void vertex(ByteBuffer out, float x, float y, float z) {
		out.putFloat(x);
		out.putFloat(y);
		out.putFloat(z);
		out.putFloat(1.0f);
		out.putFloat(0.55f);
		out.putFloat(0.15f);
		out.putFloat(1.0f);
	}
}
