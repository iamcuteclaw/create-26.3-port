package com.simibubi.create.foundation.mixin.accessor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.renderer.item.ItemStackRenderState;

/**
 * mc26.3: {@link ItemStackRenderState} 的层数组与活动层数是私有的。
 *
 * <p>Create 的自绘物品（对称之杖/加农炮/伸缩手等）需要遍历原模型解析出的各层，
 * 提取 display 段变换（交给 vanilla 的 special 层统一应用）并把层变换清成
 * {@code NO_TRANSFORM}（重放时不再二次变换）。
 */
@Mixin(ItemStackRenderState.class)
public interface ItemStackRenderStateAccessor {

	@Accessor("layers")
	net.minecraft.client.renderer.item.ItemStackRenderState.LayerRenderState[] create$getLayers();

	@Accessor("activeLayerCount")
	int create$getActiveLayerCount();
}
