package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants.Type;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.loading.FMLPaths;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class EffectOffsets {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   public static final List<EffectOffsets.Entry> EFFECTS = List.of(
      new EffectOffsets.Entry("afterburner", "加力尾焰", "Afterburner plume"),
      new EffectOffsets.Entry("thruster", "喷气背包", "Jetpack"),
      new EffectOffsets.Entry("airflow", "超音速气流", "Supersonic airflow"),
      new EffectOffsets.Entry("vapour", "音爆云", "Condensation cloud"),
      new EffectOffsets.Entry("contrail", "航迹云", "Contrail"),
      new EffectOffsets.Entry("odmeteor", "OD 流星", "OD meteor"),
      new EffectOffsets.Entry("orb", "蓄力光球", "Charge orbs")
   );
   public static final KeyMapping WHEEL_KEY = new KeyMapping("key.projectmach.effect_wheel_y", Type.KEYSYM, 89, "key.categories.projectmach");
   public static final KeyMapping RESET_KEY = new KeyMapping("key.projectmach.effect_reset", Type.KEYSYM, 261, "key.categories.projectmach");
   private static final Map<String, double[]> VALUES = new LinkedHashMap<>();
   private static final double STEP = 0.02;
   private static final double FINE = 0.005;
   private static final double SCALE_STEP = 0.05;
   private static final double SCALE_FINE = 0.01;
   private static final double SCALE_MIN = 0.06;
   private static final double SCALE_MAX = 2.5;
   private static final double METEOR_SCALE_MIN = 0.05;
   private static final double METEOR_SCALE_MAX = 6.0;
   private static final double METEOR_SCALE_STEP = 0.1;
   private static final double METEOR_SCALE_FINE = 0.02;
   private static final double LENGTH_STEP = 0.05;
   private static final double LENGTH_FINE = 0.01;
   private static final double LENGTH_MIN = 0.25;
   private static final double LENGTH_MAX = 3.0;
   private static final double THRUSTER_DEFAULT_SCALE = 0.85;
   private static final double AFTERBURNER_DEFAULT_SCALE = 0.292;
   private static final double METEOR_DEFAULT_SCALE = 0.402;
   private static final double SPACING_STEP = 0.02;
   private static final double SPACING_FINE = 0.005;
   private static final double SPACING_MIN = 0.0;
   private static final double SPACING_MAX = 2.5;
   private static final double[] JETPACK_SHELL = new double[]{-0.011, 0.776, 0.109};
   private static final double[] JETPACK_PLUME = new double[]{-0.011, 0.545, 0.34};
   private static final double JETPACK_SPACING = 0.949;
   private static final double[] AIRFLOW_DEFAULT = new double[]{0.0, 0.872, -0.257};
   private static final double[] VAPOUR_DEFAULT = new double[]{0.0, 0.0, -0.607};
   private static Path file;
   private static boolean loaded;
   private static boolean editing;
   private static long previewUntil;
   private static String current = "afterburner";
   private static boolean dirty;
   private static final long PREVIEW_MS = 15000L;
   public static final double COMPONENT_MIN = -8.0;
   public static final double COMPONENT_MAX = 8.0;
   private static final Map<Integer, Boolean> WAS_DOWN;
   private static final String LAYOUT_MARKER = "# layout 2: x lateral, y towards the head, z out of the back";

   private static boolean meteor(String id) {
      return "odmeteor".equals(id);
   }

   private static double scaleMin(String id) {
      return meteor(id) ? 0.05 : 0.06;
   }

   private static double scaleMax(String id) {
      return meteor(id) ? 6.0 : 2.5;
   }

   static Vec3 defaultShellOffset() {
      return new Vec3(JETPACK_SHELL[0], JETPACK_SHELL[1], JETPACK_SHELL[2]);
   }

   private static double[] fresh(String id) {
      double[] v = new double[]{0.0, 0.0, 0.0, defaultScale(id), 1.0, defaultSpacing(id)};
      if ("thruster".equals(id)) {
         v[0] = JETPACK_SHELL[0];
         v[1] = JETPACK_SHELL[1];
         v[2] = JETPACK_SHELL[2];
      } else if ("afterburner".equals(id)) {
         v[0] = JETPACK_PLUME[0];
         v[1] = JETPACK_PLUME[1];
         v[2] = JETPACK_PLUME[2];
      } else if ("airflow".equals(id)) {
         v[0] = AIRFLOW_DEFAULT[0];
         v[1] = AIRFLOW_DEFAULT[1];
         v[2] = AIRFLOW_DEFAULT[2];
      } else if ("vapour".equals(id)) {
         v[0] = VAPOUR_DEFAULT[0];
         v[1] = VAPOUR_DEFAULT[1];
         v[2] = VAPOUR_DEFAULT[2];
      }

      return v;
   }

   private static double defaultScale(String id) {
      return switch (id) {
         case "thruster" -> 0.85;
         case "afterburner" -> 0.292;
         case "odmeteor" -> 0.402;
         default -> 1.0;
      };
   }

   private static double defaultSpacing(String id) {
      return "afterburner".equals(id) ? 0.949 : 0.0;
   }

   public static boolean scalable(String id) {
      return "thruster".equals(id) || "afterburner".equals(id) || "odmeteor".equals(id);
   }

   public static boolean lengthAdjustable(String id) {
      return "afterburner".equals(id);
   }

   private static double lengthMin(String id) {
      return meteor(id) ? 0.05 : 0.25;
   }

   private static double lengthMax(String id) {
      return meteor(id) ? 8.0 : 3.0;
   }

   public static boolean spacingAdjustable(String id) {
      return "afterburner".equals(id);
   }

   public static double spacing(String id) {
      double[] v = values(id);
      return Math.max(0.0, Math.min(2.5, v[5]));
   }

   public static double scale(String id) {
      double[] v = values(id);
      return Math.max(scaleMin(id), Math.min(scaleMax(id), v[3]));
   }

   public static double length(String id) {
      double[] v = values(id);
      return Math.max(lengthMin(id), Math.min(lengthMax(id), v[4]));
   }

   public static void registerKey(RegisterKeyMappingsEvent event) {
      event.register(WHEEL_KEY);
      event.register(RESET_KEY);
   }

   public static void openWheel() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         if (CoreGate.allowPanel()) {
            mc.setScreen(new EffectWheelScreen());
         }
      }
   }

   public static boolean previewHeld() {
      return false;
   }

   public static void select(String id) {
      current = id;
      editing = true;
   }

   public static String currentId() {
      return current;
   }

   public static double component(String id, int index) {
      double[] v = values(id);
      return index >= 0 && index <= 5 ? v[index] : 0.0;
   }

   public static double componentMin(String id, int index) {
      return switch (index) {
         case 3 -> scaleMin(id);
         case 4 -> lengthMin(id);
         case 5 -> 0.0;
         default -> -8.0;
      };
   }

   public static double componentMax(String id, int index) {
      return switch (index) {
         case 3 -> scaleMax(id);
         case 4 -> lengthMax(id);
         case 5 -> 2.5;
         default -> 8.0;
      };
   }

   public static double componentDefault(String id, int index) {
      double[] d = fresh(id);
      return index >= 0 && index <= 5 ? d[index] : 0.0;
   }

   public static void setComponent(String id, int index, double value) {
      if (index >= 0 && index <= 5) {
         double[] v = values(id);
         v[index] = Math.max(componentMin(id, index), Math.min(componentMax(id, index), value));
         dirty = true;
      }
   }

   public static void flush() {
      if (dirty) {
         dirty = false;
         save();
      }
   }

   public static boolean editing() {
      return editing;
   }

   public static Vec3 raw(String id) {
      double[] v = values(id);
      return new Vec3(v[0], v[1], v[2]);
   }

   public static Vec3 worldOffset(LocalPlayer player, String id) {
      Vec3 local = raw(id);
      if (local.lengthSqr() < 1.0E-8 || player == null) {
         return Vec3.ZERO;
      } else {
         return EffectSpace.active(player) ? EffectSpace.toWorld(EffectSpace.rotation(), local) : EffectAnchor.local(player, local);
      }
   }

   private static double[] values(String id) {
      ensureLoaded();
      return VALUES.computeIfAbsent(id, EffectOffsets::fresh);
   }

   public static String zhName(String id) {
      for (EffectOffsets.Entry entry : EFFECTS) {
         if (entry.id().equals(id)) {
            return entry.zh();
         }
      }

      return id;
   }

   public static void reset(String id) {
      double[] v = values(id);
      double[] defaults = fresh(id);
      System.arraycopy(defaults, 0, v, 0, defaults.length);
      save();
      announce(Minecraft.getInstance(), zhName(id) + (scalable(id) ? "：位置、大小与长度已回到默认" : "：位置已归零"));
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player != null && mc.level != null && mc.options != null) {
            if (WHEEL_KEY.consumeClick() && mc.screen == null) {
               openWheel();
            }

            if (mc.screen == null) {
               while (RESET_KEY.consumeClick()) {
                  reset(current);
               }

               if (editing) {
                  long window = mc.getWindow().getWindow();
                  boolean fine = isDown(window, 340) || isDown(window, 344);
                  double step = fine ? 0.005 : 0.02;
                  double[] v = values(current);
                  boolean moved = false;
                  if (isDown(window, 263)) {
                     v[0] -= step;
                     moved = true;
                  }

                  if (isDown(window, 262)) {
                     v[0] += step;
                     moved = true;
                  }

                  if (isDown(window, 266)) {
                     v[1] += step;
                     moved = true;
                  }

                  if (isDown(window, 267)) {
                     v[1] -= step;
                     moved = true;
                  }

                  if (isDown(window, 265)) {
                     v[2] += step;
                     moved = true;
                  }

                  if (isDown(window, 264)) {
                     v[2] -= step;
                     moved = true;
                  }

                  if (scalable(current)) {
                     double sizeStep = meteor(current) ? (fine ? 0.02 : 0.1) : (fine ? 0.01 : 0.05);
                     if (isDown(window, 44)) {
                        v[3] = Math.max(scaleMin(current), v[3] - sizeStep);
                        moved = true;
                     }

                     if (isDown(window, 46)) {
                        v[3] = Math.min(scaleMax(current), v[3] + sizeStep);
                        moved = true;
                     }
                  }

                  if (lengthAdjustable(current)) {
                     double lengthStep = fine ? 0.01 : 0.05;
                     if (isDown(window, 91)) {
                        v[4] = Math.max(lengthMin(current), v[4] - lengthStep);
                        moved = true;
                     }

                     if (isDown(window, 93)) {
                        v[4] = Math.min(lengthMax(current), v[4] + lengthStep);
                        moved = true;
                     }
                  }

                  if (spacingAdjustable(current)) {
                     double gapStep = fine ? 0.005 : 0.02;
                     if (isDown(window, 59)) {
                        v[5] = Math.max(0.0, v[5] - gapStep);
                        moved = true;
                     }

                     if (isDown(window, 39)) {
                        v[5] = Math.min(2.5, v[5] + gapStep);
                        moved = true;
                     }
                  }

                  if (pressed(window, 257)) {
                     save();
                     announce(
                        mc,
                        zhName(current)
                           + " saved  X="
                           + f(v[0])
                           + "  Y="
                           + f(v[1])
                           + "  Z="
                           + f(v[2])
                           + (scalable(current) ? "  大小=" + String.format(Locale.ROOT, "%.2f", v[3]) : "")
                           + (lengthAdjustable(current) ? "  长度=" + String.format(Locale.ROOT, "%.2f", v[4]) : "")
                           + (spacingAdjustable(current) ? "  间距=" + String.format(Locale.ROOT, "%.2f", v[5]) : "")
                     );
                     LOG.info(
                        "[projectmach] effect offset {} saved: x={} y={} z={} scale={} length={} spacing={}",
                        new Object[]{
                           current,
                           f(v[0]),
                           f(v[1]),
                           f(v[2]),
                           String.format(Locale.ROOT, "%.2f", v[3]),
                           String.format(Locale.ROOT, "%.2f", v[4]),
                           String.format(Locale.ROOT, "%.2f", v[5])
                        }
                     );
                  }

                  if (pressed(window, 298)) {
                     editing = false;
                     save();
                     announce(mc, "位置编辑已关闭");
                  }

                  if (moved) {
                     dirty = true;
                  }

                  if (moved || player.tickCount % 10 == 0) {
                     mc.gui
                        .setOverlayMessage(
                           Component.literal(
                              "「"
                                 + zhName(current)
                                 + "」 X "
                                 + f(v[0])
                                 + "   Y "
                                 + f(v[1])
                                 + "   Z "
                                 + f(v[2])
                                 + (scalable(current) ? "   大小 " + String.format(Locale.ROOT, "%.2f", v[3]) : "")
                                 + (lengthAdjustable(current) ? "   长度 " + String.format(Locale.ROOT, "%.2f", v[4]) : "")
                                 + (spacingAdjustable(current) ? "   间距 " + String.format(Locale.ROOT, "%.2f", v[5]) : "")
                                 + "   [Enter 保存 / Delete 归零 / F9 退出]"
                           ),
                           false
                        );
                  }

                  if (dirty && player.tickCount % 20 == 0) {
                     save();
                     dirty = false;
                  }
               }
            }
         } else {
            editing = false;
         }
      }
   }

   private static boolean isDown(long window, int key) {
      return GLFW.glfwGetKey(window, key) == 1;
   }

   private static boolean pressed(long window, int key) {
      boolean down = isDown(window, key);
      boolean was = WAS_DOWN.getOrDefault(key, false);
      WAS_DOWN.put(key, down);
      return down && !was;
   }

   private static void announce(Minecraft mc, String text) {
      if (mc.player != null) {
         mc.player.displayClientMessage(Component.literal(text), false);
      }
   }

   private static String f(double value) {
      return String.format(Locale.ROOT, "%+.2f", value);
   }

   private static void ensureLoaded() {
      if (!loaded) {
         loaded = true;

         try {
            file = FMLPaths.CONFIGDIR.get().resolve("projectmach-effect-offsets.txt");
            if (Files.exists(file)) {
               boolean layout2 = false;

               for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                  if (line.startsWith("#")) {
                     layout2 = layout2 || line.contains("layout 2");
                  } else {
                     int eq = line.indexOf(61);
                     if (eq > 0) {
                        String id = line.substring(0, eq).trim();
                        String[] parts = line.substring(eq + 1).split(",");
                        if (parts.length >= 3 && parts.length <= 6) {
                           double[] v = VALUES.computeIfAbsent(id, EffectOffsets::fresh);
                           v[0] = Double.parseDouble(parts[0].trim());
                           v[1] = Double.parseDouble(parts[1].trim());
                           v[2] = Double.parseDouble(parts[2].trim());
                           if (parts.length >= 4) {
                              v[3] = Double.parseDouble(parts[3].trim());
                           }

                           if (parts.length >= 5) {
                              v[4] = Double.parseDouble(parts[4].trim());
                           }

                           if (parts.length >= 6) {
                              v[5] = Double.parseDouble(parts[5].trim());
                           }

                           if (parts.length < 6) {
                              double[] fresh = fresh(id);
                              v[0] = fresh[0];
                              v[1] = fresh[1];
                              v[2] = fresh[2];
                              v[5] = fresh[5];
                           }
                        }
                     }
                  }
               }

               if (!layout2) {
                  for (String id : new String[]{"thruster", "afterburner"}) {
                     double[] vx = VALUES.computeIfAbsent(id, EffectOffsets::fresh);
                     double[] defaults = fresh(id);
                     vx[0] = defaults[0];
                     vx[1] = defaults[1];
                     vx[2] = defaults[2];
                  }

                  save();
               }
            } else {
               migrateOldEditorFile();
            }
         } catch (Throwable var8) {
            LOG.warn("[projectmach] could not read effect offset file", var8);
         }
      }
   }

   private static void migrateOldEditorFile() {
      try {
         Path old = FMLPaths.CONFIGDIR.get().resolve("projectmach-afterburner-offset.txt");
         if (!Files.exists(old)) {
            return;
         }

         double[] v = VALUES.get("afterburner");

         for (String line : Files.readAllLines(old, StandardCharsets.UTF_8)) {
            int eq = line.indexOf(61);
            if (eq > 0) {
               double value = Double.parseDouble(line.substring(eq + 1).trim());
               String var7 = line.substring(0, eq).trim();
               switch (var7) {
                  case "x":
                     v[0] = value;
                     break;
                  case "y":
                     v[1] = value;
                     break;
                  case "z":
                     v[2] = value;
               }
            }
         }

         save();
      } catch (Throwable var9) {
      }
   }

   public static void save() {
      ensureLoaded();
      if (file != null) {
         try {
            Files.createDirectories(file.getParent());
            StringBuilder text = new StringBuilder("# layout 2: x lateral, y towards the head, z out of the back").append('\n');

            for (EffectOffsets.Entry entry : EFFECTS) {
               double[] v = VALUES.get(entry.id());
               text.append(entry.id())
                  .append('=')
                  .append(String.format(Locale.ROOT, "%.3f", v[0]))
                  .append(',')
                  .append(String.format(Locale.ROOT, "%.3f", v[1]))
                  .append(',')
                  .append(String.format(Locale.ROOT, "%.3f", v[2]))
                  .append(',')
                  .append(String.format(Locale.ROOT, "%.3f", v[3]))
                  .append(',')
                  .append(String.format(Locale.ROOT, "%.3f", v[4]))
                  .append(',')
                  .append(String.format(Locale.ROOT, "%.3f", v[5]))
                  .append('\n');
            }

            Files.writeString(file, text.toString(), StandardCharsets.UTF_8);
         } catch (IOException var4) {
            LOG.warn("[projectmach] could not write effect offset file", var4);
         }
      }
   }

   public static List<String> lines(String id) {
      double[] v = values(id);
      List<String> out = new ArrayList<>(1);
      out.add(
         "X "
            + f(v[0])
            + "  Y "
            + f(v[1])
            + "  Z "
            + f(v[2])
            + (scalable(id) ? "  大小 " + String.format(Locale.ROOT, "%.2f", v[3]) : "")
            + (lengthAdjustable(id) ? "  长度 " + String.format(Locale.ROOT, "%.2f", v[4]) : "")
            + (spacingAdjustable(id) ? "  间距 " + String.format(Locale.ROOT, "%.2f", v[5]) : "")
      );
      return out;
   }

   static {
      for (EffectOffsets.Entry entry : EFFECTS) {
         VALUES.put(entry.id(), fresh(entry.id()));
      }

      WAS_DOWN = new HashMap<>();
   }

   public record Entry(String id, String zh, String en) {
   }
}
