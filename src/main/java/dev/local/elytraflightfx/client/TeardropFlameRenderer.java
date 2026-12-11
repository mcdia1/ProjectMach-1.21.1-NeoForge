package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;

public final class TeardropFlameRenderer {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/effect/flame_flipbook60.png");
   private static final int ATLAS_COLS = 10;
   private static final int ATLAS_ROWS = 6;
   private static final int FRAME_COUNT = 60;
   private static final int TICKS_PER_FRAME = 1;
   private static final int RING_SEGMENTS = 18;
   private static final int AXIAL_STEPS = 30;
   private static final double MAX_RADIUS = 2.6;
   private static final double LENGTH = 15.0;
   private static final double NOSE_OFFSET = 1.0;
   private static final double HEIGHT = 0.35;
   private static final double UV_WRAP = 2.0;
   private static float fade;
   private static Vec3 smoothAxis;
   private static final float FADE_IN_STEP = 0.0055F;
   private static final float FADE_OUT_STEP = 0.02F;
   private static final double AXIS_SMOOTHING = 0.09;

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_ENTITIES) {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player != null && mc.level != null) {
            boolean wanted = Stage3Sequence.isBurning() && player.getDeltaMovement().length() > 1.0;
            if (wanted) {
               fade = Math.min(1.0F, fade + 0.0055F);
            } else {
               fade = Math.max(0.0F, fade - 0.02F);
            }

            if (!(fade <= 0.01F)) {
               boolean modelSpace = EffectSpace.active(player);
               Vec3 motion = player.getDeltaMovement();
               Vec3 rawAxis = modelSpace ? EffectSpace.axis() : EffectAnchor.axis(player, motion);
               if (modelSpace) {
                  smoothAxis = rawAxis;
               } else if (smoothAxis == null) {
                  smoothAxis = rawAxis;
               } else {
                  smoothAxis = smoothAxis.scale(0.91).add(rawAxis.scale(0.09));
                  smoothAxis = smoothAxis.length() < 1.0E-4 ? rawAxis : smoothAxis.normalize();
               }

               Vec3 axis = smoothAxis;
               Vec3 origin = modelSpace ? EffectSpace.up().scale(0.35) : EffectAnchor.origin(player, event.getPartialTick().getGameTimeDeltaPartialTick(false), 0.35);
               Vec3 u = axis.cross(modelSpace ? EffectSpace.up() : EffectAnchor.up(player));
               if (u.length() < 0.1) {
                  u = axis.cross(modelSpace ? EffectSpace.right() : EffectAnchor.right(player));
               }

               u = u.normalize();
               Vec3 v = axis.cross(u).normalize();
               PoseStack poseStack = event.getPoseStack();
               EffectSpace.push(poseStack, event, player);
               Matrix4f matrix = EffectSpace.matrix(poseStack);
               Vec3 camera = EffectSpace.cameraOffset(modelSpace, event);
               RenderType renderType = RenderType.entityTranslucentEmissive(TEXTURE, false);
               VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(renderType);
               double time = (float)mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
               int frame = (int)(time / 1.0 % 60.0);
               int frameCol = frame % 10;
               int frameRow = frame / 10;
               double breath = 1.0 + 0.05 * Math.sin(time * 0.07);
               Vec3 nose = origin.add(axis.scale(-1.0));
               EffectProbe.recordLocal("泪滴", nose);
               emitShell(consumer, matrix, camera, nose, axis, u, v, fade, breath, frameCol, frameRow);
               mc.renderBuffers().bufferSource().endBatch(renderType);
               EffectSpace.pop(poseStack);
            }
         }
      }
   }

   private static void emitShell(
      VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 nose, Vec3 axis, Vec3 u, Vec3 v, float fade, double breath, int frameCol, int frameRow
   ) {
      for (int step = 0; step < 30; step++) {
         double t0 = step / 30.0;
         double t1 = (step + 1) / 30.0;
         double r0 = profile(t0) * 2.6 * breath;
         double r1 = profile(t1) * 2.6 * breath;
         Vec3 c0 = nose.add(axis.scale(15.0 * t0));
         Vec3 c1 = nose.add(axis.scale(15.0 * t1));
         int a0 = alphaAt(t0, fade);
         int a1 = alphaAt(t1, fade);
         if (a0 > 2 || a1 > 2) {
            for (int i = 0; i < 18; i++) {
               double ang0 = (Math.PI * 2) * i / 18.0;
               double ang1 = (Math.PI * 2) * (i + 1) / 18.0;
               Vec3 d0 = u.scale(Math.cos(ang0)).add(v.scale(Math.sin(ang0)));
               Vec3 d1 = u.scale(Math.cos(ang1)).add(v.scale(Math.sin(ang1)));
               Vec3 p00 = c0.add(d0.scale(r0));
               Vec3 p01 = c0.add(d1.scale(r0));
               Vec3 p10 = c1.add(d0.scale(r1));
               Vec3 p11 = c1.add(d1.scale(r1));
               float u0 = atlasU(frameCol, (float)(i / 18.0 * 2.0));
               float u1 = atlasU(frameCol, (float)((i + 1) / 18.0 * 2.0));
               float v0 = atlasV(frameRow, (float)t0);
               float v1 = atlasV(frameRow, (float)t1);
               vertex(consumer, matrix, camera, p00, u0, v0, a0);
               vertex(consumer, matrix, camera, p01, u1, v0, a0);
               vertex(consumer, matrix, camera, p11, u1, v1, a1);
               vertex(consumer, matrix, camera, p10, u0, v1, a1);
            }
         }
      }
   }

   private static double profile(double t) {
      if (!(t <= 0.0) && !(t >= 1.0)) {
         double head = Math.sin(Math.PI * Math.pow(t, 0.72));
         double tail = Math.pow(1.0 - t, 0.45);
         return Math.max(0.0, head * tail);
      } else {
         return 0.0;
      }
   }

   private static int alphaAt(double t, float fade) {
      double body = Mth.clamp(Math.sin(Math.PI * Math.pow(t, 0.85)), 0.0, 1.0);
      double shape = 0.35 + 0.65 * body;
      return (int)(205.0 * shape * fade);
   }

   private static float atlasU(int frameCol, float wrapped) {
      float local = wrapped - (float)Math.floor(wrapped);
      return (frameCol + Mth.clamp(local, 0.002F, 0.998F)) / 10.0F;
   }

   private static float atlasV(int frameRow, float v) {
      return (frameRow + Mth.clamp(v, 0.002F, 0.998F)) / 6.0F;
   }

   private static void vertex(VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 pos, float u, float v, int alpha) {
      consumer.addVertex(matrix, (float)(pos.x - camera.x), (float)(pos.y - camera.y), (float)(pos.z - camera.z))
         .setColor(255, 255, 255, alpha)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 1.0F, 0.0F);
   }
}
