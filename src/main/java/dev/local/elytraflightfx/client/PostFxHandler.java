package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.shaders.AbstractUniform;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.FxConfig;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EffectInstance;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.bus.api.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PostFxHandler {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final ResourceLocation CHAIN = ResourceLocation.fromNamespaceAndPath("projectmach", "shaders/post/sonic_boom.json");
   private PostChain chain;
   private boolean failed;
   private int lastWidth = -1;
   private int lastHeight = -1;
   private static Field passesField;

   void reload() {
      if (this.chain != null) {
         this.chain.close();
         this.chain = null;
      }
      this.failed = false;
   }

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (!ControlPanelScreen.isOpen()) {
         if (event.getStage() == Stage.AFTER_LEVEL) {
            if (!this.failed && cfgBool(FxConfig.ENABLE_POST_FX, true)) {
               boolean active = ClientFxHandler.isOverStart();
               float secondsSinceBoom = ClientFxHandler.getSecondsSinceBoom();
               boolean boomPhase = secondsSinceBoom >= 0.0F && secondsSinceBoom < 1.2F;
               boolean charging = ClientFxHandler.getChargeProgress() > 0.001F;
               if (active || boomPhase || charging) {
                  Minecraft mc = Minecraft.getInstance();
                  if (mc.level != null) {
                     int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
                     int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
                     int[] viewport = new int[4];
                     GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
                     try {
                        int width = mc.getWindow().getWidth();
                        int height = mc.getWindow().getHeight();
                        if (this.chain == null) {
                           RenderTarget main = mc.getMainRenderTarget();
                           this.chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), main, CHAIN);
                           this.chain.resize(width, height);
                           this.lastWidth = width;
                           this.lastHeight = height;
                           LOG.info("[projectmach] sonic_boom post chain loaded");
                        } else if (width != this.lastWidth || height != this.lastHeight) {
                           this.chain.resize(width, height);
                           this.lastWidth = width;
                           this.lastHeight = height;
                        }

                        float intensity = Math.min(1.0F, Math.max(0.0F, ClientFxHandler.getIntensity()));
                        float throttle = active ? 0.6F + 0.4F * intensity : 0.0F;
                        float ripple = secondsSinceBoom < 0.0F ? 2.0F : Math.min(2.0F, secondsSinceBoom);
                        float charge = ClientFxHandler.getChargeProgress();
                        float chargeShake = charge * charge * 0.85F * (float)cfgDouble(FxConfig.CHARGE_SHAKE, 1.0);
                        float boomShake = secondsSinceBoom < 0.0F ? 0.0F : Math.max(0.0F, 1.0F - secondsSinceBoom * 3.0F);
                        float takeoff = Math.max(chargeShake, boomShake);
                        float time = (float)mc.level.getGameTime() * 0.05F;
                        int stage = DabrBoost.getStage();
                        float shakeScale = 1.0F;
                        if (cfgBool(FxConfig.ENABLE_SHAKE, true)) {
                           double defaultTop;
                           double configuredTop;
                           float stageBias;
                           if (stage == 1) {
                              defaultTop = 0.5;
                              configuredTop = cfgDouble(FxConfig.PUSH_BUZZ_DEG, defaultTop);
                              stageBias = 0.85F;
                           } else if (stage == 2) {
                              defaultTop = 0.83;
                              configuredTop = cfgDouble(FxConfig.MAX_BUZZ_DEG, defaultTop);
                              stageBias = 1.0F;
                           } else {
                              defaultTop = 1.6;
                              configuredTop = cfgDouble(FxConfig.OVERDRIVE_BUZZ_DEG, defaultTop);
                              stageBias = 1.0F;
                           }

                           double ratio = defaultTop > 1.0E-4 ? configuredTop / defaultTop : 1.0;
                           shakeScale = (float)(stageBias * Math.max(0.0, ratio));
                           if (stage >= 3 && !ClientFxHandler.odShakeEnabled()) {
                              shakeScale = 0.0F;
                           }
                        } else {
                           shakeScale = 0.0F;
                        }

                        this.applyUniforms(throttle, ripple, takeoff, time, shakeScale);
                        processColorOnly(this.chain, event.getPartialTick().getGameTimeDeltaPartialTick(false));
                     } catch (Exception error) {
                        this.failed = true;
                        LOG.warn("[projectmach] Sonic boom post effect failed. It will retry after a resource reload.", error);
                     } finally {
                        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
                        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
                        RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
                     }
                  }
               }
            }
         }
      }
   }

   private static void processColorOnly(PostChain chain, float partialTick) {
      // The final 1.21.1 blit clears main and draws a full-screen quad with GL_ALWAYS.
      // Mask both depth writes so the subsequent drive and exhaust see the pilot and terrain.
      boolean depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
      int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
      try {
         RenderSystem.depthMask(false);
         chain.process(partialTick);
      } finally {
         RenderSystem.depthFunc(depthFunc);
         RenderSystem.depthMask(depthWrite);
      }
   }

   private void applyUniforms(float throttle, float ripple, float takeoff, float time, float shakeScale) {
      List<PostPass> passes = this.findPasses();
      if (passes != null) {
         for (PostPass pass : passes) {
            if ("efx_sonic_boom".equals(pass.getName())) {
               EffectInstance effect = pass.getEffect();
               if (effect != null) {
                  set(effect, "Throttle", throttle);
                  set(effect, "RippleTime", ripple);
                  set(effect, "Time", time);
                  set(effect, "TakeoffShake", takeoff);
                  set(effect, "ShakeScale", shakeScale);
               }
            }
         }
      }
   }

   private List<PostPass> findPasses() {
      try {
         if (passesField == null) {
            for (Field field : PostChain.class.getDeclaredFields()) {
               if (List.class.isAssignableFrom(field.getType())) {
                  field.setAccessible(true);
                  if (field.get(this.chain) instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof PostPass) {
                     passesField = field;
                     LOG.info("[projectmach] post chain passes field resolved: {}", field.getName());
                     break;
                  }
               }
            }
         }

         return passesField == null ? null : (List)passesField.get(this.chain);
      } catch (Throwable var7) {
         LOG.warn("[projectmach] could not read post chain passes: {}", var7.toString());
         return null;
      }
   }

   private static void set(EffectInstance effect, String name, float value) {
      AbstractUniform uniform = effect.safeGetUniform(name);
      if (uniform != null) {
         uniform.set(value);
      }
   }

   private static boolean cfgBool(BooleanValue value, boolean fallback) {
      return FxConfig.SPEC.isLoaded() ? (Boolean)value.get() : fallback;
   }

   private static double cfgDouble(DoubleValue value, double fallback) {
      return FxConfig.SPEC.isLoaded() ? (Double)value.get() : fallback;
   }
}
