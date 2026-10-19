package com.simibubi.create.foundation;

import com.simibubi.create.CreateClient;
import com.simibubi.create.compat.flywheel.FlywheelReloadBridge;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.logistics.tableCloth.TableClothModel;
import com.simibubi.create.foundation.sound.SoundScapes;

import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

public class ClientResourceReloadListener implements ResourceManagerReloadListener {

	@Override
	public void onResourceManagerReload(ResourceManager resourceManager) {
		CreateClient.invalidateRenderers();
		SoundScapes.invalidateAll();
		BeltHelper.uprightCache.clear();
		TableClothModel.reload();
		// 26.3: Flywheel 自己的「重载完成」mixin 没有生效（详见 FlywheelReloadBridge），
		// 由这里把后端重选请求排队，下一个 client tick 投递到 mod 总线。
		FlywheelReloadBridge.requestBackendRechoose();
	}

}
