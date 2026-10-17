package com.simibubi.create.foundation.gui;

import net.createmod.catnip.api.client.gui.AbstractSimiScreen;
import net.minecraft.network.chat.Component;

/**
 * 26.3 的 catnip {@code AbstractSimiScreen} 只剩「可挂载 E 关闭」等基础能力，
 * 窗口尺寸与居中坐标需要由使用方自己维护。这里补回 {@code setWindowSize} 与
 * {@code leftPos}/{@code topPos}，让原有子类不必重写布局代码。
 */
public abstract class CreateSimiScreen extends AbstractSimiScreen {

	protected int windowWidth, windowHeight;
	protected int windowXOffset, windowYOffset;
	protected int leftPos, topPos;

	protected CreateSimiScreen(Component title) {
		super(title);
	}

	/** 必须在 {@code super.init()} 之前调用。 */
	protected void setWindowSize(int width, int height) {
		this.windowWidth = width;
		this.windowHeight = height;
	}

	/** 必须在 {@code super.init()} 之前调用。 */
	protected void setWindowOffset(int xOffset, int yOffset) {
		this.windowXOffset = xOffset;
		this.windowYOffset = yOffset;
	}

	@Override
	protected void init() {
		super.init();
		leftPos = (width - windowWidth) / 2 + windowXOffset;
		topPos = (height - windowHeight) / 2 + windowYOffset;
	}

}
