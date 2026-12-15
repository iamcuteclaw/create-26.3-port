package com.simibubi.create.foundation.mixin.accessor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.renderer.item.ItemStackRenderState.LayerRenderState;
import net.minecraft.client.resources.model.cuboid.ItemTransform;

/**
 * mc26.3: {@link LayerRenderState#itemTransform} 是私有的，只有 public 的 setter。
 *
 * <p>自绘物品需要读取原模型解析出的 display 段变换，转挂到 special-model 层上
 * （对齐 vanilla {@code SpecialModelWrapper} 的 {@code applyToLayer} 行为）。
 */
@Mixin(LayerRenderState.class)
public interface LayerRenderStateAccessor {

	@Accessor("itemTransform")
	ItemTransform create$getItemTransform();
}
