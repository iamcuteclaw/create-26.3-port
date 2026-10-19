package com.simibubi.create.foundation.mixin.compat.flywheel;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 临时排查：打印 Flywheel 选择后端的过程。
 *
 * <p>{@code BackendManagerImpl#chooseBackend} 的逻辑（反编译得到）：
 * <pre>
 * Backend b = FlwConfig.INSTANCE.backend();   // 配置解析出的后端
 * if (b.isSupported()) { backend = b; return; }
 * // 否则按优先级遍历 backendsByPriority()，取第一个支持的；都没有 → OFF
 * </pre>
 * HUD 一直显示 flywheel:off，说明这里全部落空。
 *
 * <p>注意：之前挂在 {@code SimpleBackend#isSupported} 的探针抓不到日志，
 * 因为真正被调用的是 {@code Backend#isSupported()} 实例方法，
 * 且只在 chooseBackend 内部被调用 —— 探针挂错位置了。
 *
 * <p>排查完连同本文件、create.mixins.json 注册项一并删除。
 */
@Mixin(targets = "dev.engine_room.flywheel.impl.BackendManagerImpl", remap = false)
public class BackendManagerProbeMixin {

	private static final Logger LOGGER = LoggerFactory.getLogger("CreateFlywheelCompat");

	@Inject(method = "chooseBackend", at = @At("HEAD"))
	private static void create$probeChooseBackend(CallbackInfo ci) {
		try {
			// impl 包不在本项目编译路径上，全部反射调用
			Class<?> cfgCls = Class.forName("dev.engine_room.flywheel.impl.FlwConfig");
			Object cfg = cfgCls.getField("INSTANCE").get(null);
			Object configured = cfgCls.getMethod("backend").invoke(cfg);
			LOGGER.info("[FlywheelCompat] configured backend = {} isSupported = {}",
				nameOf(configured), isSupported(configured));

			Class<?> bm = Class.forName("dev.engine_room.flywheel.impl.BackendManagerImpl");
			java.lang.reflect.Method m = bm.getDeclaredMethod("backendsByPriority");
			m.setAccessible(true);
			@SuppressWarnings("unchecked")
			List<Object> list = (List<Object>) m.invoke(null);
			StringBuilder sb = new StringBuilder();
			for (Object b : list) {
				sb.append("\n    - ").append(nameOf(b))
					.append(" registryId=").append(registryId(b))
					.append(" isSupported=").append(isSupported(b));
			}
			LOGGER.info("[FlywheelCompat] registered backends by priority:{}{}", sb, "");
		} catch (Throwable t) {
			LOGGER.info("[FlywheelCompat] probe failed: {}", t.toString());
		}
	}

	/** 返回点：直接看每次 chooseBackend 最终把 backend 设成了谁。 */
	@Inject(method = "chooseBackend", at = @At("RETURN"))
	private static void create$probeChosen(CallbackInfo ci) {
		try {
			Class<?> bm = Class.forName("dev.engine_room.flywheel.impl.BackendManagerImpl");
			Object chosen = bm.getDeclaredField("backend").get(null);
			Object off = bm.getDeclaredField("OFF_BACKEND").get(null);
			LOGGER.info("[FlywheelCompat] chosen={} registryId={} isOff={} offField={}",
				nameOf(chosen), registryId(chosen), chosen != null && chosen == off, nameOf(off));
		} catch (Throwable t) {
			LOGGER.info("[FlywheelCompat] probe-return failed: {}", t.toString());
		}
	}

	/** 从 Flywheel 的 Backend.REGISTRY 取真实 id —— 这才是游戏里显示的名字。 */
	private static Object registryId(Object backend) {
		if (backend == null)
			return "n/a";
		try {
			Class<?> reg = Class.forName("dev.engine_room.flywheel.api.backend.Backend");
			Object registry = reg.getField("REGISTRY").get(null);
			java.lang.reflect.Method getId = registry.getClass().getMethod("getId", reg);
			getId.setAccessible(true);
			return getId.invoke(registry, backend);
		} catch (Throwable t) {
			return "n/a(" + t.getClass().getSimpleName() + ")";
		}
	}

	private static String nameOf(Object backend) {
		if (backend == null)
			return "null";
		try {
			Object id = backend.getClass().getMethod("id").invoke(backend);
			return String.valueOf(id);
		} catch (Throwable t) {
			return backend.getClass().getSimpleName();
		}
	}

	private static Object isSupported(Object backend) {
		if (backend == null)
			return "n/a";
		try {
			return backend.getClass().getMethod("isSupported").invoke(backend);
		} catch (Throwable t) {
			return "n/a(" + t.getClass().getSimpleName() + ")";
		}
	}
}