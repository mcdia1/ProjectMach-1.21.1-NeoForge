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
import org.joml.Vector3f;

public final class MachConeBillboard {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/effect/vapor_cone.png");
   private static final float RISE = 0.14F;
   private static final float FALL = 0.055F;
   private static final double LENGTH = 9.0;
   private static final double WIDTH = 3.4;
   private static final double HEIGHT = 0.35;
   private static final double ALPHA = 0.42;
   private static float presence;

   public static void trigger() {
      presence = Math.max(presence, 0.35F);
   }

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_ENTITIES) {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player != null && mc.level != null && (mc.screen == null || EffectEditMode.isActive())) {
            boolean wanted = Stage3Sequence.isBurning();
            if (wanted) {
               presence = Math.min(1.0F, presence + 0.14F);
            } else {
               presence = Math.max(0.0F, presence - 0.055F);
            }

            if (!(presence <= 0.01F)) {
               boolean modelSpace = EffectSpace.active(player);
               Vec3 motion = player.getDeltaMovement();
               if (!(motion.length() < 1.0)) {
                  PoseStack poseStack = event.getPoseStack();
                  EffectSpace.push(poseStack, event, player);
                  Matrix4f matrix = EffectSpace.matrix(poseStack);
                  Vec3 camera = EffectSpace.cameraOffset(modelSpace, event);
                  Vector3f forward = new Vector3f(event.getCamera().rotation().transform(new Vector3f(0.0F, 0.0F, -1.0F)));
                  Vector3f camRight = new Vector3f(event.getCamera().rotation().transform(new Vector3f(1.0F, 0.0F, 0.0F)));
                  Vector3f camUp = new Vector3f(event.getCamera().rotation().transform(new Vector3f(0.0F, 1.0F, 0.0F)));
                  Vec3 fwd = new Vec3(forward.x, forward.y, forward.z).normalize();
                  Vec3 right = new Vec3(camRight.x, camRight.y, camRight.z).normalize();
                  Vec3 up = new Vec3(camUp.x, camUp.y, camUp.z).normalize();
                  if (modelSpace) {
                     right = EffectSpace.worldToLocal(right);
                     up = EffectSpace.worldToLocal(up);
                  }

                  Vec3 travel = modelSpace ? EffectSpace.axis() : EffectAnchor.axis(player, motion);
                  double sx = travel.dot(right);
                  double sy = travel.dot(up);
                  double angle = Math.atan2(sy, sx);
                  Vec3 rotatedRight = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                  Vec3 rotatedUp = right.scale(-Math.sin(angle)).add(up.scale(Math.cos(angle)));
                  Vec3 centre = modelSpace ? EffectSpace.up().scale(0.35) : EffectAnchor.origin(player, event.getPartialTick().getGameTimeDeltaPartialTick(false), 0.35);
                  EffectProbe.recordLocal("马赫锥", centre);
                  RenderType renderType = RenderType.entityTranslucentEmissive(TEXTURE, false);
                  VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(renderType);
                  int alpha = (int)(107.1 * presence * 0.42 * 1.6F);
                  alpha = Math.min(255, alpha);
                  if (alpha > 2) {
                     emitQuad(consumer, matrix, camera, centre, rotatedRight, rotatedUp, alpha);
                  }

                  mc.renderBuffers().bufferSource().endBatch(renderType);
                  EffectSpace.pop(poseStack);
               }
            }
         }
      }
   }

   private static void emitQuad(VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 centre, Vec3 right, Vec3 up, int alpha) {
      double halfLength = 4.5;
      double halfWidth = 1.7;
      Vec3 left = centre.subtract(right.scale(halfLength)).subtract(up.scale(halfWidth));
      Vec3 rightP = centre.add(right.scale(halfLength)).subtract(up.scale(halfWidth));
      Vec3 rightUp = centre.add(right.scale(halfLength)).add(up.scale(halfWidth));
      Vec3 leftUp = centre.subtract(right.scale(halfLength)).add(up.scale(halfWidth));
      vertex(consumer, matrix, camera, left, 0.0F, 1.0F, alpha);
      vertex(consumer, matrix, camera, rightP, 1.0F, 1.0F, alpha);
      vertex(consumer, matrix, camera, rightUp, 1.0F, 0.0F, alpha);
      vertex(consumer, matrix, camera, leftUp, 0.0F, 0.0F, alpha);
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
