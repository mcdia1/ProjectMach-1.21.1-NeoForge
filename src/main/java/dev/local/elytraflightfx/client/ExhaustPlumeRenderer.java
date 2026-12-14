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

public final class ExhaustPlumeRenderer {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/effect/plume.png");
   private static final double LENGTH_STAGE1 = 6.0;
   private static final double LENGTH_STAGE2 = 9.5;
   private static final double RADIUS_STAGE1 = 0.3;
   private static final double RADIUS_STAGE2 = 0.42;
   private static final double HEIGHT = 0.3;

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_ENTITIES) {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player != null && mc.level != null && DabrBoost.isActive() && !FlightModelPass.hideDriveVisuals(player)) {
            Vec3 motion = player.getDeltaMovement();
            double speed = motion.length();
            if (!(speed < 0.15)) {
               int stage = DabrBoost.getStage();
               boolean stage2 = stage >= 2;
               double length = stage2 ? 9.5 : 6.0;
               double radius = stage2 ? 0.42 : 0.3;
               boolean modelSpace = EffectSpace.active(player);
               Vec3 axis = modelSpace ? EffectSpace.axis() : motion.normalize();
               Vec3 up = modelSpace ? EffectSpace.up() : new Vec3(0.0, 1.0, 0.0);
               Vec3 origin = modelSpace ? up.scale(0.3) : player.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(false)).add(0.0, 0.3, 0.0);
               Vec3 start = origin.subtract(axis.scale(0.35));
               EffectProbe.recordLocal("尾焰", start);
               Vec3 u = axis.cross(up);
               if (u.length() < 0.1) {
                  u = axis.cross(modelSpace ? EffectSpace.right() : new Vec3(1.0, 0.0, 0.0));
               }

               u = u.normalize();
               Vec3 v = axis.cross(u).normalize();
               PoseStack poseStack = event.getPoseStack();
               EffectSpace.push(poseStack, event, player);
               Matrix4f matrix = EffectSpace.matrix(poseStack);
               Vec3 camera = EffectSpace.cameraOffset(modelSpace, event);
               RenderType renderType = RenderType.entityTranslucentEmissive(TEXTURE, false);
               VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(renderType);

               for (int i = 0; i < 3; i++) {
                  double angle = (Math.PI / 3) * i;
                  Vec3 lateral = u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle)));
                  emitPlane(consumer, matrix, camera, start, axis, lateral, length, radius);
               }

               mc.renderBuffers().bufferSource().endBatch(renderType);
               EffectSpace.pop(poseStack);
            }
         }
      }
   }

   private static void emitPlane(VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 start, Vec3 axis, Vec3 lateral, double length, double radius) {
      Vec3 end = start.add(axis.scale(length));
      Vec3 s1 = start.add(lateral.scale(radius));
      Vec3 s2 = start.subtract(lateral.scale(radius));
      quad(consumer, matrix, camera, s1, s2, end, end, 0.0F, 1.0F, 0.0F, 1.0F);
   }

   private static void quad(VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 s1, Vec3 s2, Vec3 e1, Vec3 e2, float u, float v0, float u1, float v1) {
      vertex(consumer, matrix, camera, s1, u, 1.0F - v0);
      vertex(consumer, matrix, camera, s2, u1, 1.0F - v0);
      vertex(consumer, matrix, camera, e2, u1, 1.0F - v1);
      vertex(consumer, matrix, camera, e1, u, 1.0F - v1);
   }

   private static void vertex(VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 pos, float u, float v) {
      consumer.addVertex(matrix, (float)(pos.x - camera.x), (float)(pos.y - camera.y), (float)(pos.z - camera.z))
         .setColor(255, 255, 255, 235)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 1.0F, 0.0F);
   }
}
