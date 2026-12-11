package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.ShoulderAim;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Projectile.class})
public class ProjectileAimMixin {
   @Inject(
      method = {"shootFromRotation"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void projectmach$shoulderShot(Entity shooter, float xRot, float yRot, float zRot, float velocity, float inaccuracy, CallbackInfo ci) {
      Vec3 aim = ShoulderAim.takeShotDirection(shooter);
      if (aim != null) {
         ShoulderAim.clearShotDirection();
         float pitch = (float)(-Math.toDegrees(Math.asin(Math.max(-1.0, Math.min(1.0, aim.y)))));
         float yaw = (float)Math.toDegrees(Math.atan2(-aim.x, aim.z));
         float dx = (float)(-Math.sin(Math.toRadians(yaw))) * (float)Math.cos(Math.toRadians(pitch));
         float dy = (float)(-Math.sin(Math.toRadians(pitch + zRot)));
         float dz = (float)Math.cos(Math.toRadians(yaw)) * (float)Math.cos(Math.toRadians(pitch));
         ((Projectile)(Object)this).shoot(dx, dy, dz, velocity, inaccuracy);
         ci.cancel();
      }
   }
}
