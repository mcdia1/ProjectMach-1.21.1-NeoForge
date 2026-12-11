package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

public final class EffectProbe {
   private static final Map<String, EffectProbe.Entry> ENTRIES = new LinkedHashMap<>();
   private static int tickCounter;

   public static void recordLocal(String name, Vec3 localPosition) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null) {
         Vec3 world = player.getPosition(mc.getTimer().getGameTimeDeltaPartialTick(false)).add(EffectSpace.toWorld(EffectSpace.rotation(), localPosition));
         record(name, world, null);
      }
   }

   public static void recordWorld(String name, Vec3 worldPosition, Vec3 axis) {
      record(name, worldPosition, axis);
   }

   private static void record(String name, Vec3 world, Vec3 axis) {
      if (FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.ENABLE_PROBE.get()) {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player != null) {
            Vec3 offset = world.subtract(player.getPosition(mc.getTimer().getGameTimeDeltaPartialTick(false)));
            ENTRIES.put(name, new EffectProbe.Entry(offset, axis, RealisticFlight.probeYaw(), RealisticFlight.probePitch(), RealisticFlight.probeRoll()));
         }
      }
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         if (++tickCounter % 10 == 0) {
            flush();
         }
      }
   }

   public static void flush() {
      if (!ENTRIES.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player != null && mc.level != null) {
            Vec3 forward = RealisticFlight.isRealisticFlying(player) ? RealisticFlight.getAircraftForward() : player.getLookAngle().normalize();
            StringBuilder line = new StringBuilder("model=");
            appendVec(line, player.getPosition(1.0F));

            for (Map.Entry<String, EffectProbe.Entry> pair : ENTRIES.entrySet()) {
               EffectProbe.Entry entry = pair.getValue();
               line.append(" | ")
                  .append(pair.getKey())
                  .append(" att=")
                  .append(fmt(entry.yaw()))
                  .append('/')
                  .append(fmt(entry.pitch()))
                  .append('/')
                  .append(fmt(entry.roll()))
                  .append(" off=");
               appendVec(line, entry.offset());
               line.append(" dist=").append(fmt(entry.offset().length()));
               Vec3 axis = entry.axis();
               if (axis != null && axis.lengthSqr() > 1.0E-6) {
                  double dot = Math.max(-1.0, Math.min(1.0, axis.normalize().dot(forward)));
                  line.append(" axisAng=").append(fmt(Math.toDegrees(Math.acos(dot))));
               }
            }

            MachProbe.event("fx_pos", line.toString());
            ENTRIES.clear();
         } else {
            ENTRIES.clear();
         }
      }
   }

   private static void appendVec(StringBuilder sb, Vec3 vec) {
      sb.append(fmt(vec.x)).append(',').append(fmt(vec.y)).append(',').append(fmt(vec.z));
   }

   private static String fmt(double value) {
      return String.format("%.2f", value);
   }

   private record Entry(Vec3 offset, Vec3 axis, float yaw, float pitch, float roll) {
   }
}
