package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CruiseEdgeAudio {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final int STABLE_TICKS = 3;
   private static final long RATE_MS = 1500L;
   private static final int NONE = Integer.MIN_VALUE;
   private static int committedTarget = Integer.MIN_VALUE;
   private static int pendingTarget = Integer.MIN_VALUE;
   private static int pendingTicks;
   private static long lastEnterMillis;
   private static long lastExitMillis;

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null && !mc.isPaused()) {
            int target = UiSpecRenderer.stageTarget();
            if (target == committedTarget) {
               pendingTarget = Integer.MIN_VALUE;
               pendingTicks = 0;
            } else if (target != pendingTarget) {
               pendingTarget = target;
               pendingTicks = 1;
            } else {
               pendingTicks++;
               if (pendingTicks >= 3) {
                  long now = System.currentTimeMillis();
                  if (target == 1 && committedTarget < 1) {
                     if (now - lastEnterMillis >= 1500L) {
                        lastEnterMillis = now;
                        play(true);
                     }
                  } else if (target < 1 && committedTarget >= 1 && now - lastExitMillis >= 1500L) {
                     lastExitMillis = now;
                     play(false);
                  }

                  committedTarget = target;
                  pendingTarget = Integer.MIN_VALUE;
                  pendingTicks = 0;
               }
            }
         } else {
            committedTarget = Integer.MIN_VALUE;
            pendingTarget = Integer.MIN_VALUE;
            pendingTicks = 0;
         }
      }
   }

   private static void play(boolean enter) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.getSoundManager() != null && FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.ENABLE_SOUND.get()) {
         float gain = (float)((Double)FxConfig.MASTER_VOLUME.get()).doubleValue() * (float)((Double)FxConfig.CRUISE_EDGE_VOLUME.get()).doubleValue();
         mc.getSoundManager()
            .play(
               new SimpleSoundInstance(
                  (enter ? (SoundEvent)ElytraFlightFx.CRUISE_ENTER.get() : (SoundEvent)ElytraFlightFx.CRUISE_EXIT.get()).getLocation(),
                  SoundSource.MASTER,
                  Math.max(0.05F, 0.85F * gain),
                  1.0F,
                  RandomSource.create(),
                  false,
                  0,
                  Attenuation.NONE,
                  0.0,
                  0.0,
                  0.0,
                  true
               )
            );
         LOG.info("[projectmach] cruise edge {} cue (gain {})", enter ? "enter" : "exit", String.format("%.2f", 0.85F * gain));
      }
   }
}
