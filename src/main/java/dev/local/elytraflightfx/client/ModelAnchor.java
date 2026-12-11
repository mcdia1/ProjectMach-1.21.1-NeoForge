package dev.local.elytraflightfx.client;

import org.joml.Matrix4f;

public final class ModelAnchor {
   private static final Matrix4f MATRIX = new Matrix4f();
   private static long capturedNanos;
   private static boolean captured;
   private static final long FRESH_NANOS = 150000000L;

   public static void capture(Matrix4f cameraSpaceModelMatrix) {
      if (cameraSpaceModelMatrix != null) {
         MATRIX.set(cameraSpaceModelMatrix);
         capturedNanos = System.nanoTime();
         captured = true;
      }
   }

   static void clear() {
      captured = false;
   }

   public static boolean fresh() {
      return captured && System.nanoTime() - capturedNanos < 150000000L;
   }

   public static Matrix4f matrix() {
      return MATRIX;
   }

   private ModelAnchor() {
   }
}
