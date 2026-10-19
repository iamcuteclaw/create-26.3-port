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

	public static final ModelSwapper MODEL_SWAPPER;
	public static final CasingConnectivity CASING_CONNECTIVITY;
	public static final ClientSchematicLoader SCHEMATIC_SENDER;
	public static final SchematicHandler SCHEMATIC_HANDLER;
	public static final SchematicAndQuillHandler SCHEMATIC_AND_QUILL_HANDLER;
	public static final SuperGlueSelectionHandler GLUE_HANDLER;
	public static final ZapperRenderHandler ZAPPER_RENDER_HANDLER;
	public static final PotatoCannonRenderHandler POTATO_CANNON_RENDER_HANDLER;
	public static final SoulPulseEffectHandler SOUL_PULSE_EFFECT_HANDLER;
	public static final GlobalRailwayManager RAILWAYS;
	public static final ValueSettingsClient VALUE_SETTINGS_HANDLER;
	public static final ClientResourceReloadListener RESOURCE_RELOAD_LISTENER;

	// mc26.3 port: static initialisation order is dumped to stderr so a failure here can be
	// attributed to a specific handler instead of a bare 'ExceptionInInitializerError: null'.
	static {
		System.err.println("### CreateClient init: MODEL_SWAPPER");
		System.err.flush();
		MODEL_SWAPPER = new ModelSwapper();
		System.err.println("### CreateClient init: CASING_CONNECTIVITY");
		System.err.flush();
		CASING_CONNECTIVITY = new CasingConnectivity();
		System.err.println("### CreateClient init: SCHEMATIC_SENDER");
		System.err.flush();
		SCHEMATIC_SENDER = new ClientSchematicLoader();
		System.err.println("### CreateClient init: SCHEMATIC_HANDLER");
		System.err.flush();
		try {
			SCHEMATIC_HANDLER = new SchematicHandler();
		} catch (Throwable t) {
			System.err.println("### SchematicHandler CONSTRUCTOR FAILED: " + t);
			t.printStackTrace(System.err);
			System.err.flush();
			throw t;
		}
		System.err.println("### CreateClient init: SCHEMATIC_AND_QUILL_HANDLER");
		System.err.flush();
		SCHEMATIC_AND_QUILL_HANDLER = new SchematicAndQuillHandler();
		System.err.println("### CreateClient init: GLUE_HANDLER");
		System.err.flush();
		GLUE_HANDLER = new SuperGlueSelectionHandler();
		System.err.println("### CreateClient init: ZAPPER_RENDER_HANDLER");
		System.err.flush();
		ZAPPER_RENDER_HANDLER = new ZapperRenderHandler();
		System.err.println("### CreateClient init: POTATO_CANNON_RENDER_HANDLER");
		System.err.flush();
		POTATO_CANNON_RENDER_HANDLER = new PotatoCannonRenderHandler();
		System.err.println("### CreateClient init: SOUL_PULSE_EFFECT_HANDLER");
		System.err.flush();
		SOUL_PULSE_EFFECT_HANDLER = new SoulPulseEffectHandler();
		System.err.println("### CreateClient init: RAILWAYS");
		System.err.flush();
		RAILWAYS = new GlobalRailwayManager();
		System.err.println("### CreateClient init: VALUE_SETTINGS_HANDLER");
		System.err.flush();
		VALUE_SETTINGS_HANDLER = new ValueSettingsClient();
		System.err.println("### CreateClient init: RESOURCE_RELOAD_LISTENER");
		System.err.flush();
		RESOURCE_RELOAD_LISTENER = new ClientResourceReloadListener();
		System.err.println("### CreateClient <clinit> completed");
		System.err.flush();
	}

	public CreateClient(IEventBus modEventBus) {
		onCtorClient(modEventBus);
	}

	public static void onCtorClient(IEventBus modEventBus) {
		IEventBus neoEventBus = NeoForge.EVENT_BUS;

		modEventBus.addListener(CreateClient::clientInit);
		modEventBus.addListener(AllParticleTypes::registerFactories);
		// 26.3: custom arm poses moved from PlayerRendererMixin to IClientItemExtensions
		modEventBus.addListener(CreateClient::registerClientExtensions);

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
		//
		// mc26.3: registerItem allows one registration per item, and every item below is now
		// registered exactly once through SimpleCustomRenderer (which also forwards getArmPose).
		// The previous extra registerItem calls for POTATO_CANNON / WORLDSHAPER caused
		// "Duplicate client extensions registration for create:potato_cannon".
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
