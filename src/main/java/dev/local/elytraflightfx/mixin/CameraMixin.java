package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.CameraController;
import dev.local.elytraflightfx.client.MachProbe;
import dev.local.elytraflightfx.client.RealisticFlight;
import java.util.Locale;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Camera.class})
public abstract class CameraMixin {
   private static long lastPoleProbeNanos;

   @Inject(
      method = {"setup"},
      at = {@At("TAIL")}
   )
   private void projectmach$overrideCamera(BlockGetter level, Entity entity, boolean detached, boolean thirdPerson, float partialTicks, CallbackInfo ci) {
      CameraInvoker invoker = (CameraInvoker)this;
      Camera camera = (Camera)(Object)this;
      double[] transform = CameraController.computeCamera(camera, entity, partialTicks);
      if (transform != null) {
         invoker.projectmach$setPosition(new Vec3(transform[0], transform[1], transform[2]));
         invoker.projectmach$setRotation((float)transform[3], (float)transform[4], camera.getRoll());
      }

      LocalPlayer player = Minecraft.getInstance().player;
      if (player != null) {
         boolean realistic = RealisticFlight.isRealisticFlying(player);
         float pole = realistic ? (float)Math.min(1.0, Math.abs(RealisticFlight.getAircraftForward().y)) : 0.0F;
         if (player.isFallFlying() && System.nanoTime() - lastPoleProbeNanos > 100000000L) {
            float poleNow = realistic ? pole : (float)Math.abs(Math.sin(Math.toRadians(player.getXRot())));
            if (poleNow > 0.9F) {
               lastPoleProbeNanos = System.nanoTime();
               MachProbe.event(
                  "camera_pole",
                  String.format(
                     Locale.ROOT,
                     "realistic=%s fy=%.3f mode=%d camType=%s xRot=%.1f yRot=%.1f viewYaw=%.1f viewPitch=%.1f viewRoll=%.1f",
                     realistic,
                     poleNow,
                     CameraController.getMode(),
                     Minecraft.getInstance().options.getCameraType(),
                     player.getXRot(),
                     player.getYRot(),
                     RealisticFlight.probeYaw(),
                     RealisticFlight.probePitch(),
                     RealisticFlight.probeRoll()
                  )
               );
            }
         }
      }
   }
}
