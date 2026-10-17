package com.simibubi.create.content.equipment.armor;

import com.simibubi.create.AllItems;
import com.simibubi.create.Create;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderArmEvent;

@EventBusSubscriber(value = Dist.CLIENT)
public class NetheriteBacktankFirstPersonRenderer {

	private static final Identifier BACKTANK_ARMOR_LOCATION =
		Create.asResource("textures/models/armor/netherite_diving_arm.png");

	private static boolean rendererActive = false;

	public static void clientTick() {
		Minecraft mc = Minecraft.getInstance();
		rendererActive =
			mc.player != null && AllItems.NETHERITE_BACKTANK.isIn(mc.player.getItemBySlot(EquipmentSlot.CHEST));
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public static void onRenderPlayerHand(RenderArmEvent event) {
		if (!rendererActive)
			return;

		// TODO(mc26.3): 26.3 的 RenderArmEvent 直接给出已摆好姿势的手臂 ModelPart 与
		// SubmitNodeCollector，不再暴露 PlayerRenderer/PlayerModel；这里直接把背罐材质
		// 贴到该手臂部件上提交。
		event.getSubmitNodeCollector()
			.submitModelPart(event.getArmPart(), event.getPoseStack(),
				RenderTypes.entityCutout(BACKTANK_ARMOR_LOCATION), event.getLightCoords(),
				OverlayTexture.NO_OVERLAY, null, -1, 0);
		event.setCanceled(true);
	}

}
