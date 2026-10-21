package com.simibubi.create.compat.ponder;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Map;
import java.util.function.Supplier;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.Create;

import net.createmod.catnip.api.client.platform.ModClientHooksHelper;
import net.createmod.catnip.api.client.render.PonderRenderTypes;
import net.createmod.catnip.api.client.render.RenderHelper;
import net.createmod.ponder.api.client.scene.PonderScene;
import net.createmod.ponder.impl.client.gui.PonderSceneRenderState;
import net.createmod.ponder.impl.client.gui.PonderSceneRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * 思索（Ponder）与 catnip 的 picture-in-picture 渲染器注册兜底 + 场景渲染诊断。
 *
 * <h3>背景</h3>
 * 26.3 把 GUI 里的 3D 内容改成了 picture-in-picture：界面只把 *RenderState 塞进 {@code GuiRenderState}，
 * 真正画到纹理上的是按 state 类注册的 {@code PictureInPictureRenderer}。
 *
 * <p>而 {@code GuiRenderer} 的渲染器池是在 <b>{@code GameRenderer} 构造时</b> 一次性取走的
 * （{@code ClientHooks.gatherPictureInPictureRenderers} → {@code RegisterPictureInPictureRenderersEvent}），
 * 内容来自 catnip 的静态表 {@code NeoForgeClientHooksHelper.PIP_RENDERERS}。
 * catnip 与 Ponder 都要到 {@code FMLClientSetupEvent} 才往那张表里放条目 —— 晚于该事件，
 * 于是条目在表里、却没人再交给 {@code GuiRenderer}，相关 GUI 里的 3D 内容全部空白。
 * 这里在客户端 mod 构造期提前注册。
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
	 * 探针 + 对照色块。
	 *
	 * <p>已用日志确认：{@code renderToTexture} 会被框架调用、PiP 纹理是
	 * {@code (x1-x0)*guiScale} 物理像素、投影 {@code setupOrtho(-1000, 1000, w, h, invertY)}，
	 * 场景的 z 落在可见范围内 —— 即不是注册/变换问题，而是场景自己的几何没画出来。
	 *
	 * <p>所以这里画两块对照：
	 * <ul>
	 *   <li><b>左上红块</b>：{@code PonderRenderTypes.gui()}（与 ponder 底座同类型）——
	 *       已验证可见，说明 PiP 提交流程本身是通的；</li>
	 *   <li><b>右下绿块</b>：{@code RenderHelper.convertLayerToType(ChunkSectionLayer.SOLID)}
	 *       （与场景方块同类型）—— 若绿块不可见，说明<b>区块渲染类型在 PiP 里画不出来</b>，
	 *       那就是场景空白的原因。</li>
	 * </ul>
	 */
	private static final class TracingRenderer extends PonderSceneRenderer {

		private static final boolean DEBUG_QUADS = true;

		private static int logged;

		@Override
		protected void renderToTexture(PonderSceneRenderState state, PoseStack poseStack,
									   SubmitNodeCollector collector) {
			if (logged < 3) {
				logged++;
				Create.LOGGER.info("[ponder] renderToTexture #{} canvas={}x{} guiScale={} slide={}",
					logged, state.width(), state.height(), state.window().guiScale, (int) state.slide());
				logSceneInfo(state.scene());
			}

			super.renderToTexture(state, poseStack, collector);

			if (DEBUG_QUADS)
				debugQuads(state, poseStack, collector);
		}

		/** 画出两块对照色块。 */
		private static void debugQuads(PonderSceneRenderState state, PoseStack poseStack,
									   SubmitNodeCollector collector) {
			int guiScale = Math.max(1, state.window().guiScale);
			float halfW = state.width() * guiScale / 2f;
			float halfH = state.height() * guiScale / 2f;
			float fullW = state.width() * guiScale;
			float fullH = state.height() * guiScale;

			quad(poseStack, collector, PonderRenderTypes.gui(), 0, 0, halfW, halfH, 0xFFFF0000);
			quad(poseStack, collector, RenderHelper.convertLayerToType(ChunkSectionLayer.SOLID), halfW, halfH,
				fullW, fullH, 0xFF00FF00);
		}

		private static void quad(PoseStack poseStack, SubmitNodeCollector collector, RenderType type,
								 float x0, float y0, float x1, float y1, int color) {
			poseStack.pushPose();
			poseStack.setIdentity();
			collector.submitCustomGeometry(poseStack, type, (pose, consumer) -> {
				Matrix4f matrix = pose.pose();
				consumer.addVertex(matrix, x0, y0, 0)
					.setColor(color);
				consumer.addVertex(matrix, x0, y1, 0)
					.setColor(color);
				consumer.addVertex(matrix, x1, y1, 0)
					.setColor(color);
				consumer.addVertex(matrix, x1, y0, 0)
					.setColor(color);
			});
			poseStack.popPose();
		}

		/** 打印场景里有多少元素、其中多少是可见的（全反射，只读）。 */
		private static void logSceneInfo(PonderScene scene) {
			if (scene == null)
				return;
			try {
				Field field = PonderScene.class.getDeclaredField("elements");
				field.setAccessible(true);
				Object value = field.get(scene);
				if (!(value instanceof Collection<?> elements)) {
					Create.LOGGER.info("[ponder] 场景元素字段类型异常: {}", value);
					return;
				}
				int visible = 0;
				StringBuilder names = new StringBuilder();
				for (Object element : elements) {
					if (names.length() < 200)
						names.append(element.getClass()
							.getSimpleName())
							.append(' ');
					try {
						Object result = element.getClass()
							.getMethod("isVisible")
							.invoke(element);
						if (Boolean.TRUE.equals(result))
							visible++;
					} catch (Throwable ignored) {
						visible++;
					}
				}
				Create.LOGGER.info("[ponder] 场景元素 total={} visible={} [{}]", elements.size(), visible, names);
			} catch (Throwable t) {
				Create.LOGGER.warn("[ponder] 读取场景元素失败: {}", t.toString());
			}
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
