package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;

public final class ShockConeRenderer {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/effect/shock_cone.png");
   private static final int RING_SEGMENTS = 16;
   private static final double APEX_RADIUS = 1.0;
   private static final double BACK_RADIUS = 7.0;
   private static final double LENGTH = 40.0;
   private static final double TIP_OFFSET = 0.2;
   private static final double[][] DIAMONDS = new double[][]{{7.0, 2.6}, {17.0, 3.6}, {28.0, 4.6}};

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_ENTITIES) {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player != null && mc.level != null && Stage3Sequence.isBurning()) {
            Vec3 motion = player.getDeltaMovement();
            double speed = motion.length();
            if (!(speed < 1.0)) {
               boolean modelSpace = EffectSpace.active(player);
               Vec3 axis = modelSpace ? EffectSpace.axis() : EffectAnchor.axis(player, motion);
               Vec3 origin = modelSpace ? EffectSpace.up().scale(0.35) : EffectAnchor.origin(player, event.getPartialTick().getGameTimeDeltaPartialTick(false), 0.35);
               EffectProbe.recordLocal("激波锥", origin);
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
               float ease = Math.min(1.0F, Math.max(0.0F, Stage3Sequence.burnTicks() / 20.0F));
               int alpha = (int)(52.0F * ease);
               if (alpha > 2) {
                  Vec3 tip = origin.add(axis.scale(0.2));
                  emitCone(consumer, matrix, camera, tip, axis, u, v, alpha);
               }

               for (int i = 0; i < DIAMONDS.length; i++) {
                  double distance = DIAMONDS[i][0];
                  double radius = DIAMONDS[i][1];
                  int ringAlpha = (int)(alpha * (0.85 - i * 0.18));
                  if (ringAlpha > 2) {
                     Vec3 centre = origin.add(axis.scale(distance));
                     emitRing(consumer, matrix, camera, centre, u, v, radius, ringAlpha);
                  }
               }

               mc.renderBuffers().bufferSource().endBatch(renderType);
               EffectSpace.pop(poseStack);
            }
         }
      }
   }

   private static void emitCone(VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 tip, Vec3 axis, Vec3 u, Vec3 v, int alpha) {
      Vec3 backCentre = tip.add(axis.scale(40.0));

      for (int i = 0; i < 16; i++) {
         double a0 = (Math.PI * 2) * i / 16.0;
         double a1 = (Math.PI * 2) * (i + 1) / 16.0;
         Vec3 d0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
         Vec3 d1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
         Vec3 tip0 = tip.add(d0.scale(1.0));
         Vec3 tip1 = tip.add(d1.scale(1.0));
         Vec3 back0 = backCentre.add(d0.scale(7.0));
         Vec3 back1 = backCentre.add(d1.scale(7.0));
         vertex(consumer, matrix, camera, tip0, 0.0F, 0.0F, alpha);
         vertex(consumer, matrix, camera, tip1, 1.0F, 0.0F, alpha);
         vertex(consumer, matrix, camera, back1, 1.0F, 1.0F, alpha);
         vertex(consumer, matrix, camera, back0, 0.0F, 1.0F, alpha);
      }
   }

   private static void emitRing(VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 centre, Vec3 u, Vec3 v, double radius, int alpha) {
      double inner = radius * 0.72;

      for (int i = 0; i < 16; i++) {
         double a0 = (Math.PI * 2) * i / 16.0;
         double a1 = (Math.PI * 2) * (i + 1) / 16.0;
         Vec3 d0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
         Vec3 d1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
         Vec3 in0 = centre.add(d0.scale(inner));
         Vec3 in1 = centre.add(d1.scale(inner));
         Vec3 out0 = centre.add(d0.scale(radius));
         Vec3 out1 = centre.add(d1.scale(radius));
         vertex(consumer, matrix, camera, in0, 0.5F, 0.0F, alpha);
         vertex(consumer, matrix, camera, in1, 0.5F, 0.0F, alpha);
         vertex(consumer, matrix, camera, out1, 1.0F, 1.0F, alpha);
         vertex(consumer, matrix, camera, out0, 0.0F, 1.0F, alpha);
      }
   }

   private static void vertex(VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 pos, float u, float v, int alpha) {
      consumer.addVertex(matrix, (float)(pos.x - camera.x), (float)(pos.y - camera.y), (float)(pos.z - camera.z))
         .setColor(255, 246, 236, alpha)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 1.0F, 0.0F);
   }
}
