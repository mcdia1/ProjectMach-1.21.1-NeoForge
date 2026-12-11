package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

public final class Throttle {
   private static final double RISE_SECONDS = 0.35;
   private static final double FALL_SECONDS = 0.6;
   private static final double RISE_PER_TICK = 0.14285714285714285;
   private static final double FALL_PER_TICK = 0.08333333333333333;
   private static double value;

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         tick();
      }
   }

   public static void tick() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player == null || mc.level == null || mc.options == null || player.isSpectator()) {
         value = 0.0;
      } else if (!player.isFallFlying()) {
         value = 0.0;
      } else if (Stage3Sequence.isBurning()) {
         value = Math.max(0.0, value - 0.41666666666666663);
      } else {
         boolean up = mc.options.keyUp.isDown();
         if (up) {
            value = Math.min(1.0, value + 0.14285714285714285);
         } else {
            value = Math.max(0.0, value - 0.08333333333333333);
         }
      }
   }

   public static double value() {
      return value;
   }

   public static boolean engaged() {
      return value > 0.005;
   }

   public static boolean atZero() {
      return value <= 0.005;
   }
}
