package com.simibubi.create.foundation.config;

import java.lang.reflect.Field;
import java.util.Map;

/**
 * catnip / ponder 配置兜底初始化。
 *
 * <h3>背景（26.3 的 catnip 缺陷）</h3>
 * {@code net.createmod.catnip.api.config.definition.ConfigValue} 只有一个私有字段 {@code value}
 * 保存当前值，而在 {@code null} 时：
 * <ul>
 *   <li>{@code get()} → {@code assertInitialized()} → 抛
 *       {@code IllegalStateException("Config value ... accessed too early, not loaded yet")}；</li>
 *   <li>{@code set(...)} → {@code trySet(...)} → 同样 {@code assertInitialized()} → 抛。</li>
 * </ul>
 * 也就是说这个版本的 {@code ConfigValue} <b>没有任何合法途径把 value 从 null 变成非 null</b>。
 * 而 {@code NeoForgeCatnipConfigRegistry} 的同步器恰好是靠 {@code value.set(specValue)} 赋值的，
 * 于是即使 {@code ModConfigEvent.Loading} 正常触发也会抛异常。
 *
 * <p>再加上 catnip / ponder 是在 {@code FMLClientSetupEvent} 才调用
 * {@code container.registerConfig(...)}，此时客户端配置早已加载完毕，{@code ModConfigEvent.Loading}
 * 不会再为它们触发（{@code run/config} 下也没有生成 {@code catnip-client.toml} / {@code ponder-client.toml}）。
 *
 * <p>结果：打开 Ponder（思索）界面时 {@code PonderIndex.editingModeActive()} →
 * {@code PonderClientConfig.INSTANCE.editingMode.get()} 直接抛异常导致客户端崩溃。
 *
 * <h3>做法</h3>
 * 在加载完成时用反射把仍然是 {@code null} 的值补成其 {@code defaultValue}。只作兜底：
 * <ul>
 *   <li>已初始化的值不动；</li>
 *   <li>不改任何配置语义（默认值就是该值未配置时本该呈现的值）；</li>
 *   <li>全部走反射 + 类名字符串，不引入对 catnip / ponder 内部包的编译期依赖。</li>
 * </ul>
 */
public final class CatnipConfigDefaults {

	/** 需要兜底的有根配置（内部类名，避免编译期依赖 impl 包）。 */
	private static final String[] ROOT_CONFIGS = {
		"net.createmod.catnip.impl.config.CatnipModConfig",
		"net.createmod.ponder.impl.client.PonderClientConfig",
	};

	private static final String CONFIG_VALUE_CLASS = "net.createmod.catnip.api.config.definition.ConfigValue";

	private static boolean applied;

	private CatnipConfigDefaults() {
	}

	/** 幂等；在 {@code FMLLoadCompleteEvent} 调用一次即可。 */
	public static void applyIfNeeded() {
		if (applied)
			return;
		applied = true;

		Field valueField;
		try {
			valueField = Class.forName(CONFIG_VALUE_CLASS)
				.getDeclaredField("value");
			valueField.setAccessible(true);
		} catch (Throwable t) {
			return;
		}

		for (String rootName : ROOT_CONFIGS) {
			try {
				Object root = Class.forName(rootName)
					.getField("INSTANCE")
					.get(null);
				applyConfig(root, valueField);
			} catch (Throwable ignored) {
				// 该类不存在或结构变化时静默跳过
			}
		}
	}

	private static void applyConfig(Object config, Field valueField) {
		if (config == null)
			return;

		try {
			Object values = config.getClass()
				.getMethod("values")
				.invoke(config);
			if (values instanceof Iterable<?> iterable)
				for (Object value : iterable)
					initValue(value, valueField);
		} catch (Throwable ignored) {
		}

		try {
			Object nested = config.getClass()
				.getMethod("nested")
				.invoke(config);
			if (nested instanceof Map<?, ?> map)
				for (Object sub : map.values())
					applyConfig(sub, valueField);
		} catch (Throwable ignored) {
		}
	}

	private static void initValue(Object value, Field valueField) {
		if (value == null)
			return;
		try {
			if (valueField.get(value) != null)
				return;
			Field defaultValueField = value.getClass()
				.getField("defaultValue");
			valueField.set(value, defaultValueField.get(value));
		} catch (Throwable ignored) {
		}
	}
}
