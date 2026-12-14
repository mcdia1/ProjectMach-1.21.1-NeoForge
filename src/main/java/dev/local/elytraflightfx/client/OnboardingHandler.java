package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.network.ProgressNetwork;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class OnboardingHandler {
   private static boolean pending;

   public static void request() {
      pending = true;
   }

   static void complete() {
      if (pending) {
         ProgressNetwork.confirmOnboarding();
         pending = false;
      }
   }

   @SubscribeEvent
   public void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
      pending = false;
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      if (!pending) return;
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && mc.player.isAlive() && !mc.player.isSpectator()
         && mc.screen == null && mc.getOverlay() == null) {
         mc.setScreen(new OnboardingScreen());
      }
   }
}
