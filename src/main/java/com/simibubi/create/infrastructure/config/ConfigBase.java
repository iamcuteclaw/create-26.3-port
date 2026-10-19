package com.simibubi.create.infrastructure.config;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Create's own configuration base.
 * <p>
 * Catnip's {@code ConfigBase} (and its {@code ConfigInt}/{@code ConfigBool}/{@code ConfigGroup} helpers)
 * no longer exists in the 26.3 line: it was replaced by {@code CatnipConfig}, which only supports values
 * known at construction time and therefore cannot express Create's dynamically generated per-block stress
 * values. Since {@link net.neoforged.neoforge.common.ModConfigSpec} is still the underlying format, Create
 * keeps its declaration style on top of it.
 * <p>
 * Declarations are recorded in field order and materialised into the spec by {@link #registerAll}.
 */
public abstract class ConfigBase {

	public ModConfigSpec specification;

	private final List<ConfigValue<?>> values = new ArrayList<>();
	private final List<NestedEntry> children = new ArrayList<>();
	private final List<String> groupPath = new ArrayList<>();

	public abstract String getName();

	public void onLoad() {}

	public void onReload() {}

	// ----- declaration helpers -----

	protected ConfigGroup group(int depth, String name, String... comments) {
		while (groupPath.size() > depth)
			groupPath.remove(groupPath.size() - 1);
		groupPath.add(name);
		return new ConfigGroup(name, comments);
	}

	protected ConfigBool b(boolean defaultValue, String name, String... comments) {
		ConfigBool value = new ConfigBool(name, defaultValue, comments, groupPath);
		values.add(value);
		return value;
	}

	protected ConfigInt i(int defaultValue, String name, String... comments) {
		return i(defaultValue, Integer.MIN_VALUE, Integer.MAX_VALUE, name, comments);
	}

	protected ConfigInt i(int defaultValue, int min, String name, String... comments) {
		return i(defaultValue, min, Integer.MAX_VALUE, name, comments);
	}

	protected ConfigInt i(int defaultValue, int min, int max, String name, String... comments) {
		ConfigInt value = new ConfigInt(name, defaultValue, min, max, comments, groupPath);
		values.add(value);
		return value;
	}

	protected ConfigFloat f(float defaultValue, float min, String name, String... comments) {
		return f(defaultValue, min, Float.MAX_VALUE, name, comments);
	}

	protected ConfigFloat f(float defaultValue, float min, float max, String name, String... comments) {
		ConfigFloat value = new ConfigFloat(name, defaultValue, min, max, comments, groupPath);
		values.add(value);
		return value;
	}

	protected <T extends Enum<T>> ConfigEnum<T> e(T defaultValue, String name, String... comments) {
		ConfigEnum<T> value = new ConfigEnum<>(name, defaultValue, comments, groupPath);
		values.add(value);
		return value;
	}

	protected <T extends ConfigBase> T nested(int type, Supplier<T> factory, String comment) {
		T child = factory.get();
		children.add(new NestedEntry(child, child.getName(), comment));
		return child;
	}

	// ----- spec generation -----

	public void registerAll(ModConfigSpec.Builder builder) {
		for (ConfigValue<?> value : values)
			value.define(builder);

		for (NestedEntry entry : children) {
			builder.comment(entry.comment());
			builder.push(entry.name());
			entry.child().registerAll(builder);
			builder.pop();
		}
	}

	private record NestedEntry(ConfigBase child, String name, String comment) {}

	// ----- value types -----

	public static class ConfigGroup {
		private final String name;
		private final String[] comments;

		ConfigGroup(String name, String... comments) {
			this.name = name;
			this.comments = comments;
		}

		public String getName() {
			return name;
		}

		public String[] getComments() {
			return comments;
		}
	}

	public static abstract class ConfigValue<T> {
		private final String name;
		protected final T defaultValue;
		protected final String[] comments;
		protected final List<String> path;

		protected ModConfigSpec.ConfigValue<T> handle;

		ConfigValue(String name, T defaultValue, String[] comments, List<String> groupPath) {
			this.name = name;
			this.defaultValue = defaultValue;
			this.comments = comments;
			this.path = new ArrayList<>(groupPath);
			this.path.add(name);
		}

		void define(ModConfigSpec.Builder builder) {
			if (comments.length > 0)
				builder.comment(comments);
			handle = create(builder, path);
		}

		protected abstract ModConfigSpec.ConfigValue<T> create(ModConfigSpec.Builder builder, List<String> path);

		/**
		 * mc26.3: NeoForge throws {@link IllegalStateException} ("Cannot get config value before config
		 * is loaded") when a value is read before the owning config has been attached — which happens on
		 * the client long before a world exists (JEI building creative tabs, GUI construction, ...).
		 * Falling back to the declared default keeps those early reads harmless; the real value is used
		 * as soon as the config is loaded.
		 */
		public T get() {
			if (handle == null)
				return defaultValue;
			try {
				return handle.get();
			} catch (IllegalStateException notLoadedYet) {
				return defaultValue;
			}
		}

		public void set(T value) {
			if (handle != null)
				handle.set(value);
		}

		public T getDefault() {
			return defaultValue;
		}

		public String getName() {
			return name;
		}
	}

	public static class ConfigBool extends ConfigValue<Boolean> {
		ConfigBool(String name, Boolean defaultValue, String[] comments, List<String> groupPath) {
			super(name, defaultValue, comments, groupPath);
		}

		@Override
		protected ModConfigSpec.ConfigValue<Boolean> create(ModConfigSpec.Builder builder, List<String> path) {
			return builder.define(path, defaultValue);
		}
	}

	public static class ConfigInt extends ConfigValue<Integer> {
		private final int min;
		private final int max;

		ConfigInt(String name, Integer defaultValue, int min, int max, String[] comments, List<String> groupPath) {
			super(name, defaultValue, comments, groupPath);
			this.min = min;
			this.max = max;
		}

		@Override
		protected ModConfigSpec.ConfigValue<Integer> create(ModConfigSpec.Builder builder, List<String> path) {
			return builder.defineInRange(path, defaultValue, min, max, Integer.class);
		}

		/**
		 * mc26.3: NeoForge only ships type-correcting specializations for Double/Int/Long via their
		 * primitive overloads, and this generic {@code Class} overload stores the raw TOML value
		 * (an Integer config reads back as a Long). Convert through {@link Number} defensively, and
		 * fall back to the declared default when the config is not loaded yet or holds another type.
		 */
		@Override
		public Integer get() {
			if (handle == null)
				return defaultValue;
			try {
				return ((Number) handle.get()).intValue();
			} catch (IllegalStateException notLoadedYet) {
				return defaultValue;
			} catch (ClassCastException unexpectedType) {
				return defaultValue;
			}
		}
	}

	public static class ConfigFloat extends ConfigValue<Float> {
		private final float min;
		private final float max;

		ConfigFloat(String name, Float defaultValue, float min, float max, String[] comments, List<String> groupPath) {
			super(name, defaultValue, comments, groupPath);
			this.min = min;
			this.max = max;
		}

		@Override
		protected ModConfigSpec.ConfigValue<Float> create(ModConfigSpec.Builder builder, List<String> path) {
			return builder.defineInRange(path, defaultValue, min, max, Float.class);
		}

		/**
		 * mc26.3: there is no Float specialization in NeoForge 26.3 anymore (only Double/Int/Long),
		 * so a float config read back from TOML yields a Double. Convert through {@link Number}
		 * to avoid a ClassCastException (Double cannot be cast to Float), and fall back to the
		 * declared default when the config is not loaded yet or holds another type.
		 */
		@Override
		public Float get() {
			if (handle == null)
				return defaultValue;
			try {
				return ((Number) handle.get()).floatValue();
			} catch (IllegalStateException notLoadedYet) {
				return defaultValue;
			} catch (ClassCastException unexpectedType) {
				return defaultValue;
			}
		}

		/** {@return the current value as a primitive, for arithmetic-heavy call sites} */
		public float getF() {
			return get();
		}
	}

	public static class ConfigEnum<T extends Enum<T>> extends ConfigValue<T> {
		ConfigEnum(String name, T defaultValue, String[] comments, List<String> groupPath) {
			super(name, defaultValue, comments, groupPath);
		}

		@Override
		protected ModConfigSpec.ConfigValue<T> create(ModConfigSpec.Builder builder, List<String> path) {
			return builder.defineEnum(path, defaultValue);
		}
	}
}
