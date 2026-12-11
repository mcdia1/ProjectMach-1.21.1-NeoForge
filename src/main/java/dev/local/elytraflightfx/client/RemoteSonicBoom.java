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
import net.minecraft.world.phys.Vec3;

public final class RemoteSonicBoom {
   private static final double SOUND_SPEED = 2500.0;
   private static final double MAX_DISTANCE = 30000.0;
   private static final double MAX_DELAY_SECONDS = 4.0;
   private static final double EDGE_VOLUME = 0.1;
   private static long lastLogMs;
   private static long lastBoomMs;

   public static boolean recentlyScheduled(long windowMs) {
      return System.currentTimeMillis() - lastBoomMs < windowMs;
   }

   public static void accept(int senderId, double x, double y, double z, float speed) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         if (!FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.ENABLE_SOUND.get() && (Boolean)FxConfig.ENABLE_SONIC_BOOM.get()) {
            Vec3 origin = new Vec3(x, y, z);
            double distance = mc.player.position().distanceTo(origin);
            if (!(distance > 30000.0)) {
               double delaySeconds = Math.min(4.0, distance / 2500.0);
               int delayTicks = (int)Math.min(6000L, Math.round(delaySeconds * 20.0));
               float base = FxConfig.SPEC.isLoaded() ? (float)((Double)FxConfig.BOOM_VOLUME_CROSSING.get()).doubleValue() : 2.2F;
               double reference = 800.0;
               double spread = reference / Math.max(reference, distance);
               double nearness = Math.max(0.0, 1.0 - distance / 30000.0);
               double edge = Math.max(0.0, Math.min(1.0, nearness / 0.1));
               edge = edge * edge * (3.0 - 2.0 * edge);
               float volume = (float)(base * Math.sqrt(spread) * edge);
               float pitch = (float)(1.0 - 0.3 * Math.min(1.0, distance / 30000.0));
               RandomSource random = RandomSource.create();
               pitch *= 1.0F + (random.nextFloat() - 0.5F) * 0.03F;
               SimpleSoundInstance instance = new SimpleSoundInstance(
                  ((SoundEvent)ElytraFlightFx.BOOM_CROSSING.get()).getLocation(),
                  SoundSource.PLAYERS,
                  volume,
                  pitch,
                  random,
                  false,
                  delayTicks,
                  Attenuation.NONE,
                  x,
                  y,
                  z,
                  false
               );
               mc.getSoundManager().play(instance);
               lastBoomMs = System.currentTimeMillis();
               long now = System.currentTimeMillis();
               if (now - lastLogMs > 1000L) {
                  lastLogMs = now;
                  String text = "remote_sonic sender="
                     + senderId
                     + " d="
                     + String.format(Locale.ROOT, "%.1f", distance)
                     + " delay="
                     + String.format(Locale.ROOT, "%.1f", delaySeconds)
                     + "s vol="
                     + String.format(Locale.ROOT, "%.2f", volume)
                     + " pitch="
                     + String.format(Locale.ROOT, "%.2f", pitch)
                     + " kind="
                     + (speed > 0.0F ? "mach-crossing" : "event");
                  MachProbe.event("remote_sonic", text);
               }
            }
         }
      }
   }

   private RemoteSonicBoom() {
   }
}
