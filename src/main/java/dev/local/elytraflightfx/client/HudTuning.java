package dev.local.elytraflightfx.client;

import com.google.gson.JsonObject;
import dev.local.elytraflightfx.FxConfig;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HudTuning {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("projectmach-tuning.json");
   private static final long REFRESH_MS = 1000L;
   public static final double RED_BAND_START = 0.93;
   public static final double RED_BAND_RAMP = 0.3;
   private static long lastCheckMs;
   private static String lastWritten;

   private HudTuning() {
   }

   public static double kmh(double blocksPerTick) {
      return blocksPerTick * HudRenderer.kmhPerBlockTick();
   }

   public static void tick() {
      long now = System.currentTimeMillis();
      if (now - lastCheckMs >= 1000L) {
         lastCheckMs = now;
         String json = build();
         if (!json.equals(lastWritten)) {
            try {
               Files.createDirectories(FILE.getParent());
               Files.writeString(FILE, json, StandardCharsets.UTF_8);
               lastWritten = json;
            } catch (IOException var4) {
               LOG.warn("[hud] could not publish the tuning file: {}", var4.getMessage());
            }
         }
      }
   }

   private static String build() {
      double kmhPerTick = HudRenderer.kmhPerBlockTick();
      double mach1Speed = DabrBoost.mach1Speed();
      double mach1Kmh = mach1Speed * kmhPerTick;
      double armSpeed = DabrBoost.overdriveArmSpeed();
      double ceiling1 = DabrBoost.getStageCeiling(1);
      double ceiling2 = DabrBoost.getStageCeiling(2);
      double ceiling3 = DabrBoost.getStageCeiling(3);
      double absolute = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.ABSOLUTE_SPEED_LIMIT.get() : 300.0;
      double redBandStart = 0.93;
      double accelKmhPerSec = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.STAGE3_ACCEL_KMH_PER_SEC.get() : 500.0;
      double fallbackKmhPerSec = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.STAGE3_FALLBACK_KMH_PER_SEC.get() : 720.0;
      int durationTicks = FxConfig.SPEC.isLoaded() ? (Integer)FxConfig.STAGE3_DURATION.get() : 360;
      double burnSeconds = Math.max(0.0, (durationTicks - 60) / 20.0);
      double stage3FinalKmh = 2.05 * mach1Kmh + accelKmhPerSec * burnSeconds;
      double stage3MaxFinalKmh = 2.05 * mach1Kmh + 8063.0 * burnSeconds;
      double stage3MinFinalKmh = 2.05 * mach1Kmh + 325.0 * burnSeconds;
      JsonObject o = new JsonObject();
      o.addProperty("kmhPerBlockTick", round(kmhPerTick));
      o.addProperty("machPerBlockTick", round(HudRenderer.machPerBlockTick(), 6));
      o.addProperty("mach1Speed", round(mach1Speed));
      o.addProperty("mach1Kmh", round(mach1Kmh));
      o.addProperty("overdriveArmSpeed", round(armSpeed));
      o.addProperty("overdriveArmKmh", round(armSpeed * kmhPerTick));
      o.addProperty("stageCeiling1", round(ceiling1));
      o.addProperty("stageCeiling2", round(ceiling2));
      o.addProperty("stageCeiling3", round(ceiling3));
      o.addProperty("stageCeiling1Kmh", round(ceiling1 * kmhPerTick));
      o.addProperty("stageCeiling2Kmh", round(ceiling2 * kmhPerTick));
      o.addProperty("stageCeiling3Kmh", round(ceiling3 * kmhPerTick));
      o.addProperty("absoluteSpeedLimit", round(absolute));
      o.addProperty("redBandStart", round(redBandStart));
      o.addProperty("redBandStartKmh", round(ceiling2 * redBandStart * kmhPerTick));
      o.addProperty("redBandEndKmh", round(ceiling2 * kmhPerTick));
      o.addProperty("redBandRamp", round(0.3));
      o.addProperty("maxKmh", round(Math.max(Math.max(ceiling3, ceiling2) * kmhPerTick, stage3MaxFinalKmh)));
      o.addProperty("stage3MinFinalKmh", round(stage3MinFinalKmh));
      o.addProperty("stage3MaxFinalKmh", round(stage3MaxFinalKmh));
      o.addProperty("stage3AccelMinKmhPerSec", 325.0);
      o.addProperty("stage3AccelMaxKmhPerSec", 8063.0);
      o.addProperty("borderDash", FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.BORDER_DASH.get());
      o.addProperty("stage3AccelKmhPerSec", round(accelKmhPerSec));
      o.addProperty("stage3FallbackKmhPerSec", round(fallbackKmhPerSec));
      o.addProperty("stage3BurnSeconds", round(burnSeconds));
      int cooldownTicks = FxConfig.SPEC.isLoaded() ? (Integer)FxConfig.STAGE3_COOLDOWN.get() : 600;
      o.addProperty("stage3CooldownSeconds", round(cooldownTicks / 20.0));
      o.addProperty("stage3FinalKmh", round(stage3FinalKmh));
      o.addProperty("brakeConstantKmh", 100.0);
      o.addProperty("marqueePerKmh", 500.0);
      o.addProperty("flowPerKmh", 1500.0);
      return o.toString();
   }

   private static double round(double value) {
      return round(value, 3);
   }

   private static double round(double value, int decimals) {
      double scale = Math.pow(10.0, decimals);
      return Math.round(value * scale) / scale;
   }
}
