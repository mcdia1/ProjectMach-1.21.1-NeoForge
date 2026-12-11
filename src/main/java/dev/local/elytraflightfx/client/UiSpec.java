package dev.local.elytraflightfx.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import net.neoforged.fml.loading.FMLPaths;

public final class UiSpec {
   private static List<UiSpec.Element> elements = new ArrayList<>();
   private static final int SPEC_VERSION = 2;
   private static final List<float[]> BASE = new ArrayList<>();
   private static float appliedOffsetX = 0.0F;
   private static float appliedOffsetY = 0.0F;
   private static Path path;
   private static long lastCheck;
   private static long lastModified = -1L;

   private UiSpec() {
   }

   public static Path path() {
      if (path == null) {
         path = FMLPaths.CONFIGDIR.get().resolve("projectmach-ui.json");
      }

      return path;
   }

   public static void tickReload() {
      long now = System.currentTimeMillis();
      if (now - lastCheck >= 500L) {
         lastCheck = now;

         try {
            Path file = path();
            if (!Files.exists(file)) {
               defaults();
               return;
            }

            long modified = Files.getLastModifiedTime(file).toMillis();
            if (modified == lastModified) {
               return;
            }

            lastModified = modified;
            parse(Files.readString(file, StandardCharsets.UTF_8));
         } catch (IOException var5) {
         }
      }
   }

   public static List<UiSpec.Element> elements() {
      return elements;
   }

   public static void ensureLoaded() {
      if (elements.isEmpty()) {
         lastCheck = 0L;
         lastModified = -1L;
         tickReload();
      }
   }

   public static void saveNow() {
      Path file = path();

      try {
         if (!Files.exists(file)) {
            save();
            return;
         }

         JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
         JsonArray array = root.getAsJsonArray("elements");
         if (array == null) {
            save();
            return;
         }

         int count = Math.min(array.size(), elements.size());

         for (int i = 0; i < count; i++) {
            JsonObject object = array.get(i).getAsJsonObject();
            UiSpec.Element element = elements.get(i);
            object.addProperty("marginX", element.marginX);
            object.addProperty("marginY", element.marginY);
            object.addProperty("size", element.size);
            object.addProperty("visible", element.visible);
         }

         Files.writeString(file, root.toString(), StandardCharsets.UTF_8);
         lastModified = Files.getLastModifiedTime(file).toMillis();
      } catch (Throwable var7) {
         save();
      }
   }

   private static void defaults() {
      if (!writeBundledDefault()) {
         fallbackDefaults();
         save();
      }
   }

   private static boolean writeBundledDefault() {
      try {
         boolean var3;
         try (InputStream in = UiSpec.class.getResourceAsStream("/projectmach-ui-default.json")) {
            if (in == null) {
               return false;
            }

            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            List<UiSpec.Element> parsed = parseElements(text);
            if (parsed != null && !parsed.isEmpty() && hasCurrentWidgets(parsed)) {
               Files.writeString(path(), text, StandardCharsets.UTF_8);
               lastModified = Files.getLastModifiedTime(path()).toMillis();
               elements = parsed;
               captureBase();
               return true;
            }

            var3 = false;
         }

         return var3;
      } catch (Throwable var6) {
         return false;
      }
   }

   private static void fallbackDefaults() {
      elements = new ArrayList<>();
      UiSpec.Element speed = new UiSpec.Element();
      speed.bind = "speed.kmh";
      speed.size = 12.8F;
      speed.anchor = "CENTER";
      speed.marginX = -230.0F;
      speed.marginY = 86.0F;
      speed.align = "right";
      elements.add(speed);
      UiSpec.Element unit = new UiSpec.Element();
      unit.text = "km/h";
      unit.size = 6.4F;
      unit.anchor = "CENTER";
      unit.marginX = -160.0F;
      unit.marginY = 96.0F;
      elements.add(unit);
      UiSpec.Element mach = new UiSpec.Element();
      mach.bind = "speed.mach";
      mach.size = 6.4F;
      mach.anchor = "CENTER";
      mach.marginX = -230.0F;
      mach.marginY = 108.0F;
      mach.align = "right";
      mach.color = -6305560;
      elements.add(mach);
      UiSpec.Element altitude = new UiSpec.Element();
      altitude.bind = "altitude";
      altitude.size = 12.8F;
      altitude.anchor = "CENTER";
      altitude.marginX = 230.0F;
      altitude.marginY = 86.0F;
      elements.add(altitude);
      UiSpec.Element meter = new UiSpec.Element();
      meter.text = "m";
      meter.size = 7.2F;
      meter.anchor = "CENTER";
      meter.marginX = 290.0F;
      meter.marginY = 96.0F;
      elements.add(meter);
      captureBase();
   }

   private static void save() {
      try {
         JsonObject root = new JsonObject();
         root.addProperty("version", 2);
         JsonArray array = new JsonArray();

         for (UiSpec.Element e : elements) {
            JsonObject o = new JsonObject();
            o.addProperty("type", e.type);
            o.addProperty("bind", e.bind);
            o.addProperty("text", e.text);
            o.addProperty("font", e.font);
            o.addProperty("size", e.size);
            o.addProperty("anchor", e.anchor);
            o.addProperty("marginX", e.marginX);
            o.addProperty("marginY", e.marginY);
            o.addProperty("align", e.align);
            o.addProperty("color", e.color);
            o.addProperty("width", e.width);
            o.addProperty("visible", e.visible);
            o.addProperty("suffix", e.suffix);
            o.addProperty("suffixSize", e.suffixSize);
            o.addProperty("suffixColor", e.suffixColor);
            o.addProperty("effect", e.effect);
            o.addProperty("effectThreshold", e.effectThreshold);
            o.addProperty("effectSpeedScale", e.effectSpeedScale);
            o.addProperty("name", e.name);
            o.addProperty("ringThickness", e.ringThickness);
            o.addProperty("ringRadius", e.ringRadius);
            o.addProperty("ringSpeed", e.ringSpeed);
            o.addProperty("ringTail", e.ringTail);
            o.addProperty("ringColor", e.ringColor);
            o.addProperty("dashCount", e.dashCount);
            o.addProperty("shape", e.shape);
            array.add(o);
         }

         root.add("elements", array);
         Files.writeString(path(), root.toString(), StandardCharsets.UTF_8);
         lastModified = Files.getLastModifiedTime(path()).toMillis();
      } catch (IOException var5) {
      }
   }

   private static void parse(String json) {
      List<UiSpec.Element> parsed;
      try {
         parsed = parseElements(json);
      } catch (RuntimeException var3) {
         backupLegacySpec();
         defaults();
         MachProbe.event("hud_spec_reset", "unparseable spec replaced, backup kept");
         return;
      }

      elements = parsed;
      captureBase();
      if (!hasCurrentWidgets(parsed)) {
         backupLegacySpec();
         defaults();
         MachProbe.event("hud_spec_reset", "legacy spec replaced, backup kept");
      }
   }

   private static List<UiSpec.Element> parseElements(String json) {
      JsonArray array = JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("elements");
      List<UiSpec.Element> parsed = new ArrayList<>();

      for (int i = 0; i < array.size(); i++) {
         JsonObject o = array.get(i).getAsJsonObject();
         UiSpec.Element e = new UiSpec.Element();
         if (o.has("type")) {
            e.type = o.get("type").getAsString();
         }

         if (o.has("name")) {
            e.name = o.get("name").getAsString();
         }

         if (o.has("bind")) {
            e.bind = o.get("bind").getAsString();
         }

         if (o.has("text")) {
            e.text = o.get("text").getAsString();
         }

         if (o.has("font")) {
            e.font = o.get("font").getAsString();
         }

         if (o.has("size")) {
            e.size = o.get("size").getAsFloat();
         }

         if (o.has("anchor")) {
            e.anchor = o.get("anchor").getAsString();
         }

         if (o.has("marginX")) {
            e.marginX = o.get("marginX").getAsFloat();
         }

         if (o.has("marginY")) {
            e.marginY = o.get("marginY").getAsFloat();
         }

         if (o.has("align")) {
            e.align = o.get("align").getAsString();
         }

         if (o.has("color")) {
            e.color = o.get("color").getAsInt();
         }

         if (o.has("width")) {
            e.width = o.get("width").getAsFloat();
         }

         if (o.has("visible")) {
            e.visible = o.get("visible").getAsBoolean();
         }

         if (o.has("suffix")) {
            e.suffix = o.get("suffix").getAsString();
         }

         if (o.has("suffixSize")) {
            e.suffixSize = o.get("suffixSize").getAsFloat();
         }

         if (o.has("suffixColor")) {
            e.suffixColor = o.get("suffixColor").getAsInt();
         }

         if (o.has("suffixOffsetX")) {
            e.suffixOffsetX = o.get("suffixOffsetX").getAsFloat();
         }

         if (o.has("suffixOffsetY")) {
            e.suffixOffsetY = o.get("suffixOffsetY").getAsFloat();
         }

         if (o.has("gradientTop")) {
            e.gradientTop = o.get("gradientTop").getAsInt();
         }

         if (o.has("gradientBottom")) {
            e.gradientBottom = o.get("gradientBottom").getAsInt();
         }

         if (o.has("borderColor")) {
            e.borderColor = o.get("borderColor").getAsInt();
         }

         if (o.has("borderWidth")) {
            e.borderWidth = o.get("borderWidth").getAsFloat();
         }

         if (o.has("glowColor")) {
            e.glowColor = o.get("glowColor").getAsInt();
         }

         if (o.has("glowRadius")) {
            e.glowRadius = o.get("glowRadius").getAsFloat();
         }

         if (o.has("pulse")) {
            e.pulse = o.get("pulse").getAsBoolean();
         }

         if (o.has("pulseSpeed")) {
            e.pulseSpeed = o.get("pulseSpeed").getAsFloat();
         }

         if (o.has("gradientMid")) {
            e.gradientMid = o.get("gradientMid").getAsInt();
         }

         if (o.has("shimmer")) {
            e.shimmer = o.get("shimmer").getAsBoolean();
         }

         if (o.has("shimmerSpeed")) {
            e.shimmerSpeed = o.get("shimmerSpeed").getAsFloat();
         }

         if (o.has("effect")) {
            e.effect = o.get("effect").getAsString();
         }

         if (o.has("bakeTag")) {
            e.bakeTag = o.get("bakeTag").getAsString();
         }

         if (o.has("ringThickness")) {
            e.ringThickness = o.get("ringThickness").getAsFloat();
         }

         if (o.has("ringAlpha")) {
            e.ringAlpha = o.get("ringAlpha").getAsFloat();
         }

         if (o.has("ringRadius")) {
            e.ringRadius = o.get("ringRadius").getAsFloat();
         }

         if (o.has("ringSpeed")) {
            e.ringSpeed = o.get("ringSpeed").getAsFloat();
         }

         if (o.has("ringTail")) {
            e.ringTail = o.get("ringTail").getAsFloat();
         }

         if (o.has("ringColor")) {
            e.ringColor = o.get("ringColor").getAsInt();
         }

         if (o.has("dashCount")) {
            e.dashCount = o.get("dashCount").getAsFloat();
         }

         if (o.has("shape")) {
            e.shape = o.get("shape").getAsString();
         }

         if (o.has("ringDebug")) {
            e.ringDebug = o.get("ringDebug").getAsFloat();
         }

         if (o.has("fillColor")) {
            e.fillColor = o.get("fillColor").getAsInt();
         }

         if (o.has("strokeColor")) {
            e.strokeColor = o.get("strokeColor").getAsInt();
         }

         if (o.has("glowColor")) {
            e.glowColor = o.get("glowColor").getAsInt();
         }

         if (o.has("strokeThickness")) {
            e.strokeThickness = o.get("strokeThickness").getAsFloat();
         }

         if (o.has("glowWidth")) {
            e.glowWidth = o.get("glowWidth").getAsFloat();
         }

         if (o.has("progress")) {
            e.progress = o.get("progress").getAsFloat();
         }

         if (o.has("progressBind")) {
            e.progressBind = o.get("progressBind").getAsString();
         }

         if (o.has("progressMax")) {
            e.progressMax = o.get("progressMax").getAsFloat();
         }

         if (o.has("sweepAmount")) {
            e.sweepAmount = o.get("sweepAmount").getAsFloat();
         }

         if (o.has("effectThreshold")) {
            e.effectThreshold = o.get("effectThreshold").getAsFloat();
         }

         if (o.has("effectSpeedScale")) {
            e.effectSpeedScale = o.get("effectSpeedScale").getAsFloat();
         }

         parsed.add(e);
      }

      return parsed;
   }

   private static boolean hasCurrentWidgets(List<UiSpec.Element> parsed) {
      boolean speed = false;
      boolean altitude = false;
      boolean stick = false;
      boolean fuel = false;
      boolean attitude = false;
      boolean odBar = false;

      for (UiSpec.Element e : parsed) {
         if ("speed.kmh".equals(e.bind)) {
            speed = true;
         } else if ("altitude.radar".equals(e.bind)) {
            altitude = true;
         } else if ("stick".equals(e.name)) {
            stick = true;
         } else if ("fuel".equals(e.name)) {
            fuel = true;
         } else if ("attitude".equals(e.name)) {
            attitude = true;
         } else if ("od_bar".equals(e.name) || "od".equals(e.type)) {
            odBar = true;
         }
      }

      return speed && altitude && stick && fuel && attitude && odBar;
   }

   private static void backupLegacySpec() {
      try {
         Path file = path();
         if (Files.exists(file)) {
            Files.copy(file, file.resolveSibling("projectmach-ui.legacy.json"), StandardCopyOption.REPLACE_EXISTING);
         }
      } catch (Throwable var1) {
      }
   }

   private static void captureBase() {
      BASE.clear();

      for (UiSpec.Element e : elements) {
         BASE.add(
            new float[]{
               e.marginX,
               e.marginY,
               e.size,
               e.width,
               e.suffixSize,
               e.suffixOffsetX,
               e.suffixOffsetY,
               e.ringRadius,
               e.ringThickness,
               e.strokeThickness,
               e.glowRadius,
               e.glowWidth
            }
         );
      }

      appliedOffsetX = 0.0F;
      appliedOffsetY = 0.0F;
   }

   public static void applyOffset(float dx, float dy) {
      if (!BASE.isEmpty()) {
         if (!(Math.abs(dx - appliedOffsetX) < 0.001F) || !(Math.abs(dy - appliedOffsetY) < 0.001F)) {
            appliedOffsetX = dx;
            appliedOffsetY = dy;
            int count = Math.min(BASE.size(), elements.size());

            for (int i = 0; i < count; i++) {
               UiSpec.Element e = elements.get(i);
               float[] base = BASE.get(i);
               e.marginX = base[0] + dx;
               e.marginY = base[1] + dy;
            }
         }
      }
   }

   public static final class Element {
      public String type = "text";
      public String name = "";
      public String bind = "";
      public String text = "";
      public String font = "michroma";
      public float size = 12.8F;
      public String anchor = "CENTER";
      public float marginX;
      public float marginY;
      public String align = "left";
      public int color = -1510657;
      public float width = 60.0F;
      public boolean visible = true;
      public String suffix = "";
      public float suffixSize = 6.4F;
      public int suffixColor = -6305560;
      public float suffixOffsetX = 3.0F;
      public float suffixOffsetY = 0.0F;
      public int gradientTop = 0;
      public int gradientBottom = 0;
      public int borderColor = 0;
      public float borderWidth = 0.0F;
      public int glowColor = 0;
      public float glowRadius = 0.0F;
      public boolean pulse = false;
      public float pulseSpeed = 2.0F;
      public int gradientMid = 0;
      public boolean shimmer = false;
      public float shimmerSpeed = 1.0F;
      public String effect = "";
      public String bakeTag = "v2";
      public float ringThickness = 1.4F;
      public float ringAlpha = 0.09F;
      public float ringRadius = 12.0F;
      public float ringSpeed = 0.35F;
      public float ringTail = 0.2F;
      public int ringColor = -1;
      public float dashCount = 2.0F;
      public String shape = "diamond";
      public float ringDebug = 0.0F;
      public int fillColor = 1140850688;
      public int strokeColor = 1442840575;
      public float strokeThickness = 1.5F;
      public float glowWidth = 0.0F;
      public float progress = 1.0F;
      public String progressBind = "";
      public float progressMax = 1000.0F;
      public float sweepAmount = 0.0F;
      public float effectThreshold = 1000.0F;
      public float effectSpeedScale = 1.0F;
   }
}
