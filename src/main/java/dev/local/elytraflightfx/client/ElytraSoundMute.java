package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.ElytraOnPlayerSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ElytraSoundMute {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final List<SoundInstance> ACTIVE = new ArrayList<>();

   @SubscribeEvent
   public void onPlaySound(PlaySoundEvent event) {
      if (event.getSound() instanceof ElytraOnPlayerSoundInstance vanillaWind) {
         stopAll();
         if (DabrBoost.isActive()) {
            event.setSound(null);
         } else if (FxConfig.SPEC.isLoaded() && !(Boolean)FxConfig.ENABLE_SOUND.get()) {
            event.setSound(null);
         } else {
            ScaledVanillaWindSound scaled = new ScaledVanillaWindSound(vanillaWind);
            event.setSound(scaled);
            ACTIVE.add(scaled);
         }
      }
   }

   static float windGain() {
      return !FxConfig.SPEC.isLoaded() ? 1.0F : (float)Math.max(0.0, Math.min(2.0, (Double)FxConfig.MASTER_VOLUME.get()));
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         prune();
         if (DabrBoost.isActive()) {
            stopAll();
         } else {
            while (ACTIVE.size() > 1) {
               stop(ACTIVE.remove(0));
            }
         }
      }
   }

   public static void silenceCurrent() {
      stopAll();
   }

   private static void prune() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.getSoundManager() == null) {
         ACTIVE.clear();
      } else {
         Iterator<SoundInstance> it = ACTIVE.iterator();

         while (it.hasNext()) {
            if (!mc.getSoundManager().isActive(it.next())) {
               it.remove();
            }
         }
      }
   }

   private static void stopAll() {
      if (!ACTIVE.isEmpty()) {
         for (SoundInstance sound : ACTIVE) {
            stop(sound);
         }

         ACTIVE.clear();
      }
   }

   private static void stop(SoundInstance sound) {
      try {
         Minecraft mc = Minecraft.getInstance();
         if (mc.getSoundManager() != null && mc.getSoundManager().isActive(sound)) {
            mc.getSoundManager().stop(sound);
            LOG.info("[projectmach] extra vanilla elytra wind stopped (double layer guard)");
         }
      } catch (Throwable var2) {
      }
   }
}
