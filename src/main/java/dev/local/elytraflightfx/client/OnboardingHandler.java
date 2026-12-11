package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.neoforge.client.event.ScreenEvent.Init.Post;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.loading.FMLPaths;

public final class OnboardingHandler {
   private static boolean shownThisLaunch;

   @SubscribeEvent
   public void onScreenInit(Post event) {
      if (!shownThisLaunch) {
         if (event.getScreen() instanceof TitleScreen && !(event.getScreen() instanceof OnboardingScreen)) {
            shownThisLaunch = true;
            if (!alreadyCompleted()) {
               Minecraft mc = Minecraft.getInstance();
               mc.execute(() -> mc.setScreen(new OnboardingScreen()));
            }
         }
      }
   }

   public static void markCompleted() {
      try {
         FMLPaths.CONFIGDIR.get().resolve("projectmach-onboarding.done").toFile().createNewFile();
         MachProbe.event("onboarding", "completed");
      } catch (Throwable var1) {
      }
   }

   public static boolean alreadyCompleted() {
      try {
         return FMLPaths.CONFIGDIR.get().resolve("projectmach-onboarding.done").toFile().exists();
      } catch (Throwable var1) {
         return false;
      }
   }
}
