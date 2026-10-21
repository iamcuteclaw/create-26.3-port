package com.simibubi.create;

import com.mojang.renderpearl.backend.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.simibubi.create.foundation.item.render.SimpleCustomRenderer;
import com.simibubi.create.foundation.item.render.CustomRenderedItems;
import com.simibubi.create.compat.Mods;
import com.simibubi.create.compat.ftb.FTBIntegration;
import com.simibubi.create.compat.pojav.PojavChecker;
import com.simibubi.create.foundation.networking.ClientboundPacketPayload;
import com.simibubi.create.content.contraptions.glue.SuperGlueSelectionHandler;
import com.simibubi.create.content.contraptions.render.ContraptionEntityRenderer;
import com.simibubi.create.content.decoration.encasing.CasingConnectivity;
import com.simibubi.create.content.equipment.bell.SoulPulseEffectHandler;
import com.simibubi.create.content.equipment.potatoCannon.PotatoCannonRenderHandler;
import com.simibubi.create.content.equipment.zapper.ZapperRenderHandler;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.waterwheel.WaterWheelRenderer;
import com.simibubi.create.content.schematics.client.ClientSchematicLoader;
import com.simibubi.create.content.schematics.client.SchematicAndQuillHandler;
import com.simibubi.create.content.schematics.client.SchematicHandler;
import com.simibubi.create.content.trains.GlobalRailwayManager;
import com.simibubi.create.foundation.ClientResourceReloadListener;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsClient;
import com.simibubi.create.foundation.model.ModelSwapper;
import com.simibubi.create.foundation.ponder.CreatePonderPlugin;
import com.simibubi.create.foundation.render.AllInstanceTypes;
import com.simibubi.create.foundation.render.CreateBuffers;
import com.simibubi.create.infrastructure.config.AllConfigs;
import com.simibubi.create.infrastructure.gui.CreateMainMenuScreen;

import net.createmod.catnip.api.client.render.SuperByteBufferCache;
import net.createmod.ponder.api.client.PonderIndex;
import net.minecraft.ChatFormatting;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = Create.ID, dist = Dist.CLIENT)
public class CreateClient {

	public static final ModelSwapper MODEL_SWAPPER = new ModelSwapper();
	public static final CasingConnectivity CASING_CONNECTIVITY = new CasingConnectivity();

	public static final ClientSchematicLoader SCHEMATIC_SENDER = new ClientSchematicLoader();
	public static final SchematicHandler SCHEMATIC_HANDLER = new SchematicHandler();
	public static final SchematicAndQuillHandler SCHEMATIC_AND_QUILL_HANDLER = new SchematicAndQuillHandler();
	public static final SuperGlueSelectionHandler GLUE_HANDLER = new SuperGlueSelectionHandler();

	public static final ZapperRenderHandler ZAPPER_RENDER_HANDLER = new ZapperRenderHandler();
	public static final PotatoCannonRenderHandler POTATO_CANNON_RENDER_HANDLER = new PotatoCannonRenderHandler();
	public static final SoulPulseEffectHandler SOUL_PULSE_EFFECT_HANDLER = new SoulPulseEffectHandler();
	public static final GlobalRailwayManager RAILWAYS = new GlobalRailwayManager();
	public static final ValueSettingsClient VALUE_SETTINGS_HANDLER = new ValueSettingsClient();

	public static final ClientResourceReloadListener RESOURCE_RELOAD_LISTENER = new ClientResourceReloadListener();

	public CreateClient(IEventBus modEventBus) {
		onCtorClient(modEventBus);
	}

	public static void onCtorClient(IEventBus modEventBus) {
		IEventBus neoEventBus = NeoForge.EVENT_BUS;

		// 26.3: 思索场景用 picture-in-picture 渲染，而 GuiRenderer 的渲染器列表在 GameRenderer
		// 构造时就取走了；Ponder 自己要到 FMLClientSetupEvent 才注册 → 场景永远画不出来（只剩 GUI）。
		// 这里在 mod 构造期就把它补进 catnip 的注册表。
		com.simibubi.create.compat.ponder.PonderPipRendererFix.registerEarly();

		// 26.3: Minecraft 不再通用地调用 Screen#tick()，PonderUI 因此永远不会 tick
		// ⇒ 场景时间不推进、元素 fade 恒为 0 ⇒ 几何全黑（看上去就是思索界面空白）。
		// 这里在客户端 tick 时代为驱动 Ponder 自己的界面。
		neoEventBus.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Pre event) ->
			com.simibubi.create.compat.ponder.PonderScreenTickDriver.tickActiveScreen());

		modEventBus.addListener(CreateClient::clientInit);
		// 26.3: catnip/ponder 的 ConfigValue 无法自行初始化（trySet 会 assertInitialized），
		// 且它们的配置在 FMLClientSetupEvent 才注册，ModConfigEvent.Loading 不会再触发。
		// 加载完成时补一次默认值，否则打开 Ponder 会崩（editingMode accessed too early）。
		modEventBus.addListener((net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent event) ->
			event.enqueueWork(com.simibubi.create.foundation.config.CatnipConfigDefaults::applyIfNeeded));
		// 26.3: Ponder 键位若落地为"未绑定"，这里补回默认 W（并打一行日志便于排查）
		modEventBus.addListener((net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent event) ->
			event.enqueueWork(com.simibubi.create.foundation.config.PonderKeybindDefaults::applyIfNeeded));
		// 诊断：确认思索场景的 PiP 渲染器是否真的进了 GuiRenderer
		modEventBus.addListener((net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent event) ->
			event.enqueueWork(com.simibubi.create.compat.ponder.PonderPipRendererFix::logState));
		modEventBus.addListener(AllParticleTypes::registerFactories);
		// 26.3: custom arm poses moved from PlayerRendererMixin to IClientItemExtensions
		modEventBus.addListener(CreateClient::registerClientExtensions);
		// Vulkan 路线 D：Create 自建的 renderpearl 管线（仅 Vulkan 下生效）
		modEventBus.addListener(com.simibubi.create.compat.vulkan.VulkanProbe::registerPipelines);

		AllInstanceTypes.init();

		MODEL_SWAPPER.registerListeners(modEventBus);

		ZAPPER_RENDER_HANDLER.registerListeners(neoEventBus);
		POTATO_CANNON_RENDER_HANDLER.registerListeners(neoEventBus);

		Mods.FTBLIBRARY.executeIfInstalled(() -> () -> FTBIntegration.init(modEventBus, neoEventBus));
		// mc26.3: compat/sodium is excluded from the source set (see build.gradle), so the
		// Sodium-specific init cannot be referenced from here.
		PojavChecker.init();
	}

	private static void registerClientExtensions(RegisterClientExtensionsEvent event) {
		// mc26.3: Item#initializeClient(Consumer<IClientItemExtensions>) was removed, so the per-item
		// hook never runs. Each custom-rendered item now exposes registerCustomRenderer(), which feeds
		// CustomRenderedItems; the extensions are registered from that map.
		AllItems.WRENCH.get()
			.registerCustomRenderer();
		AllItems.SAND_PAPER.get()
			.registerCustomRenderer();
		AllItems.RED_SAND_PAPER.get()
			.registerCustomRenderer();
		AllItems.POTATO_CANNON.get()
			.registerCustomRenderer();
		AllItems.EXTENDO_GRIP.get()
			.registerCustomRenderer();
		AllItems.CARDBOARD_SWORD.get()
			.registerCustomRenderer();
		AllItems.WAND_OF_SYMMETRY.get()
			.registerCustomRenderer();
		AllItems.WORLDSHAPER.get()
			.registerCustomRenderer();
		AllItems.LINKED_CONTROLLER.get()
			.registerCustomRenderer();

		CustomRenderedItems.forEach((item, renderer) -> event.registerItem(SimpleCustomRenderer.create(item, renderer), item));
	}

	public static void clientInit(final FMLClientSetupEvent event) {
		//BUFFER_CACHE.registerCompartment(CachedBufferer.GENERIC_BLOCK);
		//BUFFER_CACHE.registerCompartment(CachedPartialBuffers.partial);
		//BUFFER_CACHE.registerCompartment(CachedBufferer.DIRECTIONAL_PARTIAL);
		//BUFFER_CACHE.registerCompartment(KineticBlockEntityRenderer.KINETIC_BLOCK);
		//BUFFER_CACHE.registerCompartment(WaterWheelRenderer.WATER_WHEEL);
		//BUFFER_CACHE.registerCompartment(ContraptionRenderInfo.CONTRAPTION, 20);
		//BUFFER_CACHE.registerCompartment(WorldSectionElement.DOC_WORLD_SECTION, 20);

		SuperByteBufferCache.getInstance().registerCompartment(KineticBlockEntityRenderer.KINETIC_BLOCK);
		SuperByteBufferCache.getInstance().registerCompartment(WaterWheelRenderer.WATER_WHEEL);
		SuperByteBufferCache.getInstance().registerCompartment(ContraptionEntityRenderer.CONTRAPTION, 20);
		SuperByteBufferCache.getInstance().registerCompartment(CreateBuffers.partialModelCompartment());

		AllPartialModels.init();

		registerClientboundPacketHandlers();


		//AllPonderTags.register();
		//PonderIndex.register();
		PonderIndex.addPlugin(new CreatePonderPlugin());

	}

	/// Binds every clientbound payload to its own {@code handle(LocalPlayer)} method. Catnip only
	/// auto-binds serverbound self-handling payloads, so client handlers are registered here.
	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static void registerClientboundPacketHandlers() {
		for (AllPackets packet : AllPackets.values()) {
			if (!packet.isClientbound())
				continue;
			net.createmod.catnip.api.client.network.ClientNetworkHelper.INSTANCE.registerPayloadHandler(
				(net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type) packet.type(),
				(payload, player) -> ((ClientboundPacketPayload) payload).handle(player));
		}
	}

	public static void invalidateRenderers() {
		SCHEMATIC_HANDLER.updateRenderers();
	}

	public static void checkGraphicsFanciness() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null)
			return;

		if (mc.options.graphicsPreset().get() != GraphicsPreset.FABULOUS)
			return;

		if (AllConfigs.client().ignoreFabulousWarning.get())
			return;

        MutableComponent text = ComponentUtils.wrapInSquareBrackets(Component.literal("WARN"))
			.withStyle(ChatFormatting.GOLD)
			.append(Component.literal(" Some of Create's visual features will not be available while Fabulous graphics are enabled!"))
			.withStyle(style -> {
                return style
                    .withClickEvent(new ClickEvent.RunCommand("/create dismissFabulousWarning"))
                    .withHoverEvent(new HoverEvent.ShowText(
                            Component.literal("Click here to disable this warning")));
            });

		mc.player.sendSystemMessage(text);
	}

}
