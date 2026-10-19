package com.simibubi.create.foundation.item.render;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import com.simibubi.create.foundation.item.CustomArmPoseItem;

/**
 * 26.3 删除了 {@code IClientItemExtensions#getCustomRenderer()}，所以这里不再负责「取回渲染器」，
 * 只保留 {@code initializeClient} 需要的注册入口——真正的渲染器存在 {@link CustomRenderedItems} 里。
 * <p>
 * mc26.3: {@code RegisterClientExtensionsEvent#registerItem} 对同一物品只允许注册一次，而
 * {@link CustomArmPoseItem}（潜影握把、土豆炮、以及所有 ZapperItem 派生物品）同时需要 arm pose
 * 和自定义渲染器。早先的写法对这类物品调用了两次 {@code registerItem}，26.3 会抛
 * {@code IllegalStateException: Duplicate client extensions registration}。
 * 现在统一由本类注册，并把 arm pose 转发给物品自身。
 */
public class SimpleCustomRenderer implements IClientItemExtensions {

	protected final Item item;
	protected final CustomRenderedItemModelRenderer renderer;

	protected SimpleCustomRenderer(Item item, CustomRenderedItemModelRenderer renderer) {
		this.item = item;
		this.renderer = renderer;
	}

	public static SimpleCustomRenderer create(Item item, CustomRenderedItemModelRenderer renderer) {
		CustomRenderedItems.register(item, renderer);
		return new SimpleCustomRenderer(item, renderer);
	}

	public CustomRenderedItemModelRenderer getRenderer() {
		return renderer;
	}

	@Override
	public HumanoidModel.@Nullable ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
		return item instanceof CustomArmPoseItem armPoseItem ? armPoseItem.getArmPose(entity, hand, stack) : null;
	}

}