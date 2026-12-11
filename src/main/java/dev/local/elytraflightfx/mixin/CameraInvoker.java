package dev.local.elytraflightfx.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({Camera.class})
public interface CameraInvoker {
   @Accessor(
      value = "rotation",
      remap = false
   )
   Quaternionf projectmach$rotation();

   @Accessor(
      value = "xRot",
      remap = false
   )
   void projectmach$setXRot(float var1);

   @Accessor(
      value = "yRot",
      remap = false
   )
   void projectmach$setYRot(float var1);

   @Invoker(
      value = "setPosition",
      remap = false
   )
   void projectmach$setPosition(Vec3 var1);

   @Invoker(
      value = "setRotation",
      remap = false
   )
   void projectmach$setRotation(float yaw, float pitch, float roll);
}
