package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;

public final class EmberPlume {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/effect/ember.png");
   private static final List<EmberPlume.Ember> EMBERS = new ArrayList<>();
   private static final int MAX_EMBERS = 2600;

   public static int count() {
      return EMBERS.size();
   }

   public static void spawn(double x, double y, double z, double vx, double vy, double vz, float size, float red, float green, float blue, int life) {
      if (EMBERS.size() < 2600) {
         EmberPlume.Ember ember = new EmberPlume.Ember();
         ember.x = x;
         ember.y = y;
         ember.z = z;
         ember.vx = vx;
         ember.vy = vy;
         ember.vz = vz;
         ember.size = size;
         ember.red = red;
         ember.green = green;
         ember.blue = blue;
         ember.life = life;
         ember.maxLife = life;
         EMBERS.add(ember);
      }
   }

   public static void clear() {
      EMBERS.clear();
   }

   public static void tick() {
      if (!EMBERS.isEmpty()) {
         Iterator<EmberPlume.Ember> it = EMBERS.iterator();

         while (it.hasNext()) {
            EmberPlume.Ember e = it.next();
            e.x = e.x + e.vx;
            e.y = e.y + e.vy;
            e.z = e.z + e.vz;
            e.vx *= 0.985;
            e.vy *= 0.985;
            e.vz *= 0.985;
            if (--e.life <= 0) {
               it.remove();
            }
         }
      }
   }

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_PARTICLES && !EMBERS.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null) {
            Vec3 camera = event.getCamera().getPosition();
            PoseStack poseStack = event.getPoseStack();
            RenderType renderType = RenderType.entityTranslucentEmissive(TEXTURE, false);
            VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(renderType);

            for (EmberPlume.Ember e : EMBERS) {
               float fade = (float)e.life / e.maxLife;
               float size = e.size * (0.55F + 0.45F * fade);
               int alpha = (int)(255.0F * Math.min(1.0F, fade * 1.6F));
               poseStack.pushPose();
               poseStack.translate(e.x - camera.x, e.y - camera.y, e.z - camera.z);
               poseStack.mulPose(event.getCamera().rotation());
               Matrix4f matrix = poseStack.last().pose();
               emit(consumer, matrix, size, alpha);
               poseStack.popPose();
            }

            mc.renderBuffers().bufferSource().endBatch(renderType);
         }
      }
   }

   private static void emit(VertexConsumer consumer, Matrix4f matrix, float size, int alpha) {
      consumer.addVertex(matrix, -size, -size, 0.0F)
         .setColor(255, 255, 255, alpha)
         .setUv(0.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 0.0F, 1.0F);
      consumer.addVertex(matrix, size, -size, 0.0F)
         .setColor(255, 255, 255, alpha)
         .setUv(1.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 0.0F, 1.0F);
      consumer.addVertex(matrix, size, size, 0.0F)
         .setColor(255, 255, 255, alpha)
         .setUv(1.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 0.0F, 1.0F);
      consumer.addVertex(matrix, -size, size, 0.0F)
         .setColor(255, 255, 255, alpha)
         .setUv(0.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 0.0F, 1.0F);
   }

   private static void emit(VertexConsumer consumer, Matrix4f matrix, float size, EmberPlume.Ember e, int alpha) {
      int r = (int)(e.red * 255.0F);
      int g = (int)(e.green * 255.0F);
      int b = (int)(e.blue * 255.0F);
      consumer.addVertex(matrix, -size, -size, 0.0F)
         .setColor(r, g, b, alpha)
         .setUv(0.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 0.0F, 1.0F);
      consumer.addVertex(matrix, size, -size, 0.0F)
         .setColor(r, g, b, alpha)
         .setUv(1.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 0.0F, 1.0F);
      consumer.addVertex(matrix, size, size, 0.0F)
         .setColor(r, g, b, alpha)
         .setUv(1.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 0.0F, 1.0F);
      consumer.addVertex(matrix, -size, size, 0.0F)
         .setColor(r, g, b, alpha)
         .setUv(0.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 0.0F, 1.0F);
   }

   static final class Ember {
      double x;
      double y;
      double z;
      double vx;
      double vy;
      double vz;
      float size;
      float red;
      float green;
      float blue;
      int life;
      int maxLife;
   }
}
