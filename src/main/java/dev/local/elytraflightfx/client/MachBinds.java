package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.FxPrefs;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class MachBinds {
   public static final int PANEL = 0;
   public static final int BOOST = 1;
   public static final int AUTOPILOT = 2;
   public static final int SPEED_LOCK = 3;
   public static final int CAM_NEAR = 4;
   public static final int CAM_FAR = 5;
   public static final int COUNT = 6;
   public static final int TYPE_SINGLE = 0;
   public static final int TYPE_COMBO = 1;
   public static final int TYPE_MULTI = 2;
   private static final int MOUSE_BASE = 1000;
   private static final int[] TYPE = new int[6];
   private static final int[][] KEYS = new int[6][];
   private static final int[] PRESSES = new int[6];
   private static final int[] INTERVAL = new int[6];
   private static final boolean[] WAS_ALL_DOWN = new boolean[6];
   private static final boolean[] WAS_KEY_DOWN = new boolean[6];
   private static final int[] MULTI_HITS = new int[6];
   private static final long[] MULTI_LAST_MS = new long[6];
   private static boolean loaded;

   private MachBinds() {
   }

   public static void ensureLoaded() {
      if (!loaded) {
         reload();
      }
   }

   public static void reload() {
      loaded = true;

      for (int i = 0; i < 6; i++) {
         parse(i, spec(i));
      }
   }

   private static String spec(int action) {
      if (!FxConfig.SPEC.isLoaded()) {
         return action == 0 ? "S:k82" : (action == 1 ? "S:k86" : "");
      } else {
         return switch (action) {
            case 0 -> (String)FxConfig.BIND_PANEL.get();
            case 1 -> (String)FxConfig.BIND_BOOST.get();
            case 2 -> (String)FxConfig.BIND_AUTOPILOT.get();
            default -> (String)FxConfig.BIND_SPEED_LOCK.get();
            case 4 -> (String)FxConfig.BIND_CAM_NEAR.get();
            case 5 -> (String)FxConfig.BIND_CAM_FAR.get();
         };
      }
   }

   private static void store(int action, String value) {
      if (FxConfig.SPEC.isLoaded()) {
         switch (action) {
            case 0:
               FxConfig.setValue(FxConfig.BIND_PANEL, value);
               break;
            case 1:
               FxConfig.setValue(FxConfig.BIND_BOOST, value);
               break;
            case 2:
               FxConfig.setValue(FxConfig.BIND_AUTOPILOT, value);
               break;
            case 3:
            default:
               FxConfig.setValue(FxConfig.BIND_SPEED_LOCK, value);
               break;
            case 4:
               FxConfig.setValue(FxConfig.BIND_CAM_NEAR, value);
               break;
            case 5:
               FxConfig.setValue(FxConfig.BIND_CAM_FAR, value);
         }

         FxPrefs.capture(prefField(action));
         FxConfig.saveClient();
         reload();
      }
   }

   private static String prefField(int action) {
      return switch (action) {
         case 0 -> "bindPanel";
         case 1 -> "bindBoost";
         case 2 -> "bindAutopilot";
         case 3 -> "bindSpeedLock";
         case 4 -> "bindCameraNear";
         default -> "bindCameraFar";
      };
   }

   private static void parse(int action, String value) {
      TYPE[action] = 0;
      KEYS[action] = new int[0];
      PRESSES[action] = 3;
      INTERVAL[action] = 250;
      WAS_ALL_DOWN[action] = false;
      WAS_KEY_DOWN[action] = false;
      MULTI_HITS[action] = 0;
      MULTI_LAST_MS[action] = 0L;
      if (value != null && !value.isEmpty() && value.length() >= 2) {
         try {
            char kind = value.charAt(0);
            String body = value.substring(2);
            switch (kind) {
               case 'C':
                  String[] parts = body.split("\\+");
                  int[] keys = new int[parts.length];

                  for (int i = 0; i < parts.length; i++) {
                     keys[i] = parseToken(parts[i]);
                  }

                  TYPE[action] = 1;
                  KEYS[action] = keys;
                  break;
               case 'M':
                  int x = body.indexOf(120);
                  int at = body.indexOf(64);
                  if (x >= 0 && at >= 0 && at >= x) {
                     TYPE[action] = 2;
                     KEYS[action] = new int[]{parseToken(body.substring(0, x))};
                     PRESSES[action] = Math.max(2, Math.min(5, Integer.parseInt(body.substring(x + 1, at))));
                     INTERVAL[action] = Math.max(80, Math.min(1000, Integer.parseInt(body.substring(at + 1))));
                     break;
                  }

                  return;
               default:
                  TYPE[action] = 0;
                  KEYS[action] = new int[]{parseToken(body)};
            }
         } catch (RuntimeException var7) {
            TYPE[action] = 0;
            KEYS[action] = new int[0];
         }
      }
   }

   private static int parseToken(String token) {
      char type = token.charAt(0);
      int code = Integer.parseInt(token.substring(1));
      return type == 109 ? 1000 + code : code;
   }

   public static void bindSingle(int action, int token) {
      store(action, "S:" + formatToken(token));
   }

   public static void bindCombo(int action, int[] tokens) {
      StringBuilder text = new StringBuilder("C:");

      for (int i = 0; i < tokens.length; i++) {
         if (i > 0) {
            text.append('+');
         }

         text.append(formatToken(tokens[i]));
      }

      store(action, text.toString());
   }

   public static void bindMulti(int action, int token, int presses, int intervalMs) {
      store(action, "M:" + formatToken(token) + "x" + presses + "@" + intervalMs);
   }

   public static void clear(int action) {
      store(action, "");
   }

   public static boolean isBound(int action) {
      ensureLoaded();
      return KEYS[action].length > 0;
   }

   public static int type(int action) {
      ensureLoaded();
      return TYPE[action];
   }

   public static int presses(int action) {
      ensureLoaded();
      return PRESSES[action];
   }

   public static int interval(int action) {
      ensureLoaded();
      return INTERVAL[action];
   }

   public static int[] keys(int action) {
      ensureLoaded();
      return (int[])KEYS[action].clone();
   }

   public static int keyToken(int keyCode) {
      return keyCode;
   }

   public static int mouseToken(int button) {
      return 1000 + button;
   }

   private static String formatToken(int token) {
      return token >= 1000 ? "m" + (token - 1000) : "k" + token;
   }

   public static String label(int token) {
      boolean mouse = token >= 1000;
      int code = mouse ? token - 1000 : token;

      try {
         Key key = (mouse ? Type.MOUSE : Type.KEYSYM).getOrCreate(code);
         return key.getDisplayName().getString();
      } catch (RuntimeException var4) {
         return "?";
      }
   }

   public static String describe(int action) {
      ensureLoaded();
      int[] keys = KEYS[action];
      if (keys.length == 0) {
         return PanelText.t("未指定", "UNBOUND");
      } else {
         return switch (TYPE[action]) {
            case 1 -> {
               StringBuilder text = new StringBuilder();

               for (int i = 0; i < keys.length; i++) {
                  if (i > 0) {
                     text.append(" + ");
                  }

                  text.append(label(keys[i]));
               }

               yield text.toString();
            }
            case 2 -> label(keys[0]) + " ×" + PRESSES[action] + " / " + INTERVAL[action] + "ms";
            default -> label(keys[0]);
         };
      }
   }

   public static String name(int action) {
      return switch (action) {
         case 0 -> PanelText.t("控制面板", "PANEL");
         case 1 -> PanelText.t("BOOST 键", "BOOST");
         case 2 -> PanelText.t("A/P 自动驾驶", "AUTOPILOT");
         default -> PanelText.t("S-LOCK 速度锁", "SPEED LOCK");
         case 4 -> PanelText.t("相机拉近", "CAMERA IN");
         case 5 -> PanelText.t("相机拉远", "CAMERA OUT");
      };
   }

   public static boolean pressed(int action) {
      ensureLoaded();
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.screen == null && mc.getWindow() != null) {
         int[] keys = KEYS[action];
         if (keys.length == 0) {
            return false;
         } else {
            long window = mc.getWindow().getWindow();
            if (TYPE[action] == 2) {
               boolean down = down(window, keys[0]);
               boolean was = WAS_KEY_DOWN[action];
               WAS_KEY_DOWN[action] = down;
               if (down && !was) {
                  long now = System.currentTimeMillis();
                  boolean insideWindow = MULTI_HITS[action] > 0 && now - MULTI_LAST_MS[action] <= INTERVAL[action];
                  MULTI_HITS[action] = insideWindow ? MULTI_HITS[action] + 1 : 1;
                  MULTI_LAST_MS[action] = now;
                  if (MULTI_HITS[action] >= PRESSES[action]) {
                     MULTI_HITS[action] = 0;
                     return true;
                  } else {
                     return false;
                  }
               } else {
                  return false;
               }
            } else {
               boolean all = true;

               for (int key : keys) {
                  if (!down(window, key)) {
                     all = false;
                     break;
                  }
               }

               boolean was = WAS_ALL_DOWN[action];
               WAS_ALL_DOWN[action] = all;
               return all && !was;
            }
         }
      } else {
         WAS_ALL_DOWN[action] = false;
         WAS_KEY_DOWN[action] = false;
         return false;
      }
   }

   private static boolean down(long window, int token) {
      return token >= 1000 ? GLFW.glfwGetMouseButton(window, token - 1000) == 1 : InputConstants.isKeyDown(window, token);
   }

   public static void reset() {
      for (int i = 0; i < 6; i++) {
         WAS_ALL_DOWN[i] = false;
         WAS_KEY_DOWN[i] = false;
         MULTI_HITS[i] = 0;
         MULTI_LAST_MS[i] = 0L;
      }
   }
}
