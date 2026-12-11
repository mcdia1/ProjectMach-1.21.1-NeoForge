package dev.local.elytraflightfx;

import org.joml.Vector3f;

public final class FxTheme {
   public static final int DEFAULT = 5939455;
   public static final int DEFAULT_TEXT = 16777215;

   private FxTheme() {
   }

   public static int rgb() {
      return FxConfig.SPEC.isLoaded() ? (Integer)FxConfig.THEME_COLOR.get() : 5939455;
   }

   public static float r() {
      return (rgb() >> 16 & 0xFF) / 255.0F;
   }

   public static float g() {
      return (rgb() >> 8 & 0xFF) / 255.0F;
   }

   public static float b() {
      return (rgb() & 0xFF) / 255.0F;
   }

   public static Vector3f vec() {
      return new Vector3f(r(), g(), b());
   }

   public static int textRgb() {
      return FxConfig.SPEC.isLoaded() ? (Integer)FxConfig.THEME_TEXT_COLOR.get() : 16777215;
   }

   public static float lift(float channel, float amount) {
      return channel + (1.0F - channel) * clamp01(amount);
   }

   public static float drop(float channel, float amount) {
      return channel * (1.0F - clamp01(amount));
   }

   public static int shadow(int alpha) {
      return (clamp01(alpha / 255.0F) * 255.0F == 0.0F ? 0 : alpha) << 24 | packed(drop(r(), 0.45F), drop(g(), 0.45F), drop(b(), 0.45F)) & 16777215;
   }

   public static int textBright() {
      return textRgb();
   }

   public static int text() {
      return scale(textRgb(), 0.88F);
   }

   public static int textDim() {
      return scale(textRgb(), 0.72F);
   }

   public static int accentBright() {
      return liftPacked(rgb(), 0.3F);
   }

   public static int accent() {
      return rgb();
   }

   public static int accentDim() {
      return scale(rgb(), 0.75F);
   }

   private static int accentDeep() {
      return scale(rgb(), 0.5F);
   }

   private static int packed(float rr, float gg, float bb) {
      int ri = Math.round(clamp01(rr) * 255.0F);
      int gi = Math.round(clamp01(gg) * 255.0F);
      int bi = Math.round(clamp01(bb) * 255.0F);
      return ri << 16 | gi << 8 | bi;
   }

   private static int scale(int rgb, float k) {
      int ri = Math.round((rgb >> 16 & 0xFF) * k);
      int gi = Math.round((rgb >> 8 & 0xFF) * k);
      int bi = Math.round((rgb & 0xFF) * k);
      return clamp255(ri) << 16 | clamp255(gi) << 8 | clamp255(bi);
   }

   private static int liftPacked(int rgb, float amount) {
      float k = clamp01(amount);
      int ri = Math.round((rgb >> 16 & 0xFF) + (255 - (rgb >> 16 & 0xFF)) * k);
      int gi = Math.round((rgb >> 8 & 0xFF) + (255 - (rgb >> 8 & 0xFF)) * k);
      int bi = Math.round((rgb & 0xFF) + (255 - (rgb & 0xFF)) * k);
      return clamp255(ri) << 16 | clamp255(gi) << 8 | clamp255(bi);
   }

   private static int clamp255(int v) {
      return v < 0 ? 0 : (v > 255 ? 255 : v);
   }

   public static float hue(int rgb) {
      float rr = (rgb >> 16 & 0xFF) / 255.0F;
      float gg = (rgb >> 8 & 0xFF) / 255.0F;
      float bb = (rgb & 0xFF) / 255.0F;
      float max = Math.max(rr, Math.max(gg, bb));
      float min = Math.min(rr, Math.min(gg, bb));
      float d = max - min;
      if (d <= 1.0E-6F) {
         return 0.0F;
      } else {
         float h;
         if (max == rr) {
            h = (gg - bb) / d;
         } else if (max == gg) {
            h = 2.0F + (bb - rr) / d;
         } else {
            h = 4.0F + (rr - gg) / d;
         }

         h *= 60.0F;
         return (h % 360.0F + 360.0F) % 360.0F;
      }
   }

   public static float hue() {
      return hue(rgb());
   }

   public static float saturation(int rgb) {
      float rr = (rgb >> 16 & 0xFF) / 255.0F;
      float gg = (rgb >> 8 & 0xFF) / 255.0F;
      float bb = (rgb & 0xFF) / 255.0F;
      float max = Math.max(rr, Math.max(gg, bb));
      return max <= 1.0E-6F ? 0.0F : (max - Math.min(rr, Math.min(gg, bb))) / max;
   }

   public static float saturation() {
      return saturation(rgb());
   }

   public static float brightness(int rgb) {
      return Math.max(rgb >> 16 & 0xFF, Math.max(rgb >> 8 & 0xFF, rgb & 0xFF)) / 255.0F;
   }

   public static float brightness() {
      return brightness(rgb());
   }

   public static void setHsv(float hueDegrees, float saturation, float value) {
      setHsv(false, hueDegrees, saturation, value);
   }

   public static void setHsv(boolean textTarget, float hueDegrees, float saturation, float value) {
      int packedRgb = hsvPacked(hueDegrees, saturation, value);
      if (FxConfig.SPEC.isLoaded()) {
         if (textTarget) {
            FxConfig.setValue(FxConfig.THEME_TEXT_COLOR, packedRgb);
         } else {
            FxConfig.setValue(FxConfig.THEME_COLOR, packedRgb);
         }
      }
   }

   public static int hsvRgb(float hueDegrees, float saturation, float value) {
      return hsvPacked(hueDegrees, saturation, value);
   }

   private static int hsvPacked(float hueDegrees, float saturation, float value) {
      float h = (hueDegrees % 360.0F + 360.0F) % 360.0F / 60.0F;
      float s = clamp01(saturation);
      float v = clamp01(value);
      int i = (int)Math.floor(h) % 6;
      float f = h - (float)Math.floor(h);
      float p = v * (1.0F - s);
      float q = v * (1.0F - s * f);
      float t = v * (1.0F - s * (1.0F - f));

      return switch (i) {
         case 0 -> packed(v, t, p);
         case 1 -> packed(q, v, p);
         case 2 -> packed(p, v, t);
         case 3 -> packed(p, q, v);
         case 4 -> packed(t, p, v);
         default -> packed(v, p, q);
      };
   }

   public static void save() {
      FxConfig.saveClient();
   }

   public static int remap(int argb) {
      if (!FxConfig.SPEC.isLoaded()) {
         return argb;
      } else {
         int alpha = argb >>> 24 & 0xFF;
         if (alpha == 0) {
            return argb;
         } else {
            float rr = (argb >> 16 & 0xFF) / 255.0F;
            float gg = (argb >> 8 & 0xFF) / 255.0F;
            float bb = (argb & 0xFF) / 255.0F;
            float max = Math.max(rr, Math.max(gg, bb));
            float min = Math.min(rr, Math.min(gg, bb));
            float sat = max <= 1.0E-6F ? 0.0F : (max - min) / max;
            float luma = 0.299F * rr + 0.587F * gg + 0.114F * bb;
            boolean neutral = sat < 0.14F;
            if (!neutral) {
               float h = hueOf(rr, gg, bb);
               if (h < 185.0F || h > 245.0F) {
                  return argb;
               }
            }

            int role;
            if (neutral) {
               if (luma < 0.4F) {
                  return argb;
               }

               if (luma >= 0.9F) {
                  role = textBright();
               } else if (luma >= 0.68F) {
                  role = text();
               } else {
                  role = textDim();
               }
            } else if (luma >= 0.74F) {
               role = accentBright();
            } else if (luma >= 0.6F) {
               role = accent();
            } else if (luma >= 0.4F) {
               role = accentDim();
            } else {
               role = accentDeep();
            }

            return alpha << 24 | role & 16777215;
         }
      }
   }

   private static float hueOf(float rr, float gg, float bb) {
      float max = Math.max(rr, Math.max(gg, bb));
      float min = Math.min(rr, Math.min(gg, bb));
      float d = max - min;
      if (d <= 1.0E-6F) {
         return 0.0F;
      } else {
         float h;
         if (max == rr) {
            h = (gg - bb) / d;
         } else if (max == gg) {
            h = 2.0F + (bb - rr) / d;
         } else {
            h = 4.0F + (rr - gg) / d;
         }

         h *= 60.0F;
         return (h % 360.0F + 360.0F) % 360.0F;
      }
   }

   private static float clamp01(float v) {
      return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
   }
}
