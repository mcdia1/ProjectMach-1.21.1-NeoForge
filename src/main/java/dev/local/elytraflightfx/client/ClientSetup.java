package dev.local.elytraflightfx.client;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

public final class ClientSetup {
   public static void init(IEventBus modBus) {
      modBus.addListener(DriveShellLayer::register);
      NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre.class, DriveShellLayer::beginFrame);
      NeoForge.EVENT_BUS.register(new DriveLighting());
      NeoForge.EVENT_BUS.register(new Throttle());
      NeoForge.EVENT_BUS.register(new ClientFxHandler());
      NeoForge.EVENT_BUS.register(new FovHandler());
      NeoForge.EVENT_BUS.register(new CameraHandler());
      PostFxHandler postFx = new PostFxHandler();
      NeoForge.EVENT_BUS.register(postFx);
      modBus.addListener(RegisterClientReloadListenersEvent.class, event ->
         event.registerReloadListener((ResourceManagerReloadListener)resources -> {
            postFx.reload();
            AfterburnerFx.invalidateThrusterMesh();
            DriveLighting.invalidate();
            OdStarfield.reload();
         })
      );
      NeoForge.EVENT_BUS.register(new DabrBoost());
      NeoForge.EVENT_BUS.register(new HudRenderer());
      NeoForge.EVENT_BUS.register(new TerrainLoadOverlay());
      NeoForge.EVENT_BUS.register(new PreloadMarkerRenderer());
      NeoForge.EVENT_BUS.register(new ContrailRenderer());
      NeoForge.EVENT_BUS.register(new WingVaporRenderer());
      NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre.class, FlightModelPass::beginFrame);
      NeoForge.EVENT_BUS.register(new SelfModelFallback());
      NeoForge.EVENT_BUS.register(new CameraController());
      NeoForge.EVENT_BUS.register(new FlightFeel());
      NeoForge.EVENT_BUS.register(new RealisticFlight());
      NeoForge.EVENT_BUS.register(new SafeLanding());
      NeoForge.EVENT_BUS.register(new ChunkSkip());
      NeoForge.EVENT_BUS.register(new FlightResume());
      NeoForge.EVENT_BUS.register(new XaeroTrackedFeed());
      NeoForge.EVENT_BUS.register(new MachProbe());
      NeoForge.EVENT_BUS.register(new ElytraSoundMute());
      NeoForge.EVENT_BUS.register(new CruiseEdgeAudio());
      NeoForge.EVENT_BUS.register(new SoundPreviews());
      NeoForge.EVENT_BUS.register(new RingOverlay());
      NeoForge.EVENT_BUS.register(new SpeedLinesOverlay());
      NeoForge.EVENT_BUS.register(new RawMeteorRenderer());
      NeoForge.EVENT_BUS.register(new CountdownOverlay());
      NeoForge.EVENT_BUS.register(new RawShockwaveRenderer());
      NeoForge.EVENT_BUS.register(new RemoteFxRenderer());
      NeoForge.EVENT_BUS.register(new ChargeOrbRenderer());
      NeoForge.EVENT_BUS.register(new AfterburnerFx());
      NeoForge.EVENT_BUS.register(new EffectEditMode());
      NeoForge.EVENT_BUS.register(new Stage3DarkOverlay());
      NeoForge.EVENT_BUS.register(new EffectProbe());
      NeoForge.EVENT_BUS.register(new OnboardingHandler());
      NeoForge.EVENT_BUS.register(new HudEditorLink());
      NeoForge.EVENT_BUS.register(new HudEditorLink());
      NeoForge.EVENT_BUS.register(new HudDebugLink());
      NeoForge.EVENT_BUS.register(new HudFrameStream());
      NeoForge.EVENT_BUS.register(new UiSpecRenderer());
      NeoForge.EVENT_BUS.register(new VanillaHudRenderer());
      NeoForge.EVENT_BUS.register(new ControlPanelKey());
      NeoForge.EVENT_BUS.register(new SurvivalReporter());
      NeoForge.EVENT_BUS.register(new HeatAlarm());
      NeoForge.EVENT_BUS.register(new VoiceCallout());
      NeoForge.EVENT_BUS.register(new SpeedLock());
      NeoForge.EVENT_BUS.register(new FlightLimbAnim());
      NeoForge.EVENT_BUS.register(new BorderDash());
      NeoForge.EVENT_BUS.register(new Milestones());
      NeoForge.EVENT_BUS.register(new HoverMining());
      modBus.addListener(ControlPanelKey::registerKey);
      modBus.addListener(HudEditScreen::registerKey);
      NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ClientTickEvent.Post.class, HudEditScreen::onClientTick);
      modBus.addListener(MsdfFont::onRegisterShaders);
      modBus.addListener(HudRing::onRegisterShaders);
      modBus.addListener(HudShape::onRegisterShaders);
      modBus.addListener(HudStick::onRegisterShaders);
      modBus.addListener(HudOd::onRegisterShaders);
      modBus.addListener(HudStageFx::onRegisterShaders);
      modBus.addListener(HudAttitude::onRegisterShaders);
      modBus.addListener(WingVaporShader::onRegisterShaders);
      modBus.addListener(HudFuel::onRegisterShaders);
      modBus.addListener(HudFpm::onRegisterShaders);
      modBus.addListener(PanelRing::onRegisterShaders);
   }

   private ClientSetup() {
   }
}
