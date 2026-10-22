package com.simibubi.create.compat.ponder;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Map;
import java.util.function.Supplier;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.Create;

import net.createmod.catnip.api.client.platform.ModClientHooksHelper;
import net.createmod.ponder.api.client.scene.PonderScene;
import net.createmod.ponder.impl.client.gui.PonderSceneRenderState;
import net.createmod.ponder.impl.client.gui.PonderSceneRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.level.block.state.BlockState;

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
	 * 探针 + 修复：把 {@code RenderSystem} 的 modelview 复位成单位矩阵。
	 *
	 * <h3>为什么</h3>
	 * 26.3 的 {@code RenderType#prepare()} 会把
	 * {@code RenderSystem.getModelViewMatrixCopy()} 烘焙进 dynamic transforms，
	 * 而它是在 {@code prepareFrame}（也就是 {@code renderToTexture} 返回<b>之后</b>）
	 * 才被调用的。
	 *
	 * <p>而 picture-in-picture 路径下，传给 {@code renderToTexture} 的 {@code PoseStack}
	 * 是<b>纯本地对象</b>（26.3 的 {@code PoseStack} 完全不碰 {@code RenderSystem}），
	 * 框架自己也只是 {@code pushMatrix()} 而<b>从不重置</b>。
	 * 于是 {@code prepareFrame} 读到的是世界/GUI 渲染遗留的矩阵。
	 *
	 * <p>场景的自定义几何（{@code ShadeSeparatingSuperByteBuffer#renderInto}）已经把顶点
	 * 按 pose 预变换进 PiP framebuffer 空间，modelview 必须是<b>单位矩阵</b>，
	 * 否则会被二次变换推飞出屏幕 —— 这正是"buffer 有 600 个顶点却什么都不显示"的原因。
	 * 粒子（{@code PonderWorldParticles}）随后把场景 pose mul 到 modelview 上，
	 * 所以清零对它同样正确（identity · scenePose）。
	 *
	 * <p>原版同类渲染器 {@code GuiSkinRenderer} 也是显式操作
	 * {@code RenderSystem.getModelViewStack()} 的，可以印证这个约定。
	 */
	private static final class TracingRenderer extends PonderSceneRenderer {

		private static int logged;

		@Override
		protected void renderToTexture(PonderSceneRenderState state, PoseStack poseStack,
									   SubmitNodeCollector collector) {
			if (logged < 3) {
				logged++;
				Create.LOGGER.info("[ponder] renderToTexture #{} canvas={}x{} guiScale={} slide={}",
					logged, state.width(), state.height(), state.window().guiScale, (int) state.slide());
				// ⚠ 必须压成单行：joml 的 Matrix4f#toString 是多行的，log4j 的 %m 只取首行，
				// 之前只看到第一行 (1,0,0,0)，翻转信息全在被截断的那几行里。
				Create.LOGGER.info("[ponder] modelview(将被烘焙) = {}",
					create$flatten(com.mojang.blaze3d.systems.RenderSystem.getModelViewMatrixCopy()));
			}

			// 见类注释：PiP 的 PoseStack 不写 RenderSystem，而 RenderType#prepare() 读的是
			// RenderSystem 的 modelview。顶点已按 pose 预变换 ⇒ modelview 必须是单位矩阵。
			com.mojang.blaze3d.systems.RenderSystem.getModelViewStack()
				.identity();

			super.renderToTexture(state, poseStack, collector);
		}

		/** 把矩阵压成单行的 16 个数，避免 log4j 把多行 toString 截断成首行。 */
		private static String create$flatten(org.joml.Matrix4f m) {
			StringBuilder sb = new StringBuilder(160);
			for (int r = 0; r < 4; r++) {
				for (int c = 0; c < 4; c++) {
					if (c > 0)
						sb.append(',');
					sb.append(String.format(java.util.Locale.ROOT, "%.4f", m.get(r, c)));
				}
				if (r < 3)
					sb.append(' ');
			}
			return sb.toString();
		}

		/** 打印场景里有多少元素、其中多少是可见的（全反射，只读）。 */
		private static void logSceneInfo(PonderScene scene) {
			if (scene == null)
				return;
			Object world = scene.getWorld();
			Create.LOGGER.info("[ponder] 虚拟世界 {}", describeWorld(world));
			Create.LOGGER.info("[ponder] 场景时间 {}", describeSceneTime(scene));
			try {
				Field field = PonderScene.class.getDeclaredField("elements");
				field.setAccessible(true);
				Object value = field.get(scene);
				if (!(value instanceof Collection<?> elements)) {
					Create.LOGGER.info("[ponder] 场景元素字段类型异常: {}", value);
					return;
				}
				int visible = 0;
				StringBuilder detail = new StringBuilder();
				for (Object element : elements) {
					boolean isVisible = true;
					try {
						isVisible = Boolean.TRUE.equals(element.getClass()
							.getMethod("isVisible")
							.invoke(element));
					} catch (Throwable ignored) {
					}
					if (isVisible)
						visible++;
					if (detail.length() < 500) {
						detail.append(element.getClass()
							.getSimpleName())
							.append(isVisible ? "(可见" : "(隐藏")
							.append(',')
							.append(countSectionBlocks(element, world))
							.append(") ");
					}
				}
				Create.LOGGER.info("[ponder] 场景元素 total={} visible={} {}", elements.size(), visible, detail);
			} catch (Throwable t) {
				Create.LOGGER.warn("[ponder] 读取场景元素失败: {}", t.toString());
			}
		}

		/**
		 * 反射读 SchematicLevel 的 blocks / anchor / bounds，并把方块表的键样例打出来，
		 * 好和 Selection 的坐标样例对比 —— 若两者差一个固定偏移，就是坐标系没对齐。
		 */
		/**
		 * 打印场景是否在推进（currentTime / totalTime）。
		 * 若时间不动 ⇒ 元素 fade 一直为 0 ⇒ renderLayer 里 light=0 ⇒ 几何全黑，
		 * 看上去就是"画面空白"，但其实是画了的。
		 */
		private static String describeSceneTime(PonderScene scene) {
			return "currentTime=" + safeGet(scene, "currentTime", String::valueOf)
				+ " totalTime=" + safeGet(scene, "totalTime", String::valueOf);
		}

		private static String describeWorld(Object world) {
			if (world == null)
				return "无world";
			net.minecraft.world.level.BlockGetter getter =
				world instanceof net.minecraft.world.level.BlockGetter bg ? bg : null;
			StringBuilder sb = new StringBuilder();
			sb.append("方块表=")
				.append(safeGet(world, "blocks", v -> v instanceof Map<?, ?> m ? String.valueOf(m.size()) : "非Map"));
			sb.append(" anchor=")
				.append(safeGet(world, "anchor", String::valueOf));
			sb.append(" bounds=")
				.append(safeGet(world, "bounds", String::valueOf));
			Object blocks = rawGet(world, "blocks");
			if (blocks instanceof Map<?, ?> map) {
				sb.append(" 方块内容=");
				int i = 0;
				for (Map.Entry<?, ?> e : ((Map<?, ?>) blocks).entrySet()) {
					if (i++ >= 4)
						break;
					sb.append(e.getKey())
						.append('=')
						.append(e.getValue())
						.append(' ');
				}
				// 自证：拿 blocks 里确有的键去 getBlockState 查一次。
				// 若这里能查到方块，说明 getBlockState 本身没问题，那问题就在 Selection 的坐标；
				// 若这里也返回 air，说明 getBlockState 内部（mask/bounds/映射）有问题。
				if (!map.isEmpty()) {
					Object firstKey = map.keySet()
						.iterator()
						.next();
					BlockPos probe = toBlockPos(firstKey);
					sb.append(" | 自证 getBlockState(")
						.append(probe)
						.append(")=")
						.append(getter == null || probe == null ? "无法查询"
							: getter.getBlockState(probe)
								.getBlock());
				}
			}
			sb.append(" | getBounds()=")
				.append(invokeBounds(world));
			return sb.toString();
		}

		/** 调用 getBounds() 方法（而非读字段），确认子类是否改写过它。 */
		private static String invokeBounds(Object world) {
			try {
				java.lang.reflect.Method m = world.getClass()
					.getMethod("getBounds");
				return String.valueOf(m.invoke(world));
			} catch (Throwable t) {
				return "err:" + t.getClass()
					.getSimpleName();
			}
		}

		/** Selection 迭代出来的可能是 MutableBlockPos（未必是 BlockPos 子类），统一转成不可变 BlockPos。 */
		private static BlockPos toBlockPos(Object entry) {
			if (entry instanceof BlockPos pos)
				return pos;
			if (entry instanceof net.minecraft.core.Vec3i vec3i)
				return new BlockPos(vec3i.getX(), vec3i.getY(), vec3i.getZ());
			return null;
		}

		private static Object rawGet(Object target, String name) {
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

		private static String safeGet(Object target, String name, java.util.function.Function<Object, String> render) {
			Object value = rawGet(target, name);
			return value == null ? "无" : render.apply(value);
		}

		/**
		 * 反射读 WorldSectionElementImpl#section（Selection 是 Iterable&lt;BlockPos&gt;）：
		 * 统计位置数，并统计其中在虚拟世界（PonderLevel）里<b>不是空气</b>的数量。
		 * 位置数有、非空气为 0 ⇒ schematic 的方块没被放进 PonderLevel，
		 * 那样 buildStructureBuffer 会缓冲不到任何东西、renderLayer 静默 return。
		 */
		private static String countSectionBlocks(Object element, Object world) {
			try {
				Field field = element.getClass()
					.getDeclaredField("section");
				field.setAccessible(true);
				Object section = field.get(element);
				if (section == null)
					return "section=null";
				if (!(section instanceof Iterable<?> iterable))
					return "未实现Iterable";

				net.minecraft.world.level.BlockGetter getter =
					world instanceof net.minecraft.world.level.BlockGetter bg ? bg : null;
				StringBuilder samples = new StringBuilder();

				int total = 0;
				int nonAir = 0;
				for (Object entry : iterable) {
					if (++total > 20000)
						break;
					BlockPos pos = toBlockPos(entry);
					if (getter == null || pos == null)
						continue;
					BlockState state = getter.getBlockState(pos);
					if (!state.isAir())
						nonAir++;
					if (samples.length() < 90)
						samples.append(pos)
							.append('=')
							.append(state.getBlock())
							.append(' ');
				}
				StringBuilder sb = new StringBuilder("位置=" + total + ",非空气=" + nonAir + ",坐标样例=");
				int shown = 0;
				for (Object entry : iterable) {
					if (shown++ >= 6)
						break;
					sb.append(entry)
						.append(' ');
				}
				sb.append(" 查询结果=")
					.append(getter == null ? "getter=null!" : samples);
				return sb.toString();
			} catch (NoSuchFieldException e) {
				return "-";
			} catch (Throwable t) {
				return "err:" + t.getClass()
					.getSimpleName();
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
