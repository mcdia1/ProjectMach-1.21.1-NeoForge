package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class RemotePassSound {
   private static final double MACH_ONE = 343.0;
   private static final double MAX_DISTANCE = 30000.0;
   private static final double IMMEDIATE_DISTANCE = 4000.0;
   private static final float SONIC_BASE_VOLUME = 0.85F;
   private static final double BAND_NEAR = 3000.0;
   private static final double BAND_MID = 10000.0;
   private static final double BAND_FAR = 20000.0;

   private RemotePassSound() {
   }

   public static void playPass(double x, double y, double z, double distance) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         if (!FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.ENABLE_SOUND.get()) {
            double clamped = Math.max(6.0, Math.min(30000.0, distance));
            double reference = 800.0;
            double spread = reference / Math.max(reference, clamped);
            double nearness = Math.max(0.0, Math.min(1.0, 1.0 - clamped / 30000.0));
            double edge = smoothstep(0.0, 0.1, nearness);
            float volume = (float)(0.85F * Math.sqrt(spread) * edge);
            volume *= userVolume(FxConfig.REMOTE_BOOM_VOLUME, 1.0);
            String band = band(distance);
            SimpleSoundInstance instance = new SimpleSoundInstance(
               ((SoundEvent)event(band).get()).getLocation(),
               SoundSource.PLAYERS,
               volume,
               1.0F,
               RandomSource.create(),
               false,
               0,
               Attenuation.NONE,
               x,
               y,
               z,
               false
            );
            mc.getSoundManager().play(instance);
            MachProbe.event(
               "remote_boom", "band=" + band + " d=" + String.format(Locale.ROOT, "%.0f", distance) + " vol=" + String.format(Locale.ROOT, "%.2f", volume)
            );
         }
      }
   }

   private static double smoothstep(double edge0, double edge1, double value) {
      double x = Math.max(0.0, Math.min(1.0, (value - edge0) / (edge1 - edge0)));
      return x * x * (3.0 - 2.0 * x);
   }

   public static boolean isImmediate(double distance, double closing) {
      return distance <= 4000.0 || closing <= 0.0;
   }

   private static float userVolume(DoubleValue value, double fallback) {
      double gain = FxConfig.SPEC.isLoaded() ? (Double)value.get() : fallback;
      return (float)Math.max(0.0, Math.min(4.0, gain));
   }

   private static String band(double distance) {
      if (distance <= 3000.0) {
         return "near";
      } else if (distance <= 10000.0) {
         return "mid";
      } else {
         return distance <= 20000.0 ? "far" : "vfar";
      }
   }

   private static DeferredHolder<SoundEvent, SoundEvent> event(String band) {
      return switch (band) {
         case "near" -> ElytraFlightFx.BOOM_PASS_NEAR;
         case "mid" -> ElytraFlightFx.BOOM_PASS_MID;
         case "far" -> ElytraFlightFx.BOOM_PASS_FAR;
         default -> ElytraFlightFx.BOOM_PASS_VFAR;
      };
   }
}
