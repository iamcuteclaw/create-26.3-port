package com.simibubi.create.foundation.config;

import com.mojang.blaze3d.platform.InputConstants;
import com.simibubi.create.Create;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Ponder（思索）键位兜底。
 *
 * <h3>背景</h3>
 * Ponder 的键位注册本身是走 {@code RegisterKeyMappingsEvent} 的（时机正确），
 * 但 26.3 里 {@code PonderKeybinds} 用的是 {@code InputConstants.KEYCODE_W}（ASCII 码 119）。
 * 一旦映射落地时被判为未绑定（{@code key == InputConstants.UNKNOWN}），
 * 控制列表里就会出现「Ponder」分类但按键显示"未绑定"，从而无法打开思索界面。
 *
 * <h3>做法</h3>
 * 加载完成时检查一次该键位：
 * <ul>
 *   <li>找不到映射 → 打警告（说明注册没跑，需要另查）；</li>
 *   <li>未绑定 → 恢复默认 W 并保存；</li>
 *   <li>已绑定 → 什么都不做，只打一行日志便于排查。</li>
 * </ul>
 * 只有在"未绑定"时才动手，不会覆盖玩家自己改过的键位。
 */
public final class PonderKeybindDefaults {

	private static final String PONDER_KEY_NAME = "key.ponder.ponder";

	private static boolean applied;

	private PonderKeybindDefaults() {
	}

	/** 幂等；在 {@code FMLLoadCompleteEvent}（client）调用一次即可。 */
	public static void applyIfNeeded() {
		if (applied)
			return;
		applied = true;

		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null || minecraft.options == null)
			return;

		KeyMapping ponder = null;
		for (KeyMapping mapping : minecraft.options.keyMappings)
			if (PONDER_KEY_NAME.equals(mapping.getName())) {
				ponder = mapping;
				break;
			}

		if (ponder == null) {
			Create.LOGGER.warn("[ponder] 未找到键位 {}，思索界面将没有可用按键", PONDER_KEY_NAME);
			return;
		}

		if (ponder.isUnbound()) {
			ponder.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEYCODE_W));
			KeyMapping.resetMapping();
			minecraft.options.save();
			Create.LOGGER.info("[ponder] 键位未绑定，已恢复默认 W");
		}

		Create.LOGGER.info("[ponder] 键位 {} = {}", PONDER_KEY_NAME, ponder.getTranslatedKeyMessage()
			.getString());
	}
}
