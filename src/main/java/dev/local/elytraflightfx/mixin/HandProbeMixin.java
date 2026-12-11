package dev.local.elytraflightfx.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.local.elytraflightfx.client.MachProbe;
import dev.local.elytraflightfx.client.RealisticFlight;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ItemInHandRenderer.class})
public class HandProbeMixin {
   private static Matrix4f projectmach$lastHandMatrix;
   private static long projectmach$lastStateNanos;

   @Inject(
      method = {"renderHandsWithItems"},
      remap = false,
      at = {@At("HEAD")}
   )
   private void projectmach$probeHand(float partialTicks, PoseStack poseStack, BufferSource bufferSource, LocalPlayer player, int light, CallbackInfo ci) {
      if (!RealisticFlight.isRealisticFlying(player)) {
         projectmach$lastHandMatrix = null;
         projectmach$lastStateNanos = 0L;
      } else {
         long nowNanos = System.nanoTime();
         if (projectmach$lastStateNanos == 0L || nowNanos - projectmach$lastStateNanos >= 200000000L) {
            projectmach$lastStateNanos = nowNanos;
            Matrix4f matrix = new Matrix4f(poseStack.last().pose());
            float deltaDeg = 0.0F;
            float step = 0.0F;
            if (projectmach$lastHandMatrix != null) {
               Quaternionf relative = new Quaternionf(rotationOf(projectmach$lastHandMatrix)).conjugate().mul(rotationOf(matrix)).normalize();
               deltaDeg = (float)Math.toDegrees(2.0 * Math.acos(Math.min(1.0F, Math.abs(relative.w))));
               step = (float)Math.sqrt(
                  (matrix.m30() - projectmach$lastHandMatrix.m30()) * (matrix.m30() - projectmach$lastHandMatrix.m30())
                     + (matrix.m31() - projectmach$lastHandMatrix.m31()) * (matrix.m31() - projectmach$lastHandMatrix.m31())
                     + (matrix.m32() - projectmach$lastHandMatrix.m32()) * (matrix.m32() - projectmach$lastHandMatrix.m32())
               );
            }

            MachProbe.event(
               "hand_state",
               "roll="
                  + String.format("%.1f", RealisticFlight.getRenderRoll())
                  + " delta="
                  + String.format("%.1f", deltaDeg)
                  + " step="
                  + String.format("%.2f", step)
                  + " swing="
                  + String.format("%.2f", player.getAttackAnim(partialTicks))
            );
            projectmach$lastHandMatrix = matrix;
         }
      }
   }

   private static Quaternionf rotationOf(Matrix4f matrix) {
      Matrix4f copy = new Matrix4f(matrix);
      copy.m30(0.0F).m31(0.0F).m32(0.0F);
      return copy.getUnnormalizedRotation(new Quaternionf());
   }
}
