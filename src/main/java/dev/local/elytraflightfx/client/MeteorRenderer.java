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

public final class MeteorRenderer {
   private static final ResourceLocation HEAD_TEXTURE = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/effect/flame_flipbook60.png");
   private static final ResourceLocation TAIL_TEXTURE = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/effect/meteor_tail.png");
   private static final int ATLAS_COLS = 10;
   private static final int ATLAS_ROWS = 6;
   private static final int FRAME_COUNT = 60;
   private static final double HEAD_SIZE = 3.4;
   private static final double TAIL_LENGTH = 26.0;
   private static final double TAIL_WIDTH_HEAD = 2.8;
   private static final double TAIL_WIDTH_END = 0.5;
   private static final double HEIGHT = 0.35;
   private static float fade;

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_ENTITIES) {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player != null && mc.level != null) {
            boolean wanted = Stage3Sequence.isBurning() && player.getDeltaMovement().length() > 1.0;
            fade = fade + ((wanted ? 1.0F : 0.0F) - fade) * 0.0042F;
            if (!(fade <= 0.01F)) {
               boolean modelSpace = EffectSpace.active(player);
               Vec3 motion = player.getDeltaMovement();
               Vec3 axis = modelSpace ? EffectSpace.axis() : EffectAnchor.axis(player, motion);
               Vec3 origin = modelSpace ? EffectSpace.up().scale(0.35) : EffectAnchor.origin(player, event.getPartialTick().getGameTimeDeltaPartialTick(false), 0.35);
               EffectProbe.recordLocal("流星", origin);
               PoseStack poseStack = event.getPoseStack();
               EffectSpace.push(poseStack, event, player);
               Matrix4f matrix = EffectSpace.matrix(poseStack);
               Vec3 camera = EffectSpace.cameraOffset(modelSpace, event);
               Vec3 toCamera = (modelSpace ? EffectSpace.cameraInLocal(event, player) : camera).subtract(origin);
               Vec3 widthAxis = axis.cross(toCamera);
               if (widthAxis.length() < 1.0E-4) {
                  widthAxis = axis.cross(modelSpace ? EffectSpace.up() : EffectAnchor.up(player));
               }

               widthAxis = widthAxis.normalize();
               double time = (float)mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
               int frame = (int)(time % 60.0);
               int frameCol = frame % 10;
               int frameRow = frame / 10;
               VertexConsumer tail = mc.renderBuffers().bufferSource().getBuffer(RenderType.entityTranslucentEmissive(TAIL_TEXTURE, false));
               emitTail(tail, matrix, camera, origin, axis, widthAxis, time, fade);
               mc.renderBuffers().bufferSource().endBatch(RenderType.entityTranslucentEmissive(TAIL_TEXTURE, false));
               VertexConsumer head = mc.renderBuffers().bufferSource().getBuffer(RenderType.entityTranslucentEmissive(HEAD_TEXTURE, false));
               emitHead(head, matrix, camera, origin, axis, widthAxis, frameCol, frameRow, fade);
               mc.renderBuffers().bufferSource().endBatch(RenderType.entityTranslucentEmissive(HEAD_TEXTURE, false));
               EffectSpace.pop(poseStack);
            }
         }
      }
   }

   private static void emitTail(VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 origin, Vec3 axis, Vec3 widthAxis, double time, float fade) {
      Vec3 end = origin.subtract(axis.scale(26.0));
      Vec3 startLeft = origin.subtract(widthAxis.scale(1.4));
      Vec3 startRight = origin.add(widthAxis.scale(1.4));
      Vec3 endLeft = end.subtract(widthAxis.scale(0.25));
      Vec3 endRight = end.add(widthAxis.scale(0.25));
      double scroll = time * 0.035 % 1.0;
      int alpha = (int)(230.0F * fade);
      if (alpha > 2) {
         quad(consumer, matrix, camera, startLeft, startRight, endRight, endLeft, 0.0F, 0.0F, 2.0F, 2.0F + (float)scroll, alpha);
      }
   }

   private static void emitHead(
      VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 origin, Vec3 axis, Vec3 widthAxis, int frameCol, int frameRow, float fade
   ) {
      Vec3 up = widthAxis.cross(axis).normalize();
      Vec3 centre = origin.add(axis.scale(0.5));
      double half = 1.7;
      Vec3 left = centre.subtract(widthAxis.scale(half)).subtract(up.scale(half));
      Vec3 right = centre.add(widthAxis.scale(half)).subtract(up.scale(half));
      Vec3 rightUp = centre.add(widthAxis.scale(half)).add(up.scale(half));
      Vec3 leftUp = centre.subtract(widthAxis.scale(half)).add(up.scale(half));
      float u0 = (frameCol + 0.002F) / 10.0F;
      float u1 = (frameCol + 0.998F) / 10.0F;
      float v0 = (frameRow + 0.002F) / 6.0F;
      float v1 = (frameRow + 0.998F) / 6.0F;
      int alpha = (int)(250.0F * fade);
      vertex(consumer, matrix, camera, left, u0, v0, alpha);
      vertex(consumer, matrix, camera, right, u1, v0, alpha);
      vertex(consumer, matrix, camera, rightUp, u1, v1, alpha);
      vertex(consumer, matrix, camera, leftUp, u0, v1, alpha);
   }

   private static void quad(
      VertexConsumer consumer,
      Matrix4f matrix,
      Vec3 camera,
      Vec3 topLeft,
      Vec3 topRight,
      Vec3 bottomRight,
      Vec3 bottomLeft,
      float u0,
      float v0,
      float u1,
      float v1,
      int alpha
   ) {
      vertex(consumer, matrix, camera, topLeft, u0, v0, alpha);
      vertex(consumer, matrix, camera, topRight, u1, v0, alpha);
      vertex(consumer, matrix, camera, bottomRight, u1, v1, alpha);
      vertex(consumer, matrix, camera, bottomLeft, u0, v1, alpha);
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
