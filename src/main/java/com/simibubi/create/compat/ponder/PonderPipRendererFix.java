package com.simibubi.create.compat.ponder;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.function.Supplier;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.Create;

import net.createmod.catnip.api.client.platform.ModClientHooksHelper;
import net.createmod.catnip.api.client.render.PonderRenderTypes;
import net.createmod.ponder.impl.client.gui.PonderSceneRenderState;
import net.createmod.ponder.impl.client.gui.PonderSceneRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;

/**
 * 思索（Ponder）与 catnip 的 picture-in-picture 渲染器注册兜底。
 *
 * <h3>背景</h3>
 * 26.3 把 GUI 里的 3D 内容改成了 picture-in-picture：界面只把 *RenderState 塞进 {@code GuiRenderState}，
 * 真正画到纹理上的是按 state 类注册的 {@code PictureInPictureRenderer}。
 *
 * <p>而 {@code GuiRenderer} 的渲染器池是在 <b>{@code GameRenderer} 构造时</b> 一次性取走的：
 * <pre>
 * GameRenderer.&lt;init&gt;
 *   → ClientHooks.gatherPictureInPictureRenderers(...)
 *       → RegisterPictureInPictureRenderersEvent
 *           → 遍历 catnip 的静态表 NeoForgeClientHooksHelper.PIP_RENDERERS
 * </pre>
 * catnip 与 Ponder 都要到 {@code FMLClientSetupEvent} 才往那张表里放条目 —— 晚于该事件，
 * 于是条目在表里、却没人再交给 {@code GuiRenderer}，相关 GUI 里的 3D 内容全部空白：
 * <ul>
 *   <li>{@code PonderSceneRenderState} → 思索界面只剩外框，场景（结构/文字/底座）全无；</li>
 *   <li>{@code GuiBlockModelRenderState} / {@code GuiBlockEntityRenderState} /
 *       {@code GuiFluidStateRenderState} → 任何用 catnip 在 GUI 里画方块/方块实体/流体的地方都是空白。</li>
 * </ul>
 * 这是本项目第四次踩「注册太晚」（{@code ConfigValue}、键位、PiP 场景、PiP 方块）。
 *
 * <h3>做法</h3>
 * 在 Create 的客户端 mod 构造期（比任何客户端 setup 事件都早）把这些条目放进 catnip 的注册表。
 * {@code Map#put} 幂等，对方自己再放一次也无副作用。
 */
public final class PonderPipRendererFix {

	/** catnip 自带、但在 26.3 下同样注册太晚的三个 PiP 渲染器。 */
	private static final String[][] CATNIP_PIP = {
		{ "net.createmod.catnip.api.client.gui.render.pip.GuiBlockModelRenderState",
			"net.createmod.catnip.impl.client.gui.element.pip.GuiBlockModelRenderer" },
		{ "net.createmod.catnip.api.client.gui.render.pip.GuiBlockEntityRenderState",
			"net.createmod.catnip.impl.client.gui.element.pip.GuiBlockEntityRenderer" },
		{ "net.createmod.catnip.api.client.gui.render.pip.GuiFluidStateRenderState",
			"net.createmod.catnip.impl.client.gui.element.pip.GuiFluidStateRenderer" },
	};

	private static boolean registered;

	private PonderPipRendererFix() {
	}

	/** 在客户端 mod 构造期调用一次（{@code CreateClient} 构造函数）。 */
	public static void registerEarly() {
		if (registered)
			return;
		registered = true;

		try {
			ModClientHooksHelper.INSTANCE
				.registerPictureInPictureRenderer(PonderSceneRenderState.class, TracingRenderer::new);
			Create.LOGGER.info("[ponder] 已在 mod 构造期注册思索场景 PiP 渲染器");
		} catch (Throwable t) {
			Create.LOGGER.error("[ponder] 注册思索场景 PiP 渲染器失败，思索界面将会是空白的", t);
		}

		for (String[] pair : CATNIP_PIP) {
			try {
				Class<?> stateClass = Class.forName(pair[0]);
				ModClientHooksHelper.INSTANCE.registerPictureInPictureRenderer(stateClass, reflectiveFactory(pair[1]));
			} catch (Throwable t) {
				Create.LOGGER.warn("[ponder] 注册 catnip PiP 渲染器 {} 失败: {}", pair[1], t.toString());
			}
		}
		Create.LOGGER.info("[ponder] 已在 mod 构造期注册 catnip 的 3 个 PiP 渲染器");
	}

	private static Supplier<PictureInPictureRenderer<?>> reflectiveFactory(String rendererClassName) {
		return () -> {
			try {
				Class<?> rendererClass = Class.forName(rendererClassName);
				Constructor<?> constructor = rendererClass.getDeclaredConstructor();
				constructor.setAccessible(true);
				return (PictureInPictureRenderer<?>) constructor.newInstance();
			} catch (Throwable t) {
				throw new IllegalStateException("无法创建 PiP 渲染器 " + rendererClassName, t);
			}
		};
	}

	/**
	 * 探针：确认 {@code renderToTexture} 是否真的被 PiP 框架调用，以及拿到的画布参数。
	 * 只在前 3 次打印，不影响渲染。
	 *
	 * <p>另外在画布左上角画一块半屏红方块（{@code DEBUG_QUAD}）：
	 * <ul>
	 *   <li>能看到红块 ⇒ PiP 纹理/提交流程是通的，问题在场景自己的几何（方块/SBB）；</li>
	 *   <li>看不到红块 ⇒ PiP 的输出根本没被画出来（blit/纹理绑定层面）。</li>
	 * </ul>
	 */
	private static final class TracingRenderer extends PonderSceneRenderer {

		private static final boolean DEBUG_QUAD = true;

		private static int logged;

		@Override
		protected void renderToTexture(PonderSceneRenderState state, PoseStack poseStack,
									   SubmitNodeCollector collector) {
			if (logged < 3) {
				logged++;
				Create.LOGGER.info("[ponder] renderToTexture #{} canvas={}x{} guiScale={} slide={} pose={}",
					logged, state.width(), state.height(), state.window().guiScale, (int) state.slide(),
					poseStack.last()
						.pose());
			}

			super.renderToTexture(state, poseStack, collector);

			if (DEBUG_QUAD)
				debugQuad(state, poseStack, collector);
		}

		/** 用与 ponder 底座同一种 GUI 渲染类型，画一块半屏红方块作为对照。 */
		private static void debugQuad(PonderSceneRenderState state, PoseStack poseStack,
									  SubmitNodeCollector collector) {
			int guiScale = Math.max(1, state.window().guiScale);
			float maxX = state.width() * guiScale / 2f;
			float maxY = state.height() * guiScale / 2f;

			poseStack.pushPose();
			poseStack.setIdentity();
			collector.submitCustomGeometry(poseStack, PonderRenderTypes.gui(), (pose, consumer) -> {
				org.joml.Matrix4f matrix = pose.pose();
				consumer.addVertex(matrix, 0, 0, 0)
					.setColor(0xFFFF0000);
				consumer.addVertex(matrix, 0, maxY, 0)
					.setColor(0xFFFF0000);
				consumer.addVertex(matrix, maxX, maxY, 0)
					.setColor(0xFFFF0000);
				consumer.addVertex(matrix, maxX, 0, 0)
					.setColor(0xFFFF0000);
			});
			poseStack.popPose();
		}
	}

	/** 打出 PiP 注册结果，用于确认渲染器是否真的进了 {@code GuiRenderer}。 */
	public static void logState() {
		try {
			Object gameRenderer = Minecraft.getInstance().gameRenderer;
			Object guiRenderer = readField(gameRenderer, "guiRenderer");
			Object pools = readField(guiRenderer, "pictureInPictureRendererPools");
			if (pools instanceof Map<?, ?> map)
				Create.LOGGER.info("[ponder] GuiRenderer 已注册的 PiP 类型 = {}", map.keySet());
		} catch (Throwable t) {
			Create.LOGGER.warn("[ponder] 读取 GuiRenderer PiP 注册表失败: {}", t.toString());
		}
	}

	private static Object readField(Object target, String name) throws ReflectiveOperationException {
		Field field = target.getClass()
			.getDeclaredField(name);
		field.setAccessible(true);
		return field.get(target);
	}
}
