package dev.local.elytraflightfx;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FxPrefs {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("projectmach-preferences.json");
   private static final String[] FIELDS = new String[]{
      "hudEnglish", "uiStyle", "bindPanel", "bindBoost", "bindAutopilot", "bindSpeedLock", "bindCameraNear", "bindCameraFar"
   };
   private static volatile boolean writeFailed;

   private FxPrefs() {
   }

   private static String read(String field) {
      return switch (field) {
         case "hudEnglish" -> Boolean.toString((Boolean)FxConfig.HUD_ENGLISH.get());
         case "uiStyle" -> FxConfig.uiStyle().name();
         case "bindPanel" -> (String)FxConfig.BIND_PANEL.get();
         case "bindBoost" -> (String)FxConfig.BIND_BOOST.get();
         case "bindAutopilot" -> (String)FxConfig.BIND_AUTOPILOT.get();
         case "bindSpeedLock" -> (String)FxConfig.BIND_SPEED_LOCK.get();
         case "bindCameraNear" -> (String)FxConfig.BIND_CAM_NEAR.get();
         case "bindCameraFar" -> (String)FxConfig.BIND_CAM_FAR.get();
         default -> "";
      };
   }

   private static boolean apply(String field, String value) {
      if (value == null) {
         return false;
      } else {
         String current = read(field);
         if (Objects.equals(current, value)) {
            return false;
         } else {
            boolean ok;
            switch (field) {
               case "hudEnglish":
                  ok = FxConfig.setValue(FxConfig.HUD_ENGLISH, Boolean.parseBoolean(value));
                  break;
               case "uiStyle":
                  FxConfig.UiStyle style;
                  try {
                     style = FxConfig.UiStyle.valueOf(value);
                  } catch (IllegalArgumentException var8) {
                     return false;
                  }

                  ok = FxConfig.setValue(FxConfig.UI_STYLE, style);
                  break;
               case "bindPanel":
                  ok = FxConfig.setValue(FxConfig.BIND_PANEL, value);
                  break;
               case "bindBoost":
                  ok = FxConfig.setValue(FxConfig.BIND_BOOST, value);
                  break;
               case "bindAutopilot":
                  ok = FxConfig.setValue(FxConfig.BIND_AUTOPILOT, value);
                  break;
               case "bindSpeedLock":
                  ok = FxConfig.setValue(FxConfig.BIND_SPEED_LOCK, value);
                  break;
               case "bindCameraNear":
                  ok = FxConfig.setValue(FxConfig.BIND_CAM_NEAR, value);
                  break;
               case "bindCameraFar":
                  ok = FxConfig.setValue(FxConfig.BIND_CAM_FAR, value);
                  break;
               default:
                  return false;
            }

            if (!ok) {
               writeFailed = true;
               return false;
            } else {
               LOG.info("[projectmach] preference restored: {} {} -> {}", new Object[]{field, current, value});
               return true;
            }
         }
      }
   }

   private static JsonObject loadFile() {
      try {
         if (!Files.exists(FILE)) {
            return null;
         } else {
            JsonElement parsed = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8));
            return parsed != null && parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
         }
      } catch (Throwable var1) {
         LOG.warn("[projectmach] could not read {}: {}", FILE, var1.toString());
         return null;
      }
   }

   private static boolean saveFile(JsonObject data) {
      try {
         Files.createDirectories(FILE.getParent());
         Files.writeString(FILE, GSON.toJson(data), StandardCharsets.UTF_8);
         return true;
      } catch (Throwable var2) {
         writeFailed = true;
         LOG.warn("[projectmach] could not write {}: {}", FILE, var2.toString());
         return false;
      }
   }

   public static boolean restore() {
      if (!FxConfig.SPEC.isLoaded()) {
         return true;
      } else {
         writeFailed = false;
         JsonObject data = loadFile();
         if (data == null) {
            return captureAll();
         } else {
            boolean changed = false;

            for (String field : FIELDS) {
               if (data.has(field)) {
                  changed |= apply(field, data.get(field).getAsString());
               }
            }

            if (changed) {
               if (!FxConfig.saveClient()) {
                  writeFailed = true;
               }

               LOG.info("[projectmach] client preferences were corrected away by Forge, restored from {}", FILE);
            }

            return !writeFailed;
         }
      }
   }

   public static boolean captureAll() {
      if (!FxConfig.SPEC.isLoaded()) {
         return true;
      } else {
         JsonObject data = new JsonObject();

         for (String field : FIELDS) {
            data.addProperty(field, read(field));
         }

         return saveFile(data);
      }
   }

   public static boolean capture(String field) {
      if (!FxConfig.SPEC.isLoaded()) {
         return true;
      } else {
         JsonObject data = loadFile();
         if (data == null) {
            return captureAll();
         } else {
            data.addProperty(field, read(field));
            return saveFile(data);
         }
      }
   }
}
