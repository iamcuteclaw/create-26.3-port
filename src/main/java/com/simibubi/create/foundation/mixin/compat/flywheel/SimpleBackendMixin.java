package com.simibubi.create.foundation.mixin.compat.flywheel;

import dev.engine_room.flywheel.lib.backend.SimpleBackend;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 逃生开关：强制 Flywheel 的所有后端「不受支持」，从而回落到 {@code flywheel:off}
 * 的 vanilla BlockEntityRenderer 路径。
 *
 * <h3>历史</h3>
 * 这个 mixin 原本是无条件生效的 —— 当时的结论是「instancing 在本移植环境下不可用，
 * 打开后所有运动构件全部消失」。该结论<b>是错的</b>，真正的根因是两个上游移植断点：
 * <ol>
 *   <li>Flywheel 1.0.6-mc26.3 的 {@code LevelRendererMixin} 没有注册进任何 mixin json
 *       （它 {@code @Shadow} 了 26.3 已删除的 {@code level} / {@code destructionProgress} 字段）
 *       → {@code renderDispatcher()} 无人调用 → 视觉对象从未被创建；</li>
 *   <li>它的 {@code MinecraftMixin} 从 {@code Minecraft} 的两个 lambda 里 post
 *       {@code EndClientResourceReloadEvent}，26.3 重排 lambda 后这两处没有落到真正的
 *       reload 完成回调上 → {@code chooseBackend()} 从未执行，后端一直停在 {@code flywheel:off}。</li>
 * </ol>
 * 两处都由 Create 侧补齐了：{@code LevelRendererFlywheelMixin} 与
 * {@code FlywheelReloadBridge}。补齐后 instancing 可以正常接管。
 *
 * <h3>当前行为</h3>
 * 默认<b>不干预</b>后端选择。只有在需要对照/排障时显式加
 * {@code -Dcreate.flywheel.forceOff=true} 才会强制回落到 BER 路径；
 * 此时必须同时把 {@code run/config/flywheel-client.toml} 的 {@code backend} 设成
 * {@code flywheel:off}，并且 {@code StaticModelSuppressor} 会继续让静态模型让位。
 */
@Mixin(value = SimpleBackend.class, remap = false)
public abstract class SimpleBackendMixin {

	private static final String OVERRIDE_PROPERTY = "create.flywheel.forceOff";

	private static final boolean FORCE_OFF =
		Boolean.parseBoolean(System.getProperty(OVERRIDE_PROPERTY, "false"));

	@Inject(method = "isSupported", at = @At("HEAD"), cancellable = true)
	private void create$maybeDisableInstancing(CallbackInfoReturnable<Boolean> cir) {
		if (FORCE_OFF)
			cir.setReturnValue(false);
	}
}
