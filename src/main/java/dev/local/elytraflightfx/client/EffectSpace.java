package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class EffectSpace {
   private static final Vec3 UP = new Vec3(0.0, 0.0, 1.0);
   private static final Vec3 AXIS = new Vec3(0.0, 1.0, 0.0);
   private static final Vec3 RIGHT = new Vec3(1.0, 0.0, 0.0);
   private static final Quaternionf CURRENT = new Quaternionf();

   public static boolean active(LocalPlayer player) {
      return player != null && RealisticFlight.isRealisticFlying(player);
   }

   public static Vec3 up() {
      return UP;
   }

   public static Vec3 axis() {
      return AXIS;
   }

   public static Vec3 right() {
      return RIGHT;
   }

   public static Quaternionf rotation() {
      Quaternionf rotation = RealisticFlight.getRenderModelRotation();
      rotation.mul(new Quaternionf().rotationX((float)Math.toRadians(-90.0)));
      return rotation;
   }

   public static Vec3 toLocal(Quaternionf rotation, Vec3 world) {
      Vector3f v = new Vector3f((float)world.x, (float)world.y, (float)world.z);
      v.rotate(new Quaternionf(rotation).conjugate());
      return new Vec3(v.x, v.y, v.z);
   }

   public static Vec3 toWorld(Quaternionf rotation, Vec3 local) {
      Vector3f v = new Vector3f((float)local.x, (float)local.y, (float)local.z);
      v.rotate(new Quaternionf(rotation));
      return new Vec3(v.x, v.y, v.z);
   }

   public static boolean push(PoseStack poseStack, RenderLevelStageEvent event, LocalPlayer player) {
      poseStack.pushPose();
      if (!active(player)) {
         return false;
      } else {
         Vec3 camera = event.getCamera().getPosition();
         Vec3 position = player.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(false));
         poseStack.translate(position.x - camera.x, position.y - camera.y, position.z - camera.z);
         Quaternionf rotation = rotation();
         CURRENT.set(rotation);
         poseStack.mulPose(rotation);
         return true;
      }
   }

   public static void pop(PoseStack poseStack) {
      poseStack.popPose();
   }

   public static Matrix4f matrix(PoseStack poseStack) {
      return poseStack.last().pose();
   }

   public static Vec3 worldToLocal(Vec3 world) {
      Vector3f v = new Vector3f((float)world.x, (float)world.y, (float)world.z);
      v.rotate(new Quaternionf(CURRENT).conjugate());
      return new Vec3(v.x, v.y, v.z);
   }

   public static Vec3 cameraInLocal(RenderLevelStageEvent event, LocalPlayer player) {
      Vec3 delta = event.getCamera().getPosition().subtract(player.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(false)));
      return worldToLocal(delta);
   }

   public static Vec3 cameraOffset(boolean modelSpace, RenderLevelStageEvent event) {
      return modelSpace ? Vec3.ZERO : event.getCamera().getPosition();
   }

   private EffectSpace() {
   }
}
