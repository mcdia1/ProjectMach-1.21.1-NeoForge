package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class VoiceCallout {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final long CRITICAL_GAP_MS = 4000L;
   private static final long OD_READY_GAP_MS = 5000L;
   private static boolean bingoFired;
   private static boolean lowFired;
   private static boolean refuelLatch = true;
   private static boolean lockWasActive;
   private static boolean overdriveWasStage3;
   private static boolean odReadyWasArmed;
   private static boolean heatWarnWasActive;
   private static boolean heatCritWasActive;
   private static int heatVoiceDelay = -1;
   private static long nextCriticalMs;
   private static long nextOdReadyMs;
   private static final float VOICE_VOLUME_FALLBACK = 1.0F;

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player == null) {
            bingoFired = false;
            lowFired = false;
            refuelLatch = true;
            lockWasActive = false;
            overdriveWasStage3 = false;
            odReadyWasArmed = false;
            heatWarnWasActive = false;
            heatCritWasActive = false;
            heatVoiceDelay = -1;
         } else {
            long now = System.currentTimeMillis();
            boolean flying = mc.player.isFallFlying();
            double percent = FuelGauge.percent();
            if (percent > 55.0) {
               bingoFired = false;
            }

            if (percent > 15.0) {
               lowFired = false;
            }

            if (flying && !bingoFired && percent <= 50.0) {
               bingoFired = true;
               call((SoundEvent)ElytraFlightFx.VOICE_BINGO_FUEL.get());
            }

            if (flying && !lowFired && percent <= 10.0) {
               lowFired = true;
               call((SoundEvent)ElytraFlightFx.VOICE_FUEL_LOW.get());
            }

            if (flying && percent <= 1.0 && percent > 0.0 && now >= nextCriticalMs) {
               nextCriticalMs = now + 4000L;
               call((SoundEvent)ElytraFlightFx.VOICE_FUEL_CRITICAL.get());
            }

            if (percent <= 99.5) {
               refuelLatch = false;
            } else if (!refuelLatch) {
               refuelLatch = true;
               if (!flying) {
                  call((SoundEvent)ElytraFlightFx.VOICE_REFUEL_COMPLETE.get());
               }
            }

            int stage = DabrBoost.getStage();
            if (stage == 3 && !overdriveWasStage3) {
               call((SoundEvent)ElytraFlightFx.VOICE_INITIATING_OVERDRIVE.get());
            }

            overdriveWasStage3 = stage == 3;
            boolean armed = flying && stage == 2 && mc.player.getDeltaMovement().length() >= DabrBoost.overdriveArmSpeed() && DabrBoost.overdriveAvailable();
            if (armed && !odReadyWasArmed && now >= nextOdReadyMs) {
               nextOdReadyMs = now + 5000L;
               call((SoundEvent)ElytraFlightFx.VOICE_OD_READY.get());
            }

            odReadyWasArmed = armed;
            boolean locked = SpeedLock.isLocked();
            if (locked && !lockWasActive) {
               call((SoundEvent)ElytraFlightFx.VOICE_SPEED_LOCK.get());
            }

            lockWasActive = locked;
            boolean heatWarn = HeatAlarm.active();
            boolean heatCrit = HeatAlarm.critical();
            if (heatCrit && !heatCritWasActive) {
               heatVoiceDelay = -1;
               LOG.info("[projectmach] voice callout: overheat land ({} % of cap)", Math.round(HeatAlarm.ratio() * 100.0));
               call((SoundEvent)ElytraFlightFx.VOICE_OVERHEAT_LAND.get());
            } else if (heatWarn && !heatWarnWasActive && !heatCrit) {
               heatVoiceDelay = 30;
            }

            if (heatVoiceDelay > 0) {
               heatVoiceDelay--;
               if (heatVoiceDelay == 0 && HeatAlarm.active() && !HeatAlarm.critical()) {
                  LOG.info("[projectmach] voice callout: overheat warning ({} % of cap)", Math.round(HeatAlarm.ratio() * 100.0));
                  call((SoundEvent)ElytraFlightFx.VOICE_OVERHEAT_WARNING.get());
               }
            }

            heatWarnWasActive = heatWarn;
            heatCritWasActive = heatCrit;
         }
      }
   }

   private static float voiceVolume() {
      return !FxConfig.SPEC.isLoaded() ? 1.0F : (float)((Double)FxConfig.VOICE_VOLUME.get() * (Double)FxConfig.MASTER_VOLUME.get());
   }

   private static void call(SoundEvent sound) {
      if (sound != null) {
         if (!FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.ENABLE_SOUND.get()) {
            try {
               Minecraft mc = Minecraft.getInstance();
               if (mc.getSoundManager() != null) {
                  float gain = voiceVolume();
                  LOG.debug("[projectmach] voice callout gain={}", gain);
                  mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F, gain));
               }
            } catch (Throwable var3) {
               LOG.warn("[projectmach] voice callout failed: {}", var3.getMessage());
            }
         }
      }
   }

   public static void previewVoice() {
      call((SoundEvent)ElytraFlightFx.VOICE_BINGO_FUEL.get());
   }

   public static void overdriveCancelled() {
      call((SoundEvent)ElytraFlightFx.VOICE_OVERDRIVE_CANCELLED.get());
   }

   public static void warpJump() {
      call((SoundEvent)ElytraFlightFx.VOICE_WARP_JUMP.get());
   }

   public static void boundaryReached() {
      call((SoundEvent)ElytraFlightFx.VOICE_BOUNDARY_REACHED.get());
   }

   public static void autopilotEngaged() {
      call((SoundEvent)ElytraFlightFx.VOICE_AUTOPILOT_ENGAGED.get());
   }

   public static void autopilotWarning() {
      call((SoundEvent)ElytraFlightFx.VOICE_AUTOPILOT_WARNING.get());
   }

   public static void pullUp() {
      call((SoundEvent)ElytraFlightFx.VOICE_PULL_UP.get());
   }
}
