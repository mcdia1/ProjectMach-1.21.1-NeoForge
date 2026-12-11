package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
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

public final class WingTrailRenderer {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/effect/trail.png");
   private static final int MAX_POINTS = 100;
   private static final double HEIGHT = 0.18;
   private static final double HALF_WIDTH = 0.14;
   private static final double MAX_LENGTH = 28.0;
   private static final double START_SKIP = 15.0;
   private static final double SUBDIVISION = 0.9;
   private static final Vec3[] POINTS = new Vec3[100];
   private static final Vec3[] SIDES = new Vec3[100];
   private static final Vec3[] UPS = new Vec3[100];
   private static int head;
   private static int count;

   public static void reset() {
      head = 0;
      count = 0;
      Arrays.fill(POINTS, null);
      Arrays.fill(SIDES, null);
      Arrays.fill(UPS, null);
   }

   public static void push(LocalPlayer player, int stage) {
      Vec3 motion = player.getDeltaMovement();
      Vec3 forward = EffectAnchor.axis(player, motion);
      if (forward.lengthSqr() < 1.0E-6) {
         forward = player.getLookAngle();
      }

      Vec3 bodyUp = EffectAnchor.up(player);
      Vec3 side = forward.cross(bodyUp);
      side = side.length() > 0.1 ? side.normalize() : EffectAnchor.right(player);
      Vec3 up = side.cross(forward).normalize();
      POINTS[head] = player.position().add(bodyUp.scale(0.18));
      SIDES[head] = side;
      UPS[head] = up;
      head = (head + 1) % 100;
      if (count < 100) {
         count++;
      }
   }

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_ENTITIES && count >= 3) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null && mc.player != null) {
            Vec3 motion = mc.player.getDeltaMovement();
            Vec3 forward = EffectAnchor.axis(mc.player, motion);
            if (forward.lengthSqr() < 1.0E-6) {
               forward = mc.player.getLookAngle();
            }

            Vec3 bodyUp = EffectAnchor.up(mc.player);
            Vec3 side = forward.cross(bodyUp);
            side = side.length() > 0.1 ? side.normalize() : EffectAnchor.right(mc.player);
            Vec3 up = side.cross(forward).normalize();
            Vec3 lead = mc.player.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(false)).add(bodyUp.scale(0.18));
            EffectProbe.recordWorld("机翼拖尾", lead, forward);
            Vec3 camera = event.getCamera().getPosition();
            PoseStack poseStack = event.getPoseStack();
            RenderType renderType = RenderType.entityTranslucentEmissive(TEXTURE, false);
            VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(renderType);
            Matrix4f matrix = poseStack.last().pose();
            this.drawRibbon(consumer, matrix, camera, lead, side, false);
            this.drawRibbon(consumer, matrix, camera, lead, up, true);
            mc.renderBuffers().bufferSource().endBatch(renderType);
         }
      }
   }

   private void drawRibbon(VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 lead, Vec3 leadAxis, boolean vertical) {
      int segments = count - 1;
      double travelled = 0.0;
      Vec3 prevPoint = lead;
      Vec3 prevAxis = leadAxis;
      float prevTaper = 1.0F;

      for (int i = segments - 1; i >= 0 && travelled < 43.0; i--) {
         int newerIdx = (head - 1 - (segments - 1 - i) + 400) % 100;
         int olderIdx = (newerIdx - 1 + 400) % 100;
         Vec3 pn = POINTS[newerIdx];
         Vec3 po = POINTS[olderIdx];
         Vec3 an = vertical ? UPS[newerIdx] : SIDES[newerIdx];
         Vec3 ao = vertical ? UPS[olderIdx] : SIDES[olderIdx];
         if (pn != null && po != null && an != null && ao != null) {
            double step = pn.distanceTo(po);
            int sub = (int)Math.max(1.0, Math.min(24.0, Math.ceil(step / 0.9)));
            Vec3 fromPoint = prevPoint;
            Vec3 fromAxis = prevAxis;
            float fromTaper = prevTaper;

            for (int s = 1; s <= sub; s++) {
               float f = (float)s / sub;
               Vec3 point = pn.lerp(po, f);
               Vec3 axis = an.lerp(ao, f).normalize();
               double local = travelled + step * f;
               float fade = (float)Math.min(1.0, Math.max(0.0, local - 15.0) / 28.0);
               int alpha = (int)(216.75F * (1.0F - fade * fade));
               float taper = 1.0F - 0.55F * fade;
               if (local > 15.0 && alpha > 3) {
                  emitQuad(consumer, matrix, camera, fromPoint, fromAxis, point, axis, alpha, fromTaper, taper);
               }

               fromPoint = point;
               fromAxis = axis;
               fromTaper = taper;
            }

            travelled += step;
            prevPoint = fromPoint;
            prevAxis = fromAxis;
            prevTaper = fromTaper;
         }
      }
   }

   private static void emitQuad(
      VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 pa, Vec3 sa, Vec3 pb, Vec3 sb, int alpha, float taperA, float taperB
   ) {
      double wa = 0.14 * taperA;
      double wb = 0.14 * taperB;
      double ax1 = pa.x + sa.x * wa;
      double ay1 = pa.y + sa.y * wa;
      double az1 = pa.z + sa.z * wa;
      double ax2 = pa.x - sa.x * wa;
      double ay2 = pa.y - sa.y * wa;
      double az2 = pa.z - sa.z * wa;
      double bx1 = pb.x + sb.x * wb;
      double by1 = pb.y + sb.y * wb;
      double bz1 = pb.z + sb.z * wb;
      double bx2 = pb.x - sb.x * wb;
      double by2 = pb.y - sb.y * wb;
      double bz2 = pb.z - sb.z * wb;
      consumer.addVertex(matrix, (float)(ax1 - camera.x), (float)(ay1 - camera.y), (float)(az1 - camera.z))
         .setColor(255, 255, 255, alpha)
         .setUv(0.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, (float)(ax2 - camera.x), (float)(ay2 - camera.y), (float)(az2 - camera.z))
         .setColor(255, 255, 255, alpha)
         .setUv(1.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, (float)(bx2 - camera.x), (float)(by2 - camera.y), (float)(bz2 - camera.z))
         .setColor(255, 255, 255, alpha)
         .setUv(1.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, (float)(bx1 - camera.x), (float)(by1 - camera.y), (float)(bz1 - camera.z))
         .setColor(255, 255, 255, alpha)
         .setUv(0.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 1.0F, 0.0F);
   }
}
