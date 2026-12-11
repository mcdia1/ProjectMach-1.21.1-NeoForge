package dev.local.elytraflightfx.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

public final class DhTuning {
   private static boolean initialised;
   private static boolean available;
   private static Object overdrawEntry;
   private static Object caveCullingEntry;
   private static Object transparencyEntry;
   private static Object ditherFadeEntry;
   private static Object vanillaFadeEntry;
   private static Object lodOnlyEntry;
   private static Object fastMovementEntry;
   private static Object savedOverdraw;
   private static Object savedCaveCulling;
   private static Object savedTransparency;
   private static Object savedDitherFade;
   private static Object savedVanillaFade;
   private static Object savedLodOnly;
   private static boolean lowered;
   private static boolean loggedOnce;
   private static final Path BACKUP_FILE = FMLPaths.CONFIGDIR.get().resolve("projectmach-dh-original.txt");
   private static boolean fastMovementTouched;
   private static Object savedFastMovement;
   private static boolean overdrawTouched;
   private static float appliedOverdraw = Float.NaN;
   private static boolean ditherFadeTouched;
   private static Boolean appliedDitherFade;

   private DhTuning() {
   }

   public static void setLowOverdraw(boolean low) {
      if (low != lowered) {
         if (!init()) {
            if (!loggedOnce) {
               loggedOnce = true;
               MachProbe.event("dh_tuning", "unavailable");
            }
         } else {
            try {
               if (low) {
                  savedOverdraw = entryGet(overdrawEntry);
                  entrySet(overdrawEntry, 0.0F);
                  lowered = true;
                  MachProbe.event("dh_tuning", "low overdraw " + savedOverdraw + " -> " + entryGet(overdrawEntry));
               } else {
                  entrySet(overdrawEntry, savedOverdraw);
                  lowered = false;
                  MachProbe.event("dh_tuning", "restored " + entryGet(overdrawEntry));
               }
            } catch (Throwable var2) {
               MachProbe.event("dh_tuning", "failed " + var2.getClass().getSimpleName());
            }
         }
      }
   }

   private static Object entryGet(Object entry) {
      if (entry == null) {
         return null;
      } else {
         try {
            return entry.getClass().getMethod("get").invoke(entry);
         } catch (Throwable var2) {
            return null;
         }
      }
   }

   private static void entrySet(Object entry, Object value) {
      if (entry != null && value != null) {
         try {
            entry.getClass().getMethod("set", Object.class).invoke(entry, value);
         } catch (Throwable var3) {
         }
      }
   }

   private static Object enumConstant(String className, String name) {
      try {
         for (Object constant : Class.forName(className).getEnumConstants()) {
            if (constant.toString().equals(name)) {
               return constant;
            }
         }
      } catch (Throwable var6) {
      }

      return null;
   }

   public static void logDiagnostics() {
      if (!init()) {
         MachProbe.event("dh_diag", "unavailable");
      } else {
         try {
            StringBuilder sb = new StringBuilder();
            sb.append("overdraw=").append(entryGet(overdrawEntry));
            sb.append(" fast=").append(entryGet(fastMovementEntry));

            try {
               Class<?> delayed = Class.forName("com.seibel.distanthorizons.api.DhApi$Delayed");
               Object renderProxy = delayed.getField("renderProxy").get(null);
               Object nearClip = renderProxy.getClass().getMethod("getNearClipPlaneDistanceInBlocks", float.class).invoke(renderProxy, 1.0F);
               sb.append(" nearClip=").append(nearClip);
            } catch (Throwable var4) {
               sb.append(" nearClip=?");
            }

            MachProbe.event("dh_diag", sb.toString());
         } catch (Throwable var5) {
            MachProbe.event("dh_diag", "failed " + var5.getClass().getSimpleName());
         }
      }
   }

   public static void setOverdraw(float percent) {
      if (init()) {
         try {
            if (!overdrawTouched) {
               savedOverdraw = entryGet(overdrawEntry);
               overdrawTouched = true;
               writeBackupIfNeeded();
            }

            if (!Float.isNaN(appliedOverdraw) && Math.abs(appliedOverdraw - percent) < 0.05F) {
               return;
            }

            entrySet(overdrawEntry, percent);
            appliedOverdraw = percent;
            MachProbe.event("dh_overdraw", String.format("%.1f", percent));
         } catch (Throwable var2) {
         }
      }
   }

   public static void restoreOverdraw() {
      if (init()) {
         if (overdrawTouched) {
            try {
               entrySet(overdrawEntry, savedOverdraw);
               overdrawTouched = false;
               appliedOverdraw = Float.NaN;
               clearBackupIfRestored();
            } catch (Throwable var1) {
            }
         }
      }
   }

   public static void setDitherFade(boolean enabled) {
      if (init() && ditherFadeEntry != null) {
         if (appliedDitherFade == null || appliedDitherFade != enabled) {
            try {
               if (!ditherFadeTouched) {
                  savedDitherFade = entryGet(ditherFadeEntry);
                  ditherFadeTouched = true;
                  writeBackupIfNeeded();
               }

               entrySet(ditherFadeEntry, enabled);
               appliedDitherFade = enabled;
               MachProbe.event("dh_tuning", "ditherFade=" + enabled);
            } catch (Throwable var2) {
            }
         }
      }
   }

   public static void restoreDitherFade() {
      if (init() && ditherFadeTouched) {
         try {
            if (savedDitherFade != null) {
               entrySet(ditherFadeEntry, savedDitherFade);
            }
         } catch (Throwable var1) {
         }

         ditherFadeTouched = false;
         appliedDitherFade = null;
         clearBackupIfRestored();
      }
   }

   private static void writeBackupIfNeeded() {
      try {
         if (Files.exists(BACKUP_FILE)) {
            return;
         }

         Object overdraw = overdrawTouched ? savedOverdraw : entryGet(overdrawEntry);
         Object dither = ditherFadeTouched ? savedDitherFade : entryGet(ditherFadeEntry);
         Object fast = fastMovementTouched ? savedFastMovement : entryGet(fastMovementEntry);
         StringBuilder text = new StringBuilder();
         if (overdraw != null) {
            text.append("overdraw=").append(overdraw).append('\n');
         }

         if (dither != null) {
            text.append("ditherFade=").append(dither).append('\n');
         }

         if (fast != null) {
            text.append("fastMovement=").append(fast).append('\n');
         }

         Files.writeString(BACKUP_FILE, text.toString());
      } catch (Throwable var4) {
      }
   }

   private static void clearBackupIfRestored() {
      try {
         if (overdrawTouched || ditherFadeTouched || fastMovementTouched) {
            return;
         }

         Files.deleteIfExists(BACKUP_FILE);
      } catch (Throwable var1) {
      }
   }

   private static void recoverFromBackup() {
      try {
         if (!Files.exists(BACKUP_FILE)) {
            return;
         }

         List<String> lines = Files.readAllLines(BACKUP_FILE);
         boolean restored = false;

         for (String line : lines) {
            int eq = line.indexOf(61);
            if (eq > 0) {
               String key = line.substring(0, eq).trim();
               String value = line.substring(eq + 1).trim();

               try {
                  switch (key) {
                     case "overdraw":
                        entrySet(overdrawEntry, Float.parseFloat(value));
                        restored = true;
                        break;
                     case "ditherFade":
                        entrySet(ditherFadeEntry, Boolean.parseBoolean(value));
                        restored = true;
                        break;
                     case "fastMovement":
                        entrySet(fastMovementEntry, Boolean.parseBoolean(value));
                        restored = true;
                  }
               } catch (Throwable var9) {
               }
            }
         }

         Files.deleteIfExists(BACKUP_FILE);
         if (restored) {
            MachProbe.event("dh_tuning", "recovered original values after unclean exit");
         }
      } catch (Throwable var10) {
      }
   }

   public static void restoreAll() {
      restoreOverdraw();
      restoreDitherFade();
      restoreFastMovement();
      clearBackupIfRestored();
   }

   private static void restoreFastMovement() {
      if (fastMovementTouched) {
         try {
            if (savedFastMovement != null) {
               entrySet(fastMovementEntry, savedFastMovement);
            }
         } catch (Throwable var1) {
         }

         fastMovementTouched = false;
         savedFastMovement = null;
      }
   }

   private static void sanitizeStoredOverdraw() {
      try {
         if (entryGet(overdrawEntry) instanceof Float value && value > 1.0F) {
            entrySet(overdrawEntry, -1.0F);
            MachProbe.event("dh_tuning", "sanitized stored overdraw " + value + " -> -1 (auto)");
         }
      } catch (Throwable var2) {
      }
   }

   private static synchronized boolean init() {
      if (initialised) {
         return available;
      } else {
         initialised = true;

         try {
            if (!ModList.get().isLoaded("distanthorizons")) {
               return false;
            }

            Class<?> culling = Class.forName("com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Culling");
            overdrawEntry = culling.getField("overdrawPrevention").get(null);

            try {
               caveCullingEntry = culling.getField("enableCaveCulling").get(null);
            } catch (Throwable var8) {
               caveCullingEntry = null;
            }

            Class<?> quality = Class.forName("com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Quality");

            try {
               transparencyEntry = quality.getField("transparency").get(null);
            } catch (Throwable var7) {
               transparencyEntry = null;
            }

            try {
               ditherFadeEntry = quality.getField("ditherDhFade").get(null);
            } catch (Throwable var6) {
               ditherFadeEntry = null;
            }

            try {
               vanillaFadeEntry = quality.getField("vanillaFadeMode").get(null);
            } catch (Throwable var5) {
               vanillaFadeEntry = null;
            }

            try {
               Class<?> debugging = Class.forName("com.seibel.distanthorizons.core.config.Config$Client$Advanced$Debugging");
               lodOnlyEntry = debugging.getField("lodOnlyMode").get(null);
            } catch (Throwable var4) {
               lodOnlyEntry = null;
            }

            if (overdrawEntry == null) {
               return false;
            }

            sanitizeStoredOverdraw();
            available = true;

            try {
               fastMovementEntry = culling.getField("reduceOverdrawWithFastMovement").get(null);
               if (!fastMovementTouched) {
                  savedFastMovement = entryGet(fastMovementEntry);
                  fastMovementTouched = true;
                  writeBackupIfNeeded();
               }

               entrySet(fastMovementEntry, Boolean.TRUE);
               MachProbe.event("dh_tuning", "fastMovement=on");
            } catch (Throwable var3) {
            }

            recoverFromBackup();
         } catch (Throwable var9) {
            available = false;
            MachProbe.event("dh_tuning", "init_failed " + var9.getClass().getSimpleName());
         }

         return available;
      }
   }
}
