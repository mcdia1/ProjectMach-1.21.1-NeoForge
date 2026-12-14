package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.network.ProgressNetwork;
import dev.local.elytraflightfx.survival.SurvivalRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class Milestones {
   private int previous;

   @SubscribeEvent
   public void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
      previous = 0;
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null || !player.isAlive() || player.isSpectator() || !player.isFallFlying()
         || !ElytraPhysics.wearingUnit(player) || Minecraft.getInstance().isPaused()) {
         previous = 0;
         return;
      }

      double speed = player.getDeltaMovement().length();
      boolean burning = DabrBoost.isOverdriveBurning();
      boolean jump = burning && BorderDash.isActive();
      int current = (speed > SurvivalRules.MACH1_SPEED ? 1 : 0) | (burning ? 2 : 0) | (jump ? 4 : 0);
      // Send on the actual transition and retry during flight if equipment sync lagged.
      if (current != 0 && (current != previous || player.tickCount % 20 == 0)) {
         ProgressNetwork.reportFlight(speed, DabrBoost.getStage(), burning, jump);
      }
      previous = current;
   }
}
