package com.simibubi.create.foundation.item.render;

import com.mojang.blaze3d.vertex.PoseStack;

import com.simibubi.create.foundation.render.DeferredBufferSource;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * 26.3 删除了 {@code ItemRenderer#render(...)} 与 {@code BakedModel}：物品的绘制被拆成
 * 「解析出 {@link ItemStackRenderState}」+「{@code state#submit}」两步。
 * <p>
 * 方块实体渲染器手上只有 {@link DeferredBufferSource}，因此这里负责解析状态并把提交动作延迟到
 * {@code submit} 阶段。
 */
public class ItemRenderHelper {

	public static ItemStackRenderState resolve(ItemStack stack, ItemDisplayContext context, @Nullable Level level,
		int seed) {
		ItemStackRenderState state = new ItemStackRenderState();
		if (stack.isEmpty())
			return state;
		ItemModelResolver resolver = Minecraft.getInstance()
			.getItemModelResolver();
		ClientLevel clientLevel = level instanceof ClientLevel cl ? cl : null;
		resolver.updateForTopItem(state, stack, context, clientLevel, null, seed);
		return state;
	}

	public static ItemStackRenderState resolve(ItemStack stack, ItemDisplayContext context, @Nullable Level level) {
		return resolve(stack, context, level, 0);
	}

	public static void render(ItemStack stack, ItemDisplayContext context, PoseStack ms, DeferredBufferSource buffer,
		int light, int overlay) {
		render(stack, context, ms, buffer, light, overlay, null);
	}

	public static void render(ItemStack stack, ItemDisplayContext context, PoseStack ms, DeferredBufferSource buffer,
		int light, int overlay, @Nullable Level level) {
		if (stack.isEmpty())
			return;
		buffer.renderItem(ms, resolve(stack, context, level), light, overlay);
	}

	public static void render(ItemStack stack, ItemDisplayContext context, PoseStack ms, SubmitNodeCollector collector,
		int light, int overlay) {
		render(stack, context, ms, collector, light, overlay, null);
	}
	/** 物品 special 路径：直接经 collector 提交（不经 DeferredBufferSource 的二次延迟）。 */
	public static void render(ItemStack stack, ItemDisplayContext context, PoseStack ms, SubmitNodeCollector collector,
		int light, int overlay, @Nullable Level level) {
		if (stack.isEmpty())
			return;
		resolve(stack, context, level).submit(ms, collector, light, overlay, 0);
	}

	/**
	 * 1.21 的 {@code BakedModel#isGui3d()} 已经没有了。原版里它是「物品模型是否按 3D 方块处理」的开关，
	 * 实际上等价于「这是不是一个方块物品」，这里用 {@link BlockItem} 近似。
	 */
	public static boolean isGui3d(ItemStack stack) {
		return stack.getItem() instanceof BlockItem;
	}

}
