package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

public final class FlightLimbAnim {
   private static final float SWING_MAX = 0.65F;
   private static final float SLEW = 0.06F;
   private static float current = -1.0F;

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null) {
            current = -1.0F;
         } else if (ElytraPhysics.ownsLimbAnimation(player) && !RealisticFlight.isYsmModelHandled()) {
            if (current < 0.0F) {
               current = Math.min(1.0F, player.walkAnimation.speed());
            }

            Vec3 motion = player.getDeltaMovement();
            float horizontal = (float)Math.sqrt(motion.x * motion.x + motion.z * motion.z);
            float target = Math.min(1.0F, horizontal * 4.0F) * 0.65F;
            current = Mth.approach(current, target, 0.06F);
            player.walkAnimation.update(current, 1.0F);
         } else {
            current = -1.0F;
         }
      }
   }
}
