package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Locale;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

public final class ModelShakeProbe {
   private static long lastStamp = Long.MIN_VALUE;
   private static boolean capturing;
   private static int vertexCounter;
   private static double sumX;
   private static double sumY;
   private static double sumZ;
   private static double sumX2;
   private static double sumY2;
   private static double sumZ2;

   public static boolean beginFrame(long stamp) {
      if (stamp == lastStamp) {
         capturing = false;
         return false;
      } else {
         lastStamp = stamp;
         capturing = true;
         vertexCounter = 0;
         sumX = 0.0;
         sumY = 0.0;
         sumZ = 0.0;
         sumX2 = 0.0;
         sumY2 = 0.0;
         sumZ2 = 0.0;
         return true;
      }
   }

   public static MultiBufferSource wrap(MultiBufferSource delegate) {
      return (MultiBufferSource)(capturing ? new ModelShakeProbe.Wrapper(delegate) : delegate);
   }

   public static void finishFrame(LocalPlayer player, double rootX, double rootY, double rootZ) {
      if (capturing) {
         capturing = false;
         int count = vertexCounter;
         if (count >= 200 && player != null && player.isFallFlying()) {
            double scale = 1.0 / count;
            double cx = sumX * scale;
            double cy = sumY * scale;
            double cz = sumZ * scale;
            double meanSquare = (sumX2 + sumY2 + sumZ2) * scale;
            double spread = Math.sqrt(Math.max(0.0, meanSquare - (cx * cx + cy * cy + cz * cz)));
            double swayX = cx - rootX;
            double swayY = cy - rootY;
            double swayZ = cz - rootZ;
            MachProbe.event(
               "model_curve",
               String.format(
                  Locale.ROOT,
                  "speed=%.3f stage=%d yaw=%.2f pitch=%.2f n=%d sway=%.3f,%.3f,%.3f spread=%.3f",
                  player.getDeltaMovement().length(),
                  DabrBoost.getStage(),
                  player.getYRot(),
                  player.getXRot(),
                  count,
                  swayX,
                  swayY,
                  swayZ,
                  spread
               )
            );
         }
      }
   }

   private ModelShakeProbe() {
   }

   private static final class Sink implements VertexConsumer {
      private final VertexConsumer inner;

      Sink(VertexConsumer inner) {
         this.inner = inner;
      }

      public VertexConsumer addVertex(float x, float y, float z) {
         ModelShakeProbe.vertexCounter++;
         ModelShakeProbe.sumX += x;
         ModelShakeProbe.sumY += y;
         ModelShakeProbe.sumZ += z;
         ModelShakeProbe.sumX2 += x * x;
         ModelShakeProbe.sumY2 += y * y;
         ModelShakeProbe.sumZ2 += z * z;
         return this.inner.addVertex(x, y, z);
      }

      public VertexConsumer setColor(int r, int g, int b, int a) {
         return this.inner.setColor(r, g, b, a);
      }

      public VertexConsumer setUv(float u, float v) {
         return this.inner.setUv(u, v);
      }

      public VertexConsumer setUv1(int u, int v) {
         return this.inner.setUv1(u, v);
      }

      public VertexConsumer setUv2(int u, int v) {
         return this.inner.setUv2(u, v);
      }

      public VertexConsumer setNormal(float x, float y, float z) {
         return this.inner.setNormal(x, y, z);
      }



   }

   private static final class Wrapper implements MultiBufferSource {
      private final MultiBufferSource delegate;

      Wrapper(MultiBufferSource delegate) {
         this.delegate = delegate;
      }

      public VertexConsumer getBuffer(RenderType type) {
         return new ModelShakeProbe.Sink(this.delegate.getBuffer(type));
      }
   }
}
