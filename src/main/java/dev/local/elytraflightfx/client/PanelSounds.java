package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

final class PanelSounds {
   private static final float VOLUME = 0.55F;
   private static final float HOVER_VOLUME = 0.22F;

   private PanelSounds() {
   }

   static void open() {
      play(ElytraFlightFx.PANEL_OPEN, 0.55F);
   }

   static void close() {
      play(ElytraFlightFx.PANEL_CLOSE, 0.55F);
   }

   static void hover() {
      play(ElytraFlightFx.UI_HOVER, 0.22F);
   }

   static void click() {
      play(ElytraFlightFx.UI_CLICK, 0.55F);
   }

   static void switchValue() {
      play(ElytraFlightFx.UI_SWITCH, 0.44000003F);
   }

   static void ok() {
      play(ElytraFlightFx.UI_OK, 0.55F);
   }

   static void deny() {
      play(ElytraFlightFx.UI_DENY, 0.55F);
   }

   private static void play(DeferredHolder<SoundEvent, SoundEvent> event, float volume) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.player != null && minecraft.getSoundManager() != null) {
         if (!FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.ENABLE_SOUND.get()) {
            SoundEvent sound = (SoundEvent)event.get();
            if (sound != null) {
               float master = FxConfig.SPEC.isLoaded() ? (float)((Double)FxConfig.MASTER_VOLUME.get()).doubleValue() : 1.0F;
               float panel = FxConfig.SPEC.isLoaded() ? (float)((Double)FxConfig.PANEL_VOLUME.get()).doubleValue() : 1.0F;
               master *= panel;
               minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F, volume * master));
            }
         }
      }
   }
}
