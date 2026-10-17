package com.simibubi.create.infrastructure.config;

/**
 * Comment annotations for config values, mirroring the ones catnip used to provide.
 */
public final class ConfigAnnotations {

	private ConfigAnnotations() {}

	public enum IntDisplay {
		DEFAULT(""),
		HEX("§8Displayed as a hexadecimal value");

		private final String comment;

		IntDisplay(String comment) {
			this.comment = comment;
		}

		public String asComment() {
			return comment;
		}
	}
}
