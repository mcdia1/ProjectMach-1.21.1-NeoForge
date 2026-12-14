package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.local.elytraflightfx.mixin.EntitySharedFlagInvoker;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class EffectEditMode {
   private static final double FAKE_SPEED = 1.6;
   private static boolean active;
   private static LocalPlayer editingPlayer;
   private static boolean enteredWithUnit;
   private static Vec3 anchor = Vec3.ZERO;
   private static Vec3 savedPos = Vec3.ZERO;
   private static Vec3 savedMotion = Vec3.ZERO;
   private static boolean savedNoGravity;
   private static CameraType savedCamera = CameraType.FIRST_PERSON;
   private static int savedMode;
   private static String effectId = "afterburner";

   public static boolean isActive() {
      return active;
   }

   public static boolean isEditing(String id) {
      return active && id != null && id.equals(effectId);
   }

   public static String effectId() {
      return effectId;
   }

   public static void setEffect(String id) {
      effectId = id;
   }

   public static void enter(String id) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null) {
         if (active) {
            exit();
         }

         active = true;
         editingPlayer = player;
         enteredWithUnit = ElytraPhysics.wearingUnit(player);
         effectId = id;
         savedPos = player.position();
         savedMotion = player.getDeltaMovement();
         savedNoGravity = player.isNoGravity();
         savedCamera = mc.options.getCameraType();
         savedMode = CameraController.getMode();
         anchor = savedPos.add(0.0, 2.2, 0.0);
         player.setNoGravity(true);
         player.fallDistance = 0.0F;
         ((EntitySharedFlagInvoker)player).projectmach$setSharedFlag(7, true);
         CameraController.setMode(1);
         CameraController.setEditOrbit(true, 0.0F, -12.0F);
         ContrailRenderer.reset();
         mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
      }
   }

   public static void exit() {
      if (active) {
         active = false;
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player != null && player == editingPlayer) {
            ((EntitySharedFlagInvoker)player).projectmach$setSharedFlag(7, false);
            player.setNoGravity(savedNoGravity);
            player.setDeltaMovement(savedMotion);
            player.setPos(savedPos.x, savedPos.y, savedPos.z);
            player.fallDistance = 0.0F;
         }

         editingPlayer = null;
         CameraController.setEditOrbit(false, 0.0F, 0.0F);
         CameraController.setMode(savedMode);
         if (mc.options != null) {
            mc.options.setCameraType(savedCamera);
         }
      }
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      if (active) {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player != null && player == editingPlayer && mc.level != null && (!enteredWithUnit || ElytraPhysics.wearingUnit(player))) {
            ((EntitySharedFlagInvoker)player).projectmach$setSharedFlag(7, true);
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            player.setDeltaMovement(0.0, 0.0, 1.6);
            player.setPos(anchor.x, anchor.y, anchor.z);
            if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
               mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
         } else {
            exit();
         }
      }
   }

   public static boolean hasRealVisual(String id) {
      return "afterburner".equals(id) || "thruster".equals(id);
   }

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (active && event.getStage() == Stage.AFTER_TRANSLUCENT_BLOCKS) {
         if (!hasRealVisual(effectId)) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player != null && mc.level != null) {
               Vec3 right = EffectAnchor.right(player);
               Vec3 up = EffectAnchor.up(player);
               Vec3 forward = EffectAnchor.axis(player, player.getDeltaMovement());
               Vec3 back = forward.scale(-1.0);
               float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
               Vec3 centre = switch (effectId) {
                  case "contrail" -> player.getPosition(partial).add(up.scale(0.45)).add(EffectOffsets.worldOffset(player, "contrail"));
                  case "orb" -> EffectAnchor.chargeAnchor(player, partial);
                  case "airflow" -> EffectAnchor.origin(player, partial, 0.35)
                     .add(forward.scale(1.2))
                     .add(EffectOffsets.worldOffset(player, "airflow"));
                  case "odmeteor" -> EffectAnchor.origin(player, partial, 0.35)
                     .add(forward.scale(1.2))
                     .add(EffectOffsets.worldOffset(player, "airflow"))
                     .add(EffectOffsets.worldOffset(player, "odmeteor"));
                  default -> player.getPosition(partial).add(up.scale(1.0)).add(EffectOffsets.worldOffset(player, effectId));
               };
               double size = EffectOffsets.scalable(effectId) ? Math.abs(EffectOffsets.component(effectId, 3)) : 1.0;
               double width = Math.max(0.1, size);
               double height = Math.max(0.1, size);
               double length = EffectOffsets.lengthAdjustable(effectId)
                  ? Math.max(0.1, size * Math.abs(EffectOffsets.component(effectId, 4)))
                  : Math.max(0.1, size);
               Vec3 hx = right.scale(width * 0.5);
               Vec3 hy = up.scale(height * 0.5);
               Vec3 hz = back.scale(length * 0.5);
               Vec3[] corners = new Vec3[]{
                  centre.add(hx).add(hy).add(hz),
                  centre.add(hx).add(hy).subtract(hz),
                  centre.add(hx).subtract(hy).add(hz),
                  centre.add(hx).subtract(hy).subtract(hz),
                  centre.subtract(hx).add(hy).add(hz),
                  centre.subtract(hx).add(hy).subtract(hz),
                  centre.subtract(hx).subtract(hy).add(hz),
                  centre.subtract(hx).subtract(hy).subtract(hz)
               };
               int[][] edges = new int[][]{{0, 1}, {0, 2}, {0, 4}, {1, 3}, {1, 5}, {2, 3}, {2, 6}, {3, 7}, {4, 5}, {4, 6}, {5, 7}, {6, 7}};
               Vec3 crossR0 = centre.subtract(hx.scale(1.35));
               Vec3 crossR1 = centre.add(hx.scale(1.35));
               Vec3 crossU0 = centre.subtract(hy.scale(1.35));
               Vec3 crossU1 = centre.add(hy.scale(1.35));
               Vec3 crossF0 = centre.subtract(hz.scale(1.35));
               Vec3 crossF1 = centre.add(hz.scale(1.35));
               Vec3 cam = event.getCamera().getPosition();
               PoseStack pose = event.getPoseStack();
               pose.pushPose();
               pose.translate(-cam.x, -cam.y, -cam.z);
               Matrix4f matrix = pose.last().pose();
               VertexConsumer buffer = mc.renderBuffers().bufferSource().getBuffer(RenderType.lines());
               float r = 0.25F;
               float g = 0.85F;
               float bl = 1.0F;
               Vector3f rightV = event.getCamera().rotation().transform(new Vector3f(1.0F, 0.0F, 0.0F));
               Vector3f upV = event.getCamera().rotation().transform(new Vector3f(0.0F, 1.0F, 0.0F));
               Vec3 camRight = new Vec3(rightV.x, rightV.y, rightV.z).normalize();
               Vec3 camUp = new Vec3(upV.x, upV.y, upV.z).normalize();
               double eps = Math.max(0.012, cam.distanceTo(centre) * 0.0035);

               for (int[] edge : edges) {
                  thickLine(buffer, matrix, corners[edge[0]], corners[edge[1]], camRight, camUp, eps, r, g, bl);
               }

               thickLine(buffer, matrix, crossR0, crossR1, camRight, camUp, eps, r, g, bl);
               thickLine(buffer, matrix, crossU0, crossU1, camRight, camUp, eps, r, g, bl);
               thickLine(buffer, matrix, crossF0, crossF1, camRight, camUp, eps, r, g, bl);
               mc.renderBuffers().bufferSource().endBatch(RenderType.lines());
               pose.popPose();
            }
         }
      }
   }

   private static void line(VertexConsumer consumer, Matrix4f matrix, Vec3 from, Vec3 to, float r, float g, float b) {
      consumer.addVertex(matrix, (float)from.x, (float)from.y, (float)from.z).setColor(r, g, b, 1.0F).setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, (float)to.x, (float)to.y, (float)to.z).setColor(r, g, b, 1.0F).setNormal(0.0F, 1.0F, 0.0F);
   }

   private static void thickLine(VertexConsumer consumer, Matrix4f matrix, Vec3 from, Vec3 to, Vec3 p1, Vec3 p2, double eps, float r, float g, float b) {
      for (int i = -1; i <= 1; i++) {
         for (int j = -1; j <= 1; j++) {
            Vec3 off = p1.scale(i * eps).add(p2.scale(j * eps));
            line(consumer, matrix, from.add(off), to.add(off), r, g, b);
         }
      }
   }
}
