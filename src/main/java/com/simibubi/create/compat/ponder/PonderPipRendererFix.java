package com.simibubi.create.compat.ponder;

import java.lang.reflect.Field;
import java.util.Map;

import com.simibubi.create.Create;

import net.createmod.catnip.api.client.platform.ModClientHooksHelper;
import net.createmod.ponder.impl.client.gui.PonderSceneRenderState;
import net.createmod.ponder.impl.client.gui.PonderSceneRenderer;
import net.minecraft.client.Minecraft;

/**
 * 思索（Ponder）场景的 picture-in-picture 渲染器注册兜底。
 *
 * <h3>症状</h3>
 * 打开思索界面后只有外框 GUI（左侧条目、底部按钮、进度条），场景本身——结构、文字、底座——
 * 完全没有，能直接看到背后的世界。
 *
 * <h3>原因</h3>
 * 26.3 把 GUI 里的 3D 内容（方块模型、方块实体、流体、Ponder 场景）改成了 picture-in-picture：
 * {@code PonderUI} 只是把 {@link PonderSceneRenderState} 塞进 {@code GuiRenderState}，
 * 真正画到纹理上的是按 state 类注册的 {@link PonderSceneRenderer}。
 *
 * <p>而 {@code GuiRenderer} 的渲染器列表是在 {@code GameRenderer} 构造时一次性取走的
 * （{@code ClientHooks.gatherPictureInPictureRenderers} → {@code RegisterPictureInPictureRenderersEvent}），
 * 该事件里注册的内容来自 catnip 的静态表 {@code NeoForgeClientHooksHelper.PIP_RENDERERS}。
 *
 * <p>Ponder 直到 {@code FMLClientSetupEvent}（{@code PonderClient#init}）才把自己的渲染器放进那张表，
 * 一旦晚于事件，{@code PIP_RENDERERS} 里虽然有了条目、却再也没有人把它交给 {@code GuiRenderer}，
 * 于是场景永远是空画布——正是当前症状（同类问题在本项目已出现三次：配置值、键位、这里）。
 *
 * <h3>做法</h3>
 * 在 Create 的客户端 mod 构造期（比任何客户端 setup 事件都早）就把条目放进 catnip 的注册表。
 * 因为是 {@code Map#put}，Ponder 自己再放一次也无副作用，不会重复注册渲染器。
 */
public final class PonderPipRendererFix {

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
				.registerPictureInPictureRenderer(PonderSceneRenderState.class, PonderSceneRenderer::new);
			Create.LOGGER.info("[ponder] 已在 mod 构造期注册思索场景 PiP 渲染器");
		} catch (Throwable t) {
			Create.LOGGER.error("[ponder] 注册思索场景 PiP 渲染器失败，思索界面将会是空白的", t);
		}
	}

	/**
	 * 打出 PiP 注册结果，用于确认渲染器是否真的进了 {@code GuiRenderer}
	 * （只有进了那里，场景才会被画出来）。全部走反射，不影响任何行为。
	 */
	@SuppressWarnings("unchecked")
	public static void logState() {
		try {
			Object gameRenderer = Minecraft.getInstance()
				.gameRenderer;
			Object guiRenderer = readField(gameRenderer, "guiRenderer");
			Object pools = readField(guiRenderer, "pictureInPictureRendererPools");
			if (pools instanceof Map<?, ?> map)
				Create.LOGGER.info("[ponder] GuiRenderer 已注册的 PiP 类型 = {}", map.keySet());
		} catch (Throwable t) {
			Create.LOGGER.warn("[ponder] 读取 GuiRenderer PiP 注册表失败: {}", t.toString());
		}

		try {
			Class<?> helper = Class.forName("net.createmod.catnip.impl.neoforge.service.NeoForgeClientHooksHelper");
			Object pending = readStatic(helper, "PIP_RENDERERS");
			if (pending instanceof Map<?, ?> map)
				Create.LOGGER.info("[ponder] catnip PIP_RENDERERS 待注册 = {}", map.keySet());
		} catch (Throwable ignored) {
			// 结构变化时静默跳过，这只是诊断
		}
	}

	private static Object readField(Object target, String name) throws ReflectiveOperationException {
		Field field = target.getClass()
			.getDeclaredField(name);
		field.setAccessible(true);
		return field.get(target);
	}

	private static Object readStatic(Class<?> owner, String name) throws ReflectiveOperationException {
		Field field = owner.getDeclaredField(name);
		field.setAccessible(true);
		return field.get(null);
	}
}
