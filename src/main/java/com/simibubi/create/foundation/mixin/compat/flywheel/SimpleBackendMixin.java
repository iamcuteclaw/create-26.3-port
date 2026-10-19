package com.simibubi.create.foundation.mixin.compat.flywheel;

import com.simibubi.create.foundation.render.StaticModelSuppressor;

import dev.engine_room.flywheel.lib.backend.SimpleBackend;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Flywheel 1.0.6-mc26.3 的 instancing（实例化渲染）后端在本移植环境下<b>不可用</b>，
 * 本 mixin 强制它退出，回落到vanilla 的 BlockEntityRenderer 路径。
 *
 * <h3>实测结论（mc26.3 + renderpearl + Intel Iris Xe / GL 3.3）</h3>
 * <ol>
 *   <li>能力判定三项全部为真 —— {@code SUPPORTS_INSTANCING=true}、
 *       {@code InstancingPrograms.allLoaded()=true}、
 *       {@code isShaderPackInUse()=false}；</li>
 *   <li>配置显式写 {@code backend = "flywheel:instancing"} 时，
 *       {@code BackendManagerImpl} 也确实会选中它（{@code chosen != OFF_BACKEND}）；</li>
 *   <li>但结果是<b>所有 Create 运动构件全部不可见</b>，且日志里没有任何
 *       Flywheel 专属报错 —— instanced 绘制静默失败，几何一个都没画出来。</li>
 * </ol>
 *
 * <p>上游把基于 compute 的替代后端列为「phase 2 (Vulkan)」且未纳入构建，
 * 因此没有可用的正确后端可切，禁用是唯一安全做法。
 *
 * <p><b>配套关系</b>：启用 instancing 时不能配合
 * {@link StaticModelSuppressor} —— 后者会让静态模型给 Visual 让位，
 * 而 Visual 又画不出来，结果是整块不可见。当前配置固定 {@code flywheel:off}，
 * 二者必须配套使用。
 *
 * <p>需要做对照测试时可用 {@code -Dcreate.flywheel.forceOn=true} 临时绕过。
 */
@Mixin(value = SimpleBackend.class, remap = false)
public abstract class SimpleBackendMixin {

	private static final String OVERRIDE_PROPERTY = "create.flywheel.forceOn";

	private static final boolean FORCE_ON =
		Boolean.parseBoolean(System.getProperty(OVERRIDE_PROPERTY, "false"));

	@Inject(method = "isSupported", at = @At("HEAD"), cancellable = true)
	private void create$disableInstancing(CallbackInfoReturnable<Boolean> cir) {
		if (!FORCE_ON && StaticModelSuppressor.shouldSuppress())
			cir.setReturnValue(false);
	}
}