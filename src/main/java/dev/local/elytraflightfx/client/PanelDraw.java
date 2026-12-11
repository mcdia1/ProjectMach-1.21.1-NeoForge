package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

final class PanelDraw {
   static int INK = -16049623;
   static int INK2 = -12822933;
   static int MUTED = -9336934;
   static int FAINT = -6311231;
   static int BLUE = -13996120;
   static int BLUE_STRONG = -14721904;
   static int BLUE_BRIGHT = -11625512;
   static int PALE = -1182213;
   static int PALE2 = -656642;
   static int LINE = 520821289;
   static int LINE_BLUE = 1110077352;
   static int PAPER = -1;
   static int PAPER_BOTTOM = -525314;
   static int CARD = -525314;
   static int BAR_TRACK = -1839627;
   static int HEAT = -2531536;
   static int HEAT_SOFT = -1002646;
   static int HEAT_TRACK = -924198;
   static int OK = -13730462;
   static int WARN = -4954069;
   static int BAD = -4950161;
   static int RED = -6079942;
   static int SURFACE = -1;
   static int TRACK_SOFT = -2234127;
   private static final int V_INK = -1513240;
   private static final int V_INK2 = -657931;
   private static final int V_MUTED = -5197648;
   private static final int V_FAINT = -7434610;
   private static final int V_BLUE = -9454006;
   private static final int V_BLUE_STRONG = -11757004;
   private static final int V_BLUE_BRIGHT = -7348118;
   private static final int V_PALE = -12698050;
   private static final int V_PALE2 = -14013910;
   private static final int V_LINE = 1090519039;
   private static final int V_LINE_BLUE = -2130706433;
   private static final int V_PAPER = -535818224;
   private static final int V_PAPER_BOTTOM = -535818224;
   private static final int V_CARD = Integer.MIN_VALUE;
   private static final int V_BAR_TRACK = -12961222;
   private static final int V_HEAT = -34235;
   private static final int V_HEAT_SOFT = -19846;
   private static final int V_HEAT_TRACK = -11908534;
   private static final int V_OK = -9449617;
   private static final int V_WARN = -16310;
   private static final int V_BAD = -38037;
   private static final int V_RED = -43691;
   private static final int V_SURFACE = -7631989;
   private static final int V_TRACK_SOFT = -11908534;
   private static boolean vanilla;
   static final float PANEL_W = 720.0F;
   static final float PANEL_H = 393.0F;
   static final float STAGE_W = 960.0F;
   static final float STAGE_H = 540.0F;
   private static GuiGraphics graphics;
   private static Font font;
   private static float scale = 1.0F;
   private static float originX;
   private static float originY;
   private static float mouseX;
   private static float mouseY;
   private static long timeMillis;
   private static long openedAtMillis;
   private static float alphaMul = 1.0F;
   private static final ArrayDeque<Float> ALPHA_STACK = new ArrayDeque<>();
   private static long pageBaseMillis;
   static final ResourceLocation LOGO = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/gui/panel_logo.png");
   static final ResourceLocation WATERMARK = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/gui/panel_watermark.png");
   static final ResourceLocation SHADOW = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/gui/panel_shadow.png");
   static final int LOGO_TEX_W = 512;
   static final int LOGO_TEX_H = 256;
   static final float LOGO_W = 69.3F;
   static final float LOGO_H = 40.0F;
   static final int LOGO_PX_W = 277;
   static final int LOGO_PX_H = 160;
   static final int WATERMARK_TEX_W = 2048;
   static final int WATERMARK_TEX_H = 1024;
   static final int WATERMARK_PX_W = 1440;
   static final int WATERMARK_PX_H = 786;
   static final int SHADOW_TEX_W = 1024;
   static final int SHADOW_TEX_H = 1024;
   static final int SHADOW_PX_W = 800;
   static final int SHADOW_PX_H = 473;
   private static final Set<ResourceLocation> SMOOTH = new HashSet<>();

   private PanelDraw() {
   }

   static void begin(GuiGraphics guiGraphics, int screenWidth, int screenHeight, double mouseScreenX, double mouseScreenY, long openedAt) {
      graphics = guiGraphics;
      openedAtMillis = openedAt;
      pageBaseMillis = openedAt;
      alphaMul = 1.0F;
      font = Minecraft.getInstance().font;
      vanilla = UiSkin.vanilla();
      applyPalette();
      scale = UiScale.panel(screenWidth, screenHeight);
      originX = (screenWidth - 720.0F * scale) * 0.5F;
      originY = (screenHeight - 393.0F * scale) * 0.5F;
      mouseX = (float)((mouseScreenX - originX) / scale);
      mouseY = (float)((mouseScreenY - originY) / scale);
      timeMillis = System.currentTimeMillis();
      MsdfFont.setFrameFx(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float)(timeMillis % 1000000L) / 1000.0F);
      MsdfFont.setHeat(0.0F, 1.0F);
      MsdfFont.setOffline(0.0F);
      HudFx.setOffline(0.0F);
      MsdfFont.setWarp(0.0F);
      MsdfFont.resetWipe();
   }

   static void end() {
      graphics = null;
      font = null;
   }

   static boolean vanilla() {
      return vanilla;
   }

   private static void applyPalette() {
      if (vanilla) {
         int text = UiSkin.textRgb() & 16777215;
         int accent = UiSkin.mainRgb() & 16777215;
         INK = 0xFF000000 | text;
         INK2 = 0xFF000000 | liftRgb(text, 0.1F);
         MUTED = 0xFF000000 | scaleRgb(text, 0.62F);
         FAINT = 0xFF000000 | scaleRgb(text, 0.45F);
         BLUE = 0xFF000000 | accent;
         BLUE_STRONG = 0xFF000000 | scaleRgb(accent, 0.78F);
         BLUE_BRIGHT = 0xFF000000 | liftRgb(accent, 0.22F);
         PALE = -12698050;
         PALE2 = -14013910;
         LINE = 1090519039;
         LINE_BLUE = -2130706433;
         PAPER = -535818224;
         PAPER_BOTTOM = -535818224;
         CARD = Integer.MIN_VALUE;
         BAR_TRACK = -12961222;
         HEAT = -34235;
         HEAT_SOFT = -19846;
         HEAT_TRACK = -11908534;
         OK = -9449617;
         WARN = -16310;
         BAD = -38037;
         RED = -43691;
         SURFACE = -7631989;
         TRACK_SOFT = -11908534;
      } else {
         INK = -16049623;
         INK2 = -12822933;
         MUTED = -9336934;
         FAINT = -6311231;
         BLUE = -13996120;
         BLUE_STRONG = -14721904;
         BLUE_BRIGHT = -11625512;
         PALE = -1182213;
         PALE2 = -656642;
         LINE = 520821289;
         LINE_BLUE = 1110077352;
         PAPER = -1;
         PAPER_BOTTOM = -525314;
         CARD = -525314;
         BAR_TRACK = -1839627;
         HEAT = -2531536;
         HEAT_SOFT = -1002646;
         HEAT_TRACK = -924198;
         OK = -13730462;
         WARN = -4954069;
         BAD = -4950161;
         RED = -6079942;
         SURFACE = -1;
         TRACK_SOFT = -2234127;
      }
   }

   static float scale() {
      return scale;
   }

   static float animSeconds() {
      return (float)(System.currentTimeMillis() - openedAtMillis) / 1000.0F;
   }

   static float block(float delay, float duration) {
      return vanilla ? progressSince(openedAtMillis, delay * 0.25F, duration * 0.4F) : progressSince(openedAtMillis, delay, duration);
   }

   static void resetPageAnim() {
      pageBaseMillis = System.currentTimeMillis();
   }

   static float pageBlock(float delay, float duration) {
      long base = pageBaseMillis == 0L ? openedAtMillis : pageBaseMillis;
      return vanilla ? progressSince(base, delay * 0.25F, duration * 0.4F) : progressSince(base, delay, duration);
   }

   private static float progressSince(long baseMillis, float delay, float duration) {
      float seconds = (float)(System.currentTimeMillis() - baseMillis) / 1000.0F;
      float raw = (seconds - delay) / Math.max(0.001F, duration);
      return easeOut(Math.max(0.0F, Math.min(1.0F, raw)));
   }

   private static float easeOut(float value) {
      float inverse = 1.0F - value;
      return 1.0F - inverse * inverse * inverse;
   }

   static void pushPanel(float progress) {
      graphics.pose().pushPose();
      if (!vanilla) {
         graphics.pose().translate(0.0F, sl((1.0F - progress) * 12.0F), 0.0F);
      }
   }

   static void popPanel() {
      graphics.pose().popPose();
   }

   static boolean pushBlock(float progress, float slidePx) {
      if (progress <= 0.001F) {
         return false;
      } else {
         ALPHA_STACK.push(alphaMul);
         alphaMul *= progress;
         graphics.pose().pushPose();
         if (!vanilla) {
            graphics.pose().translate(0.0F, sl((1.0F - progress) * slidePx), 0.0F);
         }

         return true;
      }
   }

   static void popBlock() {
      alphaMul = ALPHA_STACK.isEmpty() ? 1.0F : ALPHA_STACK.pop();
      graphics.pose().popPose();
   }

   static int tint(int color) {
      if (alphaMul >= 0.999F) {
         return color;
      } else {
         int alpha = Math.round((color >>> 24 & 0xFF) * alphaMul);
         return alpha << 24 | color & 16777215;
      }
   }

   static int withAlpha(int color, float multiplier) {
      int alpha = Math.round((color >>> 24 & 0xFF) * Math.max(0.0F, Math.min(1.0F, multiplier)));
      return alpha << 24 | color & 16777215;
   }

   static float mouseX() {
      return mouseX;
   }

   static float mouseY() {
      return mouseY;
   }

   static long time() {
      return timeMillis;
   }

   static float sx(float logicalX) {
      return originX + logicalX * scale;
   }

   static float sy(float logicalY) {
      return originY + logicalY * scale;
   }

   static float sl(float length) {
      return length * scale;
   }

   static boolean inside(float logicalX, float logicalY, float width, float height) {
      return mouseX >= logicalX && mouseX < logicalX + width && mouseY >= logicalY && mouseY < logicalY + height;
   }

   static float logicalX(double screenX) {
      return (float)((screenX - originX) / scale);
   }

   static float logicalY(double screenY) {
      return (float)((screenY - originY) / scale);
   }

   static void fill(float x, float y, float width, float height, int color) {
      int x0 = Math.round(sx(x));
      int y0 = Math.round(sy(y));
      int x1 = Math.round(sx(x + width));
      int y1 = Math.round(sy(y + height));
      if (x1 > x0 && y1 > y0) {
         graphics.fill(x0, y0, x1, y1, tint(color));
      }
   }

   static void gradientV(float x, float y, float width, float height, int topColor, int bottomColor) {
      if (vanilla) {
         fill(x, y, width, height, topColor);
      } else {
         int bands = Math.max(6, Math.min(48, Math.round(height)));

         for (int i = 0; i < bands; i++) {
            float t = (float)i / (bands - 1);
            fill(x, y + height * i / bands, width, height / bands + 0.5F, mix(topColor, bottomColor, t));
         }
      }
   }

   static void hline(float x, float y, float width, int color) {
      float thickness = Math.max(1.0F, scale) / scale;
      fill(x, y, width, thickness, color);
   }

   static void vline(float x, float y, float height, int color) {
      float thickness = Math.max(1.0F, scale) / scale;
      fill(x, y, thickness, height, color);
   }

   static void stroke(float x, float y, float width, float height, int color) {
      hline(x, y, width, color);
      float thickness = Math.max(1.0F, scale) / scale;
      hline(x, y + height - thickness, width, color);
      vline(x, y, height, color);
      vline(x + width - thickness, y, height, color);
   }

   static void box(float x, float y, float width, float height, float radius, int fillColor, int strokeColor, float strokeWidth) {
      if (!vanilla) {
         if (HudShape.available()) {
            HudShape.roundedBox(
               graphics,
               sx(x),
               sy(y),
               sl(width),
               sl(height),
               sl(radius),
               tint(fillColor),
               tint(strokeColor),
               sl(strokeWidth),
               0,
               0.0F,
               1.0F,
               0.0F,
               0.0F,
               0.02F,
               0.0F
            );
         } else {
            if (fillColor >>> 24 != 0) {
               fill(x, y, width, height, fillColor);
            }

            if (strokeColor >>> 24 != 0) {
               stroke(x, y, width, height, strokeColor);
            }
         }
      } else {
         if (fillColor >>> 24 != 0) {
            fill(x, y, width, height, fillColor);
            if (fillColor == CARD) {
               stroke(x, y, width, height, -11908534);
            } else {
               bevel(x, y, width, height);
            }

            if (strokeColor == BLUE || strokeColor == BLUE_BRIGHT) {
               stroke(x, y, width, height, -1);
            }
         }

         if (strokeColor >>> 24 != 0 && fillColor >>> 24 == 0) {
            stroke(x, y, width, height, strokeColor);
         }
      }
   }

   static void bevel(float x, float y, float width, float height) {
      float t = Math.max(1.0F, scale) / scale;
      stroke(x, y, width, height, -16777216);
      hline(x + t, y + t, width - 2.0F * t, -4934476);
      vline(x + t, y + t, height - 2.0F * t, -4934476);
      hline(x + t, y + height - 2.0F * t, width - 2.0F * t, -12105913);
      vline(x + width - 2.0F * t, y + t, height - 2.0F * t, -12105913);
   }

   static void inset(float x, float y, float width, float height) {
      float t = Math.max(1.0F, scale) / scale;
      stroke(x, y, width, height, -16777216);
      hline(x + t, y + t, width - 2.0F * t, -12961222);
      vline(x + t, y + t, height - 2.0F * t, -12961222);
      hline(x + t, y + height - 2.0F * t, width - 2.0F * t, -9539986);
      vline(x + width - 2.0F * t, y + t, height - 2.0F * t, -9539986);
   }

   static void vanillaButton(float x, float y, float width, float height, boolean hover, boolean enabled) {
      fill(x, y, width, height, enabled ? (hover ? -3158065 : SURFACE) : PALE2);
      bevel(x, y, width, height);
      if (hover && enabled) {
         stroke(x, y, width, height, -1);
      }
   }

   static void bar(float x, float y, float width, float height, float progress, int trackColor, int startColor, int endColor) {
      fill(x, y, width, height, trackColor);
      float clamped = Math.max(0.0F, Math.min(1.0F, progress));
      if (!(clamped <= 0.002F)) {
         if (vanilla) {
            fill(x, y, width * clamped, height, startColor);
            hline(x, y, width * clamped, mix(startColor, -1, 0.35F));
         } else {
            int segments = Math.max(2, Math.round(width * 0.12F));

            for (int i = 0; i < segments; i++) {
               float from = (float)i / segments;
               if (from >= clamped) {
                  break;
               }

               float to = Math.min((float)(i + 1) / segments, clamped);
               float t = (from + to) * 0.5F;
               fill(x + width * from, y, width * (to - from) + 0.4F, height, mix(startColor, endColor, t));
            }
         }
      }
   }

   static float textWidth(String text, float pixelSize, float trackingEm) {
      if (text == null || text.isEmpty()) {
         return 0.0F;
      } else if (vanilla) {
         return font.width(text) * pixelSize / 8.0F;
      } else {
         float size = pixelSize * scale;
         if (MsdfFont.available()) {
            return (MsdfFont.width(text, size) + trackingEm * size * text.length()) / scale;
         } else {
            float total = 0.0F;

            for (int i = 0; i < text.length(); i++) {
               total += (font.width(String.valueOf(text.charAt(i))) + trackingEm * pixelSize) * scale;
            }

            return total / scale;
         }
      }
   }

   static void text(String text, float x, float baselineY, float pixelSize, int color, float trackingEm) {
      if (text != null && !text.isEmpty()) {
         if (vanilla) {
            float glyphScale = pixelSize / 8.0F;
            float top = baselineY - pixelSize * 0.82F;
            graphics.pose().pushPose();
            graphics.pose().translate(sx(x), sy(top), 0.0F);
            graphics.pose().scale(glyphScale * scale, glyphScale * scale, 1.0F);
            graphics.drawString(font, text, 0, 0, tint(color), true);
            graphics.pose().popPose();
         } else {
            float size = pixelSize * scale;
            int tinted = tint(color);
            if (MsdfFont.available()) {
               MsdfFont.drawTracked(graphics, text, sx(x), sy(baselineY), size, tinted, trackingEm);
            } else {
               graphics.pose().pushPose();
               graphics.pose().translate(sx(x), sy(baselineY) - pixelSize * scale * 0.76F, 0.0F);
               graphics.pose().scale(scale, scale, 1.0F);
               graphics.drawString(font, text, 0, 0, tinted, false);
               graphics.pose().popPose();
            }
         }
      }
   }

   static void textRight(String text, float rightX, float baselineY, float pixelSize, int color, float trackingEm) {
      text(text, rightX - textWidth(text, pixelSize, trackingEm), baselineY, pixelSize, color, trackingEm);
   }

   static void textCenter(String text, float centerX, float baselineY, float pixelSize, int color, float trackingEm) {
      text(text, centerX - textWidth(text, pixelSize, trackingEm) * 0.5F, baselineY, pixelSize, color, trackingEm);
   }

   static float centeredBaseline(float top, float height, float pixelSize) {
      return top + height * 0.5F + pixelSize * 0.35F;
   }

   private static void ensureSmooth(ResourceLocation texture) {
      if (SMOOTH.add(texture)) {
         Minecraft.getInstance().getTextureManager().getTexture(texture).setFilter(true, true);
      }
   }

   static void blit(ResourceLocation texture, float x, float y, float width, float height, int pixelsWide, int pixelsHigh, int textureWidth, int textureHeight) {
      ensureSmooth(texture);
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      graphics.pose().pushPose();
      graphics.pose().translate(sx(x), sy(y), 0.0F);
      graphics.pose().scale(sl(width) / pixelsWide, sl(height) / pixelsHigh, 1.0F);
      if (alphaMul < 0.999F) {
         RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alphaMul);
      }

      graphics.blit(texture, 0, 0, 0.0F, 0.0F, pixelsWide, pixelsHigh, textureWidth, textureHeight);
      if (alphaMul < 0.999F) {
         RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
      }

      graphics.pose().popPose();
   }

   static void panelShadow() {
      if (!vanilla) {
         blit(SHADOW, -40.0F, -40.0F, 800.0F, 473.0F, 800, 473, 1024, 1024);
      }
   }

   static void logo() {
      if (!vanilla) {
         blit(LOGO, 12.0F, 3.0F, 69.3F, 40.0F, 277, 160, 512, 256);
      }
   }

   static void watermark() {
      if (!vanilla) {
         blit(WATERMARK, 0.0F, 0.0F, 720.0F, 393.0F, 1440, 786, 2048, 1024);
      }
   }

   static int mix(int from, int to, float t) {
      float clamped = Math.max(0.0F, Math.min(1.0F, t));
      int a = Math.round((from >>> 24 & 0xFF) + ((to >>> 24 & 0xFF) - (from >>> 24 & 0xFF)) * clamped);
      int r = Math.round((from >>> 16 & 0xFF) + ((to >>> 16 & 0xFF) - (from >>> 16 & 0xFF)) * clamped);
      int g = Math.round((from >>> 8 & 0xFF) + ((to >>> 8 & 0xFF) - (from >>> 8 & 0xFF)) * clamped);
      int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * clamped);
      return a << 24 | r << 16 | g << 8 | b;
   }

   private static int scaleRgb(int rgb, float k) {
      int r = Math.round((rgb >> 16 & 0xFF) * k);
      int g = Math.round((rgb >> 8 & 0xFF) * k);
      int b = Math.round((rgb & 0xFF) * k);
      return Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, b);
   }

   private static int liftRgb(int rgb, float amount) {
      float k = Math.max(0.0F, Math.min(1.0F, amount));
      int r = Math.round((rgb >> 16 & 0xFF) + (255 - (rgb >> 16 & 0xFF)) * k);
      int g = Math.round((rgb >> 8 & 0xFF) + (255 - (rgb >> 8 & 0xFF)) * k);
      int b = Math.round((rgb & 0xFF) + (255 - (rgb & 0xFF)) * k);
      return r << 16 | g << 8 | b;
   }
}
