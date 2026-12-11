package dev.local.elytraflightfx.client;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.slf4j.LoggerFactory;

public final class ShoulderAim {
   private static final long FRESH_NANOS = 1000000000L;
   private static final double CAMERA_REACH = 128.0;
   private static final double CAMERA_ENTITY_REACH = 64.0;
   private static volatile Vec3 shotDirection;
   private static volatile UUID shotPlayer;
   private static volatile long shotNanos;
   private static boolean aimUsedLogged;

   public static boolean inShoulder(Minecraft mc) {
      return mc != null && mc.player != null && CameraController.getMode() == 1 && !CameraController.isOrbitActive() && !mc.options.getCameraType().isFirstPerson();
   }

   public static void tick(LocalPlayer player) {
      Minecraft mc = Minecraft.getInstance();
      if (player == null || !inShoulder(mc)) {
         shotDirection = null;
      } else if (player.isUsingItem() && player.getUseItem().getItem() instanceof BowItem) {
         Vec3 direction = aimDirection(mc, player);
         if (direction != null) {
            shotDirection = direction;
            shotPlayer = player.getUUID();
            shotNanos = System.nanoTime();
         }
      }
   }

   private static Vec3 aimDirection(Minecraft mc, LocalPlayer player) {
      if (mc.level == null) {
         return null;
      } else {
         Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();
         Vector3f look = mc.gameRenderer.getMainCamera().getLookVector();
         Vec3 forward = new Vec3(look.x, look.y, look.z);
         if (forward.lengthSqr() < 1.0E-6) {
            return null;
         } else {
            forward = forward.normalize();
            Vec3 far = cameraPos.add(forward.scale(128.0));
            Vec3 target = null;
            BlockHitResult blockHit = mc.level.clip(new ClipContext(cameraPos, far, Block.OUTLINE, Fluid.NONE, player));
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
               mc.level,
               player,
               cameraPos,
               cameraPos.add(forward.scale(64.0)),
               player.getBoundingBox().expandTowards(forward.scale(64.0)).inflate(1.0),
               e -> e != player && !e.isSpectator() && e.isPickable()
            );
            if (entityHit != null && blockHit != null) {
               target = entityHit.getLocation().distanceToSqr(cameraPos) <= blockHit.getLocation().distanceToSqr(cameraPos) ? entityHit.getLocation() : blockHit.getLocation();
            } else if (entityHit != null) {
               target = entityHit.getLocation();
            } else if (blockHit != null) {
               target = blockHit.getLocation();
            } else {
               target = far;
            }

            Vec3 eye = player.getEyePosition(1.0F);
            Vec3 aim = target.subtract(eye);
            return aim.lengthSqr() < 1.0E-6 ? null : aim.normalize();
         }
      }
   }

   public static Vec3 takeShotDirection(Entity shooter) {
      Vec3 direction = shotDirection;
      if (direction != null && shooter != null && shotPlayer != null) {
         if (shotPlayer.equals(shooter.getUUID()) && System.nanoTime() - shotNanos <= 1000000000L) {
            if (!aimUsedLogged) {
               aimUsedLogged = true;
               LoggerFactory.getLogger("ProjectMach").info("[projectmach] shoulder aim: arrow fired at the camera crosshair");
            }

            return direction;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public static void clearShotDirection() {
      shotDirection = null;
   }

   public static void pickFromCamera(Minecraft mc, float partialTicks) {
      LocalPlayer player = mc.player;
      if (player != null && mc.level != null && mc.gameMode != null && inShoulder(mc)) {
         Vec3 start = mc.gameRenderer.getMainCamera().getPosition();
         Vector3f look = mc.gameRenderer.getMainCamera().getLookVector();
         Vec3 direction = new Vec3(look.x, look.y, look.z);
         if (!(direction.lengthSqr() < 1.0E-6)) {
            direction = direction.normalize();
            Vec3 eye = player.getEyePosition(partialTicks);
            double offset = start.distanceTo(eye);
            double blockReach = Math.max(4.5, (double)player.blockInteractionRange()) + offset;
            double entityReach = Math.max(3.0, player.entityInteractionRange()) + offset;
            BlockHitResult blockHit = mc.level
               .clip(new ClipContext(start, start.add(direction.scale(blockReach)), Block.OUTLINE, Fluid.NONE, player));
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
               mc.level,
               player,
               start,
               start.add(direction.scale(entityReach)),
               player.getBoundingBox().expandTowards(direction.scale(entityReach)).inflate(1.0),
               e -> e != player && !e.isSpectator() && e.isPickable()
            );
            HitResult result = blockHit;
            mc.crosshairPickEntity = null;
            if (entityHit != null && (blockHit == null || entityHit.getLocation().distanceToSqr(start) < blockHit.getLocation().distanceToSqr(start))) {
               result = entityHit;
               mc.crosshairPickEntity = entityHit.getEntity();
            }

            if (result != null) {
               mc.hitResult = result;
            }
         }
      }
   }

   private ShoulderAim() {
   }
}
