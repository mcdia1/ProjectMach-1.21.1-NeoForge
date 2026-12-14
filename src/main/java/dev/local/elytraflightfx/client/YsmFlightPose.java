package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;

/** These choices only affect YSM's animation predicates, never the entity's actual pose. */
public enum YsmFlightPose {
   UNMANAGED, HOVER, GLIDE, MUTED;

   public static YsmFlightPose select(Player player) {
      if (player == null || !player.isAlive() || player.isSpectator()) return UNMANAGED;
      if (player instanceof LocalPlayer local) {
         if (!ElytraPhysics.wearingUnit(local)) return UNMANAGED;
         if (local.isFallFlying()) return glide();
         return ElytraPhysics.isHovering(local) ? HOVER : UNMANAGED;
      }
      if (!ContrailRenderer.isRemoteUnitWorn(player)) return UNMANAGED;
      if (ContrailRenderer.isRemoteGliding(player)) return glide();
      return ContrailRenderer.isRemoteHovering(player) ? HOVER : UNMANAGED;
   }

   private static YsmFlightPose glide() {
      return RealisticFlight.cfgBool(FxConfig.MANEUVER_YSM_MUTE_ANIM, false) ? MUTED : GLIDE;
   }

   public static boolean neutralize(Object context) {
      return RealisticFlight.cfgBool(FxConfig.MANEUVER_YSM_NEUTRAL_GLIDE, true)
         && select(YsmModelCompat.animationPlayer(context)) == GLIDE;
   }

   static Quaternionf rotation(Quaternionf attitude, float bodyYaw) {
      boolean flip = RealisticFlight.cfgBool(FxConfig.MANEUVER_YSM_MODEL_FLIP, true);
      boolean tip = glide() == MUTED && RealisticFlight.cfgBool(FxConfig.MANEUVER_YSM_PRONE, true);
      return rotation(attitude, bodyYaw, flip, tip);
   }

   static Quaternionf rotation(Quaternionf attitude, float bodyYaw, boolean flip, boolean tip) {
      // YSM post-multiplies by Y(180 - bodyYaw). Undo it on the right of the entire
      // desired model pose, including any manual pitch. Native elytra_fly supplies its own pitch.
      Quaternionf pose = new Quaternionf(attitude);
      if (flip) pose.rotateY((float)Math.PI);
      if (tip) pose.rotateX((float)(-Math.PI / 2.0));
      return pose.rotateY((float)Math.toRadians(bodyYaw - 180.0F)).normalize();
   }
}
