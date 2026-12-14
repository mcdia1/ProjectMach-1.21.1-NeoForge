package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.local.elytraflightfx.client.compat.IrisCompat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.slf4j.LoggerFactory;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.lwjgl.opengl.GL11;

public final class WingVaporRenderer {
   private final WingVaporEmitter emitter = new WingVaporEmitter();
   private final WingVaporRibbon ribbon = new WingVaporRibbon();
   private final int[] viewport = new int[4];
   private String lastPath;
   private boolean layerError;
   private ClientLevel world;
   private Vec3 sky;

   private void reset() {
      world = null;
      sky = null;
      emitter.reset();
   }

   @SubscribeEvent
   public void unload(LevelEvent.Unload event) {
      if (event.getLevel() == world) reset();
   }

   @SubscribeEvent
   public void logout(ClientPlayerNetworkEvent.LoggingOut event) {
      reset();
   }

   private boolean useLayers() {
      return IrisCompat.shaderPackInUse() && FxConfig.WING_VAPOR_SHADER_PACK_MODE.get() != FxConfig.VaporMode.FORCE_SHADER;
   }

   private boolean active(Minecraft mc) {
      return mc.level != null && mc.player != null && mc.player.isFallFlying() && !mc.player.isSpectator()
         && FxConfig.SPEC.isLoaded() && FxConfig.WING_VAPOR_ENABLED.get() && (useLayers()
            ? FxConfig.WING_VAPOR_SHADER_PACK_MODE.get() != FxConfig.VaporMode.DISABLED_WITH_PACK
            : WingVaporShader.available());
   }

   @SubscribeEvent
   public void tick(ClientTickEvent.Post event) {
      Minecraft mc = Minecraft.getInstance();
      if (world != mc.level) reset();
      if (!active(mc)) {
         reset();
      } else if (!mc.isPaused()) {
         world = mc.level;
         emitter.update(mc.player);
         sky = null;
      }
   }

   @SubscribeEvent
   public void render(RenderLevelStageEvent event) {
      if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || IrisCompat.renderingShadowPass()) return;
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (mc.level != world || !emitter.owns(player) || !active(mc)
            || emitter.left.size() + emitter.right.size() == 0) return;
      boolean layers = useLayers();
      if (FxConfig.WING_VAPOR_DEBUG_LOG.get()) {
         String path = "iris="+IrisCompat.shaderPackInUse()+" path="+(layers ? FxConfig.WING_VAPOR_IRIS_RENDER_TYPE.get() : "shader");
         if (!path.equals(lastPath)) LoggerFactory.getLogger("ProjectMach").info("[projectmach] wing vapor {}",path);
         lastPath = path;
      } else lastPath = null;
      try {
         float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
         Vec3 camera = event.getCamera().getPosition();
         if (!layers && sky == null) sky = world.getSkyColor(camera, partial);
         GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
         ribbon.projection(event.getProjectionMatrix(), viewport[3]);
         if (layers) {
            RenderType type = WingVaporLayers.type();
            try (PackState state = new PackState(true, false); ByteBufferBuilder bytes = new ByteBufferBuilder(131072)) {
               MultiBufferSource.BufferSource batch = MultiBufferSource.immediate(bytes);
               VertexConsumer out = batch.getBuffer(type);
               append(out, camera, player, partial, new WingVaporLayers(world, camera, out));
               batch.endBatch(type);
               layerError = false;
            } finally {
               ribbon.useLayers(null);
            }
            return;
         }
         BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_TEX_COLOR);
         append(builder, camera, player, partial, null);
         MeshData mesh = builder.build();
         if (mesh != null) WingVaporShader.draw(mesh, sky);
      } catch (RuntimeException | LinkageError error) {
         if (layers) {
            if (!layerError) LoggerFactory.getLogger("ProjectMach").warn("Wing vapor RenderType draw failed", error);
            layerError = true;
         } else WingVaporShader.disable(error);
         reset();
      }
   }

   private void append(VertexConsumer out, Vec3 camera, LocalPlayer player, float partial, WingVaporLayers layers) {
      ribbon.begin(out, camera, emitter.time(partial), FxConfig.WING_VAPOR_LIFETIME_TICKS.get(),
         FxConfig.WING_VAPOR_START_WIDTH.get(), FxConfig.WING_VAPOR_GROW_WIDTH.get(), FxConfig.WING_VAPOR_RENDER_DISTANCE.get());
      ribbon.useLayers(layers);
      float strength = emitter.intensity(partial);
      ribbon.append(emitter.left, emitter.left.connected() ? emitter.tip(player, partial, -1) : null, strength);
      ribbon.append(emitter.right, emitter.right.connected() ? emitter.tip(player, partial, 1) : null, strength);
   }
}
