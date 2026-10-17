package com.simibubi.create.foundation.render;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 26.3 首人称渲染适配层。<br>
 * 旧版 Create 直接调 {@code ItemInHandRenderer.renderItem(...)} 和
 * {@code PlayerRenderer.renderRightHand/LeftHand(...)}，这两个入口在 26.3 都被删除了：
 * <ul>
 * <li>物品改为 {@link ItemModelResolver} + {@link ItemStackRenderState#submit}；</li>
 * <li>手臂改为 {@link AvatarRenderer#renderRightHand}，且渲染器要通过
 *     {@code AvatarRenderState} 从 {@code EntityRenderDispatcher} 取，不能再按实体取。</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public class FirstPersonRenderHelper {

	private FirstPersonRenderHelper() {}

	/**
	 * 26.3 替代 {@code ItemInHandRenderer.renderItem(entity, stack, context, leftHanded, poseStack, bufferSource, light)}。
	 */
	public static void renderItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
		SubmitNodeCollector submitNodeCollector, int light) {
		Minecraft mc = Minecraft.getInstance();
		if (stack.isEmpty() || mc.player == null)
			return;
		ItemStackRenderState state = new ItemStackRenderState();
		mc.getItemModelResolver()
			.updateForNonLiving(state, stack, context, mc.player);
		state.submit(poseStack, submitNodeCollector, light, OverlayTexture.NO_OVERLAY, 0);
	}

	/**
	 * 26.3 替代 {@code PlayerRenderer.renderRightHand/LeftHand(poseStack, bufferSource, light, player)}。
	 * 必须传入事件的 {@code PlayerRenderState}，因为渲染器现在按 render state 查找。
	 */
	public static void renderArm(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int light,
		boolean rightHand, PlayerRenderState playerState) {
		AvatarRenderState avatarState = playerState == null ? null : playerState.avatarRenderState;
		if (avatarState == null)
			return;
		Minecraft mc = Minecraft.getInstance();
		// 26.3 EntityRenderDispatcher has a dedicated getRenderer(AvatarRenderState) overload; without
		// the AvatarRenderState static type javac picks the generic <T extends Entity> overload instead.
		AvatarRenderer<?> renderer = mc.getEntityRenderDispatcher()
			.getRenderer(avatarState);
		Identifier skinTexture = avatarState.skin.body()
			.texturePath();
		boolean hasSleeve = rightHand ? avatarState.showRightSleeve : avatarState.showLeftSleeve;
		if (rightHand)
			renderer.renderRightHand(poseStack, submitNodeCollector, light, skinTexture, hasSleeve);
		else
			renderer.renderLeftHand(poseStack, submitNodeCollector, light, skinTexture, hasSleeve);
	}

	/**
	 * 取本地玩家的皮肤贴图路径，替代 {@code player.getSkin().texture()}。
	 */
	public static Identifier skinTexture() {
		AbstractClientPlayer player = Minecraft.getInstance().player;
		if (player == null)
			return DefaultPlayerSkin.getDefaultTexture();
		return player.getSkin()
			.body()
			.texturePath();
	}
}
