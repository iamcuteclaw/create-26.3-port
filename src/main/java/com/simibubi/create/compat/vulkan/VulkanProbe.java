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
import com.simibubi.create.Create;
import com.simibubi.create.compat.flywheel.FlywheelRenderContext;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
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

	/** 每帧顶点数据：立方体 12 个三角形 = 36 顶点。 */
	private static final int VERTEX_COUNT = 36;
	private static final int FLOATS_PER_VERTEX = 7; // xyz + rgba

	private static RenderPipeline pipeline;

	/** 在 pass 之外写好的 DynamicTransforms 切片，pass 内只做绑定。 */
	private static com.mojang.renderpearl.api.buffers.GpuBufferSlice pendingTransforms;

	private static final GpuBuffer[] ring = new GpuBuffer[RING];
	private static int ringIndex;

	private static boolean loggedOnce;
	private static boolean loggedMismatch;
	private static boolean loggedBackend;

	private VulkanProbe() {
	}

	// ------------------------------------------------------------------
	// 注册
	// ------------------------------------------------------------------

	public static void registerPipelines(RegisterRenderPipelinesEvent event) {
		VertexFormat format = VertexFormat.builder(1)
			.addAttribute("Position", GpuFormat.RGB32_FLOAT)
			.addAttribute("Color", GpuFormat.RGBA32_FLOAT)
			.build();

		// 关键：必须基于 vanilla 的 snippet 构建，它带上了 Projection / DynamicTransforms
		// 等默认 UBO 的 bind group layout。否则编译期会报
		// ShaderCompileException: Unable to find shader defined uniform (Projection)。
		pipeline = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
			.withLocation(PIPELINE_ID)
			.withVertexShader(Create.asResource("core/vulkan_probe"))
			.withFragmentShader(Create.asResource("core/vulkan_probe"))
			.withVertexBinding(0, format)
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
			// 不要覆盖颜色附件格式：snippet 里的才与主渲染目标一致。
			// 之前硬编码 RGBA8_UNORM，管线能编译但 draw 不产生任何像素。
			// 反向 Z：近处深度大，所以「更近」用 >=\u3000比较
			// TEMP(M1 排障)：先无条件通过且不写深度，用来区分「没画出来」和「深度不对」
			.withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
			.withCull(false)
			.build();

		// 用 optional：即使这条探针管线编译失败，也不要拖垮整个着色器重载（那会导致黑屏）。
		Create.LOGGER.info("[vulkan] probe vertex format: size={} stepRate={}", format.getVertexSize(),
			format.getStepRate());
		Create.LOGGER.info("[vulkan] our color target states: {}",
			pipeline.getColorTargetStates()
				.size());
		dumpVanillaColorTargets();
		event.registerOptionalPipeline(pipeline);
		Create.LOGGER.info("[vulkan] registered probe render pipeline {}", PIPELINE_ID);
	}

	/** 把 vanilla 各管线的颜色目标状态（数量 + 格式）打出来，供挑选。 */
	private static void dumpVanillaColorTargets() {
		try {
			java.util.Map<net.minecraft.resources.Identifier,
				com.mojang.renderpearl.api.pipeline.RenderPipeline> map =
					com.simibubi.create.foundation.mixin.compat.vulkan.RenderPipelinesAccessor.create$pipelinesByLocation();
			if (map == null) {
				Create.LOGGER.info("[vulkan] vanilla pipeline registry is null");
				return;
			}
			java.util.Map<String, String> seen = new java.util.LinkedHashMap<>();
			for (java.util.Map.Entry<net.minecraft.resources.Identifier,
				com.mojang.renderpearl.api.pipeline.RenderPipeline> e : map.entrySet()) {
				java.util.List<com.mojang.renderpearl.api.pipeline.ColorTargetState> states =
					e.getValue().getColorTargetStates();
				StringBuilder sb = new StringBuilder();
				for (com.mojang.renderpearl.api.pipeline.ColorTargetState s : states)
					sb.append(s.format())
						.append('/')
						.append(s.writeMask())
						.append(' ');
				String sig = states.size() + " -> " + sb;
				seen.putIfAbsent(sig, e.getKey()
					.toString());
			}
			Create.LOGGER.info("[vulkan] vanilla color target signatures ({} distinct):", seen.size());
			for (java.util.Map.Entry<String, String> e : seen.entrySet())
				Create.LOGGER.info("[vulkan]   {}   e.g. {}", e.getKey(), e.getValue());
		} catch (Throwable t) {
			Create.LOGGER.info("[vulkan] failed to dump vanilla color targets: {}", t.toString());
		}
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

		Vec3 eye = minecraft.player.getEyePosition();
		Vec3 look = minecraft.player.getLookAngle();
		Vector3fc center = new Vector3f(
			(float) (eye.x + look.x * 10),
			(float) (eye.y + look.y * 10),
			(float) (eye.z + look.z * 10));

		// 关键：DynamicTransforms 必须在 pass 之外写好。
		// writeTransform 是 CPU->GPU 的内存写入（等同资源上传），
		// 在 RenderPass 打开期间做会出问题（之前 Uploading texture 崩溃就是同一类原因）。
		pendingTransforms = RenderSystem.getDynamicUniforms()
			.writeTransform(new org.joml.Matrix4f(context.modelView()));

		ByteBuffer data = buildCube(center, 10.0f);
		try {
			GpuBuffer buffer = RenderSystem.getDevice()
				.createBuffer(() -> "create-vulkan-probe", GpuBuffer.USAGE_VERTEX, data);
			int previous = ringIndex;
			ring[previous] = closeAndReplace(buffer, ring[previous]);
			ringIndex = (ringIndex + 1) % RING;
		} finally {
			MemoryUtil.memFree(data);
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
		int attachmentCount = -1;
		try {
			attachmentCount = ((com.simibubi.create.foundation.mixin.compat.vulkan.FrontendRenderPassAccessor) pass)
				.create$colorAttachments()
				.size();
		} catch (Throwable t) {
			attachmentCount = -1;
		}
		int ourCount = pipeline.getColorTargetStates()
			.size();
		if (attachmentCount != ourCount) {
			if (!loggedMismatch) {
				loggedMismatch = true;
				Create.LOGGER.info(
					"[vulkan] MISMATCH: pass color attachments={} but our pipeline declares={} -> skipping draw",
					attachmentCount, ourCount);
			}
			return;
		}

		pass.setPipeline(compiled);
		// snippet 的 bind group layout 里包含 DynamicTransforms（ModelViewMat/ModelOffset/TextureMat
		// 都在这个 UBO 里），而 RenderSystem.bindDefaultUniforms 只绑 Projection/Fog/Globals，
		// 所以必须自己绑。切片已在 prepareFrame（pass 外）写入。
		if (pendingTransforms != null)
			pass.setUniform("DynamicTransforms", pendingTransforms);

		pass.setVertexBuffer(0, buffer.slice());
		pass.draw(VERTEX_COUNT, 1, 0, 0);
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
