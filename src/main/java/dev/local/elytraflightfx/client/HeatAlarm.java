package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.survival.SurvivalClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HeatAlarm {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   public static final double ON_RATIO = 0.7;
   public static final double OFF_RATIO = 0.66;
   public static final double WARM_RATIO = 0.7;
   public static final double WARM_OFF_RATIO = 0.66;
   public static final double CRITICAL_RATIO = 0.9;
   public static final double CRITICAL_OFF_RATIO = 0.87;
   private static final int REPEAT_TICKS = 20;
   private static final float BEEP_VOLUME = 0.5F;
   private static boolean active;
   private static boolean warm;
   private static boolean critical;
   private static int repeatTicks;
   private static SoundInstance beep;

   public static boolean active() {
      return active;
   }

   public static boolean warm() {
      return warm;
   }

   public static boolean critical() {
      return critical;
   }

   public static double ratio() {
      return SurvivalClientState.heatPercent() / 100.0;
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player == null) {
            clear();
         } else {
            boolean live = SurvivalClientState.survivalActive()
               && SurvivalClientState.hasCore()
               && !SurvivalClientState.offline()
               && !SurvivalClientState.creative()
               && !mc.player.isSpectator()
               && !mc.player.isCreative();
            double ratio = live ? ratio() : 0.0;
            if (!active && ratio >= 0.7) {
               active = true;
               warm = false;
               critical = false;
               repeatTicks = 0;
               playBeep();
               LOG.info(
                  "[projectmach] core overheat alarm: {} % of cap ({} / {})",
                  new Object[]{Math.round(ratio * 100.0), String.format("%.1f", SurvivalClientState.heat()), String.format("%.1f", SurvivalClientState.cap())}
               );
            } else if (active && (!live || ratio <= 0.66)) {
               active = false;
               warm = false;
               critical = false;
               repeatTicks = 0;
               stopBeep();
               LOG.info("[projectmach] core overheat alarm cleared at {} % of cap", Math.round(ratio * 100.0));
            }

            if (active) {
               if (!warm && ratio >= 0.7) {
                  warm = true;
                  LOG.info("[projectmach] core heat warning: {} % of cap", Math.round(ratio * 100.0));
               } else if (warm && ratio <= 0.66) {
                  warm = false;
               }

               if (!critical && ratio >= 0.9) {
                  critical = true;
                  playBeep();
                  repeatTicks = 20;
                  LOG.info("[projectmach] core heat critical: {} % of cap, OFFLINE at 100 %", Math.round(ratio * 100.0));
               } else if (critical && ratio <= 0.87) {
                  critical = false;
                  repeatTicks = 0;
               }

               if (critical) {
                  boolean airborne = mc.player.isFallFlying() || ElytraPhysics.isHovering(mc.player);
                  if (airborne) {
                     if (repeatTicks <= 0) {
                        playBeep();
                        repeatTicks = 20;
                     } else {
                        repeatTicks--;
                     }
                  } else {
                     repeatTicks = 0;
                  }
               }
            }
         }
      }
   }

   private static void clear() {
      active = false;
      warm = false;
      critical = false;
      repeatTicks = 0;
      stopBeep();
   }

   private static float alarmGain() {
      return !FxConfig.SPEC.isLoaded() ? 1.0F : (float)((Double)FxConfig.ALARM_VOLUME.get() * (Double)FxConfig.MASTER_VOLUME.get());
   }

   public static void previewAlarm() {
      playBeep();
   }

   private static void playBeep() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         if (!FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.ENABLE_SOUND.get()) {
            Vec3 position = mc.player == null ? Vec3.ZERO : mc.player.position();
            ResourceLocation location = ((SoundEvent)ElytraFlightFx.OVERHEAT_ALARM.get()).getLocation();
            beep = new SimpleSoundInstance(
               location,
               SoundSource.PLAYERS,
               0.5F * alarmGain(),
               1.0F,
               RandomSource.create(),
               false,
               0,
               Attenuation.NONE,
               position.x,
               position.y,
               position.z,
               true
            );
            mc.getSoundManager().play(beep);
         }
      }
   }

   private static void stopBeep() {
      Minecraft mc = Minecraft.getInstance();
      if (beep != null) {
         mc.getSoundManager().stop(beep);
         beep = null;
      }
   }
}
