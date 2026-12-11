package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Random;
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

public final class FlameCloudRenderer {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/effect/flame_flipbook60.png");
   private static final int ATLAS_COLS = 10;
   private static final int ATLAS_ROWS = 6;
   private static final int FRAME_COUNT = 60;
   private static final int SPRITE_COUNT = 44;
   private static final double LENGTH = 14.0;
   private static final double MAX_RADIUS = 2.4;
   private static final double NOSE_OFFSET = 0.9;
   private static final double HEIGHT = 0.35;
   private static final double NOSE_BLUNT = 0.35;
   private static final float FADE_IN_STEP = 0.0055F;
   private static final float FADE_OUT_STEP = 0.02F;
   private static final double AXIS_SMOOTHING = 0.09;
   private static float fade;
   private static Vec3 smoothAxis;
   private static final double[] AXIAL = new double[44];
   private static final double[] ANGLE = new double[44];
   private static final double[] RADIAL = new double[44];
   private static final double[] SIZE = new double[44];
   private static final double[] PHASE = new double[44];
   private static final double[] SPIN = new double[44];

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
               Vec3 nose = origin.add(axis.scale(-0.9));
               EffectProbe.recordLocal("火焰云", nose);
               Vec3 side = axis.cross(modelSpace ? EffectSpace.up() : EffectAnchor.up(player));
               if (side.length() < 0.1) {
                  side = axis.cross(modelSpace ? EffectSpace.right() : EffectAnchor.right(player));
               }

               side = side.normalize();
               Vec3 upLocal = axis.cross(side).normalize();
               PoseStack poseStack = event.getPoseStack();
               EffectSpace.push(poseStack, event, player);
               Matrix4f matrix = EffectSpace.matrix(poseStack);
               Vec3 camera = EffectSpace.cameraOffset(modelSpace, event);
               Vector3f cameraRight = event.getCamera().rotation().transform(new Vector3f(1.0F, 0.0F, 0.0F));
               Vector3f cameraUp = event.getCamera().rotation().transform(new Vector3f(0.0F, 1.0F, 0.0F));
               Vec3 right = new Vec3(cameraRight.x, cameraRight.y, cameraRight.z).normalize();
               Vec3 up = new Vec3(cameraUp.x, cameraUp.y, cameraUp.z).normalize();
               if (modelSpace) {
                  right = EffectSpace.worldToLocal(right);
                  up = EffectSpace.worldToLocal(up);
               }

               RenderType renderType = RenderType.entityTranslucentEmissive(TEXTURE, false);
               VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(renderType);
               double time = (float)mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);

               for (int i = 0; i < 44; i++) {
                  double t = AXIAL[i];
                  double radius = profile(t) * 2.4 * RADIAL[i];
                  double phase = ANGLE[i] + time * 0.004 * SPIN[i] * 10.0;
                  Vec3 centre = nose.add(axis.scale(14.0 * t))
                     .add(side.scale(Math.cos(phase) * radius))
                     .add(upLocal.scale(Math.sin(phase) * radius));
                  double flicker = 0.62 + 0.38 * Math.sin(time * 0.11 + PHASE[i]);
                  double bodyFade = Math.pow(1.0 - t, 1.1);
                  int alpha = (int)(118.0 * flicker * bodyFade * fade);
                  if (alpha > 3) {
                     int frame = (int)((time * 0.7 + PHASE[i] * 9.0) % 60.0);
                     int frameCol = frame % 10;
                     int frameRow = frame / 10;
                     double half = SIZE[i] * 0.5 * (0.85 + 0.3 * flicker);
                     emitSprite(consumer, matrix, camera, centre, right, up, half, frameCol, frameRow, alpha);
                  }
               }

               mc.renderBuffers().bufferSource().endBatch(renderType);
               EffectSpace.pop(poseStack);
            }
         }
      }
   }

   private static double profile(double t) {
      if (t <= 0.0) {
         return 0.35;
      } else if (t >= 1.0) {
         return 0.0;
      } else {
         double head = 0.35 + 0.65 * Math.sin(Math.PI * Math.pow(t, 0.55));
         double tail = Math.pow(1.0 - t, 0.42);
         return Math.max(0.0, head * tail);
      }
   }

   private static void emitSprite(
      VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 centre, Vec3 right, Vec3 up, double half, int frameCol, int frameRow, int alpha
   ) {
      Vec3 left = centre.subtract(right.scale(half)).subtract(up.scale(half));
      Vec3 rightP = centre.add(right.scale(half)).subtract(up.scale(half));
      Vec3 rightUp = centre.add(right.scale(half)).add(up.scale(half));
      Vec3 leftUp = centre.subtract(right.scale(half)).add(up.scale(half));
      float u0 = (frameCol + 0.004F) / 10.0F;
      float u1 = (frameCol + 0.996F) / 10.0F;
      float v0 = (frameRow + 0.004F) / 6.0F;
      float v1 = (frameRow + 0.996F) / 6.0F;
      vertex(consumer, matrix, camera, left, u0, v0, alpha);
      vertex(consumer, matrix, camera, rightP, u1, v0, alpha);
      vertex(consumer, matrix, camera, rightUp, u1, v1, alpha);
      vertex(consumer, matrix, camera, leftUp, u0, v1, alpha);
   }

   private static void vertex(VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 pos, float u, float v, int alpha) {
      consumer.addVertex(matrix, (float)(pos.x - camera.x), (float)(pos.y - camera.y), (float)(pos.z - camera.z))
         .setColor(255, 255, 255, alpha)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   static {
      Random random = new Random(20261125L);

      for (int i = 0; i < 44; i++) {
         AXIAL[i] = Math.pow(random.nextDouble(), 1.35);
         ANGLE[i] = random.nextDouble() * Math.PI * 2.0;
         RADIAL[i] = Math.sqrt(random.nextDouble());
         SIZE[i] = 1.3 + random.nextDouble() * 2.3;
         PHASE[i] = random.nextDouble() * Math.PI * 2.0;
         SPIN[i] = (random.nextDouble() - 0.5) * 0.9;
      }
   }
}
