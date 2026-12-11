package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

public final class SoundPreviews {
   private static final int LOOP_PREVIEW_TICKS = 34;
   private static final int STAGED_TICKS = 18;
   private static WindLoopSound loop;
   private static int loopTicks;
   private static Runnable staged;
   private static int stagedLeft;

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         if (loop != null) {
            loopTicks--;
            if (loopTicks <= 0) {
               loop.fadeOutQuick();
               loop = null;
            }
         }

         if (staged != null) {
            stagedLeft--;
            if (stagedLeft <= 0) {
               Runnable action = staged;
               staged = null;
               action.run();
            }
         }
      }
   }

   public static void master() {
      oneShot((SoundEvent)ElytraFlightFx.CRUISE_ENTER.get(), 0.85F * masterGain());
   }

   public static void remoteMaster() {
      oneShot((SoundEvent)ElytraFlightFx.FLIGHT_SUPER_NEAR.get(), 0.8F * masterGain() * gain(FxConfig.REMOTE_MASTER_VOLUME, 1.0));
   }

   public static void windPush() {
      wind((SoundEvent)ElytraFlightFx.WIND_STAGE1.get(), 0.55F * masterGain() * gain(FxConfig.WIND_PUSH_VOLUME, 1.0));
   }

   public static void windMax() {
      wind((SoundEvent)ElytraFlightFx.WIND_STAGE2.get(), 0.55F * masterGain() * gain(FxConfig.WIND_MAX_VOLUME_MULT, 1.0));
   }

   public static void windOverdrive() {
      wind((SoundEvent)ElytraFlightFx.WIND_STAGE3.get(), 0.55F * masterGain() * gain(FxConfig.WIND_OD_VOLUME_MULT, 1.0));
   }

   public static void remoteBoomPass() {
      oneShot(
         (SoundEvent)ElytraFlightFx.BOOM_PASS_NEAR.get(),
         0.9F * masterGain() * gain(FxConfig.REMOTE_BOOM_VOLUME, 1.0) * gain(FxConfig.REMOTE_MASTER_VOLUME, 1.0)
      );
   }

   public static void remoteOdPass() {
      oneShot(
         (SoundEvent)ElytraFlightFx.FLIGHT_OD_NEAR.get(), 0.9F * masterGain() * gain(FxConfig.REMOTE_OD_VOLUME, 1.0) * gain(FxConfig.REMOTE_MASTER_VOLUME, 1.0)
      );
   }

   public static void remoteAir() {
      oneShot(
         (SoundEvent)ElytraFlightFx.FLIGHT_AIR_NEAR.get(),
         0.8F * masterGain() * gain(FxConfig.REMOTE_AIR_VOLUME, 1.0) * gain(FxConfig.REMOTE_MASTER_VOLUME, 1.0)
      );
   }

   public static void remoteSuper() {
      oneShot(
         (SoundEvent)ElytraFlightFx.FLIGHT_SUPER_NEAR.get(),
         0.8F * masterGain() * gain(FxConfig.REMOTE_SUPER_VOLUME, 1.0) * gain(FxConfig.REMOTE_MASTER_VOLUME, 1.0)
      );
   }

   public static void flightLoop() {
      oneShot(
         (SoundEvent)ElytraFlightFx.FLIGHT_SUPER_NEAR.get(),
         0.8F * masterGain() * gain(FxConfig.REMOTE_FLIGHT_VOLUME, 1.0) * gain(FxConfig.REMOTE_MASTER_VOLUME, 1.0)
      );
   }

   public static void boostBoom() {
      oneShot((SoundEvent)ElytraFlightFx.BOOM_STAGE2.get(), 0.45F * masterGain() * gain(FxConfig.BOOST_BOOM_VOLUME, 1.0));
   }

   public static void crossingBoom() {
      oneShot((SoundEvent)ElytraFlightFx.BOOM_CROSSING.get(), 0.45F * masterGain() * gain(FxConfig.CROSSING_BOOM_VOLUME, 1.0));
   }

   public static void cruiseEdge() {
      oneShot((SoundEvent)ElytraFlightFx.CRUISE_ENTER.get(), 0.85F * masterGain() * gain(FxConfig.CRUISE_EDGE_VOLUME, 1.0));
      staged = () -> oneShot((SoundEvent)ElytraFlightFx.CRUISE_EXIT.get(), 0.85F * masterGain() * gain(FxConfig.CRUISE_EDGE_VOLUME, 1.0));
      stagedLeft = 18;
   }

   public static void overdriveBoom() {
      oneShot((SoundEvent)ElytraFlightFx.BOOM_STAGE3.get(), 0.45F * masterGain() * gain(FxConfig.OD_IGNITION_VOLUME, 1.0));
   }

   public static void engine() {
      wind((SoundEvent)ElytraFlightFx.THRUSTER_ENGINE_CRUISE.get(), 0.6F * masterGain() * gain(FxConfig.ENGINE_VOLUME, 1.0));
   }

   public static void jetpackBuild() {
      oneShot((SoundEvent)ElytraFlightFx.THRUSTER_DEPLOY.get(), 0.9F * masterGain() * gain(FxConfig.JETPACK_BUILD_VOLUME, 1.0));
   }

   public static void cooldown() {
      if (!muted()) {
         ClientFxHandler.playCooldownReady();
      }
   }

   public static void panel() {
      if (!muted()) {
         PanelSounds.click();
      }
   }

   private static void oneShot(SoundEvent sound, float volume) {
      if (sound != null && !muted()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.getSoundManager() != null) {
            mc.getSoundManager()
               .play(
                  new SimpleSoundInstance(
                     sound.getLocation(),
                     SoundSource.MASTER,
                     Math.max(0.02F, Math.min(1.0F, volume)),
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
         }
      }
   }

   private static void wind(SoundEvent sound, float volume) {
      if (sound != null && !muted()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.getSoundManager() != null) {
            if (loop != null) {
               loop.fadeOutQuick();
            }

            WindLoopSound preview = new WindLoopSound(sound);
            preview.setTarget(Math.max(0.02F, Math.min(1.0F, volume)), 1.0F);
            mc.getSoundManager().play(preview);
            loop = preview;
            loopTicks = 34;
         }
      }
   }

   private static float masterGain() {
      return gain(FxConfig.MASTER_VOLUME, 1.0);
   }

   private static float gain(DoubleValue value, double fallback) {
      return !FxConfig.SPEC.isLoaded() ? (float)fallback : (float)((Double)value.get()).doubleValue();
   }

   private static boolean muted() {
      return FxConfig.SPEC.isLoaded() && !(Boolean)FxConfig.ENABLE_SOUND.get();
   }
}
