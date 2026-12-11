package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

public final class RemoteFlightLoop extends AbstractTickableSoundInstance {
   public static final String[] BANDS = new String[]{"near", "low", "mid", "far", "vfar"};
   public static final String[] BANDS_OD = new String[]{"near", "low", "mid", "far", "vfar", "vfar2"};
   public static final String[] CLASSES = new String[]{"air", "super", "od"};
   private static final Map<String, SoundEvent> EVENTS = new HashMap<>();
   private static final Map<String, RemoteFlightLoop> ACTIVE = new ConcurrentHashMap<>();
   private static final long STALE_MS = 340L;
   private static final float EASE_IN = 0.45F;
   private static final float EASE_OUT = 0.15F;
   private final String key;
   private long lastUpdateMs;
   private float targetVolume;
   private float targetPitch = 1.0F;
   private boolean fadingOut;

   private static void put(String cls, String band, SoundEvent event) {
      EVENTS.put(cls + ":" + band, event);
   }

   private RemoteFlightLoop(String key, SoundEvent sound, double x, double y, double z) {
      super(sound, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
      this.key = key;
      this.looping = true;
      this.delay = 0;
      this.attenuation = Attenuation.NONE;
      this.relative = false;
      this.volume = 0.02F;
      this.pitch = 1.0F;
      this.x = x;
      this.y = y;
      this.z = z;
      this.targetVolume = 0.0F;
      this.lastUpdateMs = System.currentTimeMillis();
   }

   public static void apply(int ownerId, Map<String, Float> targets, double x, double y, double z, float dopplerPitch) {
      Minecraft mc = Minecraft.getInstance();
      long now = System.currentTimeMillis();
      String prefix = ownerId + ":";

      for (Entry<String, Float> entry : targets.entrySet()) {
         float gain = entry.getValue();
         if (!(gain <= 0.004F)) {
            String key = prefix + entry.getKey();
            RemoteFlightLoop loop = ACTIVE.get(key);
            if (loop != null && !mc.getSoundManager().isActive(loop)) {
               ACTIVE.remove(key);
               loop = null;
            }

            if (loop == null) {
               SoundEvent sound = EVENTS.get(entry.getKey());
               if (sound == null) {
                  continue;
               }

               loop = new RemoteFlightLoop(key, sound, x, y, z);
               ACTIVE.put(key, loop);
               mc.getSoundManager().play(loop);
            }

            loop.x = x;
            loop.y = y;
            loop.z = z;
            loop.targetVolume = gain;
            loop.targetPitch = dopplerPitch;
            loop.fadingOut = false;
            loop.lastUpdateMs = now;
         }
      }

      for (Entry<String, RemoteFlightLoop> entryx : ACTIVE.entrySet()) {
         String keyx = entryx.getKey();
         if (keyx.startsWith(prefix) && !targets.containsKey(keyx.substring(prefix.length()))) {
            entryx.getValue().fadeOut();
         }
      }
   }

   public static String debugSummary() {
      if (ACTIVE.isEmpty()) {
         return "loops=0";
      } else {
         StringBuilder out = new StringBuilder("loops=").append(ACTIVE.size()).append(' ');

         for (Entry<String, RemoteFlightLoop> entry : ACTIVE.entrySet()) {
            RemoteFlightLoop loop = entry.getValue();
            out.append(entry.getKey())
               .append("(v")
               .append(String.format(Locale.ROOT, "%.2f", loop.volume))
               .append("/t")
               .append(String.format(Locale.ROOT, "%.2f", loop.targetVolume))
               .append(" p")
               .append(String.format(Locale.ROOT, "%.2f", loop.pitch))
               .append(") ");
         }

         return out.toString();
      }
   }

   public static int activeCount() {
      return ACTIVE.size();
   }

   public static void prune(Set<Integer> liveOwners) {
      Minecraft mc = Minecraft.getInstance();

      for (Entry<String, RemoteFlightLoop> entry : ACTIVE.entrySet()) {
         String key = entry.getKey();
         int cut = key.indexOf(58);
         int owner = cut < 0 ? -1 : parseOwner(key.substring(0, cut));
         if (!liveOwners.contains(owner) || !mc.getSoundManager().isActive((SoundInstance)entry.getValue())) {
            if (!mc.getSoundManager().isActive((SoundInstance)entry.getValue())) {
               ACTIVE.remove(key);
            } else {
               entry.getValue().fadeOut();
            }
         }
      }
   }

   private static int parseOwner(String text) {
      try {
         return Integer.parseInt(text);
      } catch (NumberFormatException var2) {
         return -1;
      }
   }

   public static void stopAll() {
      for (RemoteFlightLoop loop : ACTIVE.values()) {
         loop.fadeOut();
      }
   }

   private void fadeOut() {
      this.targetVolume = 0.0F;
      this.fadingOut = true;
   }

   public void tick() {
      long now = System.currentTimeMillis();
      if (!this.fadingOut && now - this.lastUpdateMs > 340L) {
         this.fadeOut();
      }

      float ease = !(this.targetVolume < this.volume) && !this.fadingOut ? 0.45F : 0.15F;
      this.volume = this.volume + (this.targetVolume - this.volume) * ease;
      if (this.volume < 0.0F) {
         this.volume = 0.0F;
      }

      this.pitch = this.pitch + (this.targetPitch - this.pitch) * 0.15F;
      if (this.fadingOut && this.volume < 0.0015F) {
         ACTIVE.remove(this.key, this);

         try {
            this.stop();
         } catch (Throwable var5) {
         }
      }
   }

   static {
      put("air", "near", (SoundEvent)ElytraFlightFx.FLIGHT_AIR_NEAR.get());
      put("air", "low", (SoundEvent)ElytraFlightFx.FLIGHT_AIR_LOW.get());
      put("air", "mid", (SoundEvent)ElytraFlightFx.FLIGHT_AIR_MID.get());
      put("super", "near", (SoundEvent)ElytraFlightFx.FLIGHT_SUPER_NEAR.get());
      put("super", "low", (SoundEvent)ElytraFlightFx.FLIGHT_SUPER_LOW.get());
      put("super", "mid", (SoundEvent)ElytraFlightFx.FLIGHT_SUPER_MID.get());
      put("super", "far", (SoundEvent)ElytraFlightFx.FLIGHT_SUPER_FAR.get());
      put("super", "vfar", (SoundEvent)ElytraFlightFx.FLIGHT_SUPER_VFAR.get());
      put("od", "near", (SoundEvent)ElytraFlightFx.FLIGHT_OD_NEAR.get());
      put("od", "low", (SoundEvent)ElytraFlightFx.FLIGHT_OD_LOW.get());
      put("od", "mid", (SoundEvent)ElytraFlightFx.FLIGHT_OD_MID.get());
      put("od", "far", (SoundEvent)ElytraFlightFx.FLIGHT_OD_FAR.get());
      put("od", "vfar", (SoundEvent)ElytraFlightFx.FLIGHT_OD_VFAR.get());
      put("od", "vfar2", (SoundEvent)ElytraFlightFx.FLIGHT_OD_VFAR2.get());
   }
}
