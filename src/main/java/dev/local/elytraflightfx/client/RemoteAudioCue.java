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

public final class RemoteAudioCue {
   private static final double[] RANGE = new double[]{0.0, 20000.0, 20000.0, 5000.0, 150000.0};

   private RemoteAudioCue() {
   }

   public static void play(int kind, double x, double y, double z) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         if (!FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.ENABLE_SOUND.get()) {
            if (kind >= 1 && kind < RANGE.length) {
               double dx = x - mc.player.getX();
               double dy = y - mc.player.getY();
               double dz = z - mc.player.getZ();
               double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
               double range = RANGE[kind];
               if (!(distance > range)) {
                  String band = kind == 4
                     ? (distance <= 3000.0 ? "near" : (distance <= 12000.0 ? "mid" : "far"))
                     : (distance <= 2000.0 ? "near" : (distance <= 8000.0 ? "mid" : "far"));
                  SoundEvent event = event(kind, band);
                  if (event != null) {
                     double reference = 800.0;
                     double spread = reference / Math.max(reference, distance);
                     double nearness = Math.max(0.0, 1.0 - distance / range);
                     double edge = Math.max(0.0, Math.min(1.0, nearness / 0.25));
                     edge = edge * edge * (3.0 - 2.0 * edge);
                     double gain = FxConfig.SPEC.isLoaded() ? Math.max(0.0, Math.min(4.0, (Double)FxConfig.REMOTE_BOOM_VOLUME.get())) : 1.0;
                     double kindGain = kind == 1 ? 1.8 : (kind == 2 ? 1.4 : (kind == 4 ? 1.6 : 1.0));
                     double master = FxConfig.SPEC.isLoaded() ? Math.max(0.0, Math.min(4.0, (Double)FxConfig.REMOTE_MASTER_VOLUME.get())) : 1.0;
                     double level = kind == 4 ? 1.0 : Math.sqrt(spread);
                     float volume = (float)(gain * master * kindGain * 0.5 * level * edge);
                     SimpleSoundInstance instance = new SimpleSoundInstance(
                        event.getLocation(), SoundSource.PLAYERS, volume, 1.0F, RandomSource.create(), false, 0, Attenuation.NONE, x, y, z, false
                     );
                     mc.getSoundManager().play(instance);
                     MachProbe.event(
                        "remote_cue",
                        "kind="
                           + kind
                           + " band="
                           + band
                           + " d="
                           + String.format(Locale.ROOT, "%.0f", distance)
                           + " vol="
                           + String.format(Locale.ROOT, "%.2f", volume)
                     );
                  }
               }
            }
         }
      }
   }

   public static void playOdExit(double x, double y, double z) {
      play(4, x, y, z);
   }

   private static SoundEvent event(int kind, String band) {
      if (kind == 1) {
         return switch (band) {
            case "near" -> (SoundEvent)ElytraFlightFx.CUE_BOOST1_NEAR.get();
            case "mid" -> (SoundEvent)ElytraFlightFx.CUE_BOOST1_MID.get();
            default -> (SoundEvent)ElytraFlightFx.CUE_BOOST1_FAR.get();
         };
      } else if (kind == 2) {
         return switch (band) {
            case "near" -> (SoundEvent)ElytraFlightFx.CUE_BOOST2_NEAR.get();
            case "mid" -> (SoundEvent)ElytraFlightFx.CUE_BOOST2_MID.get();
            default -> (SoundEvent)ElytraFlightFx.CUE_BOOST2_FAR.get();
         };
      } else if (kind == 4) {
         return switch (band) {
            case "near" -> (SoundEvent)ElytraFlightFx.CUE_OD_EXIT_NEAR.get();
            case "mid" -> (SoundEvent)ElytraFlightFx.CUE_OD_EXIT_MID.get();
            default -> (SoundEvent)ElytraFlightFx.CUE_OD_EXIT_FAR.get();
         };
      } else {
         return switch (band) {
            case "near" -> (SoundEvent)ElytraFlightFx.CUE_BOOM_NEAR.get();
            case "mid" -> (SoundEvent)ElytraFlightFx.CUE_BOOM_MID.get();
            default -> (SoundEvent)ElytraFlightFx.CUE_BOOM_FAR.get();
         };
      }
   }
}
