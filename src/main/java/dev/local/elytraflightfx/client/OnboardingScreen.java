package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.GlStateManager.DestFactor;
import com.mojang.blaze3d.platform.GlStateManager.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import java.util.List;
import java.util.Random;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public class OnboardingScreen extends Screen {
   private static final ResourceLocation ART_SKIP_ON = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/gui/onboarding/art_skip_on.png");
   private static final ResourceLocation ART_SKIP_OFF = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/gui/onboarding/art_skip_off.png");
   private static final ResourceLocation LOGO = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/gui/onboarding/logo.png");
   private static final int LOGO_W = 1024;
   private static final int LOGO_H = 591;
   private static final ResourceLocation NEBULA = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/gui/onboarding/nebula.png");
   private static final int NEBULA_W = 1280;
   private static final int NEBULA_H = 720;
   private static final int INK = -1510657;
   private static final int DIM = -7362876;
   private static final int FAINT = -11638132;
   private static final int LINE = -13877412;
   private static final int ACCENT = -13058568;
   private static final int GOLD = -673470;
   private static final int OK_GREEN = -11020636;
   private static final int PANEL = -234154976;
   private static final int PANEL_HOVER = -233166016;
   private static final long BOOT_MS = 5200L;
   private static final long BOOM_MS = 1200L;
   private static final long OPEN_MS = 430L;
   private static final long CLOSE_MS = 320L;
   private static final float BOOM_SOUND_AT = 0.58F;
   private static final int SW = 960;
   private static final int SH = 540;
   private static final int STAR_COUNT = 190;
   private final double[] starAngle = new double[190];
   private final double[] starRadius = new double[190];
   private final double[] starSpeed = new double[190];
   private Boolean skipChoice;
   private long choiceAt = -1L;
   private int setupPage;
   private long pageAt = -1L;
   private Boolean styleChoice;
   private long bootStart = -1L;
   private long openedAt = -1L;
   private long closingAt = -1L;
   private boolean continueClicked;
   private long boomAt = -1L;
   private boolean boomPlayed;
   private WindLoopSound wind;
   private float uiScale = 1.0F;
   private float originX;
   private float originY;
   private long lastStarUpdate;
   private double starTravel;
   private int lastHover = -1;
   private int cardW;
   private int cardH;
   private int cardY;
   private int gap;
   private final float[] hover = new float[2];
   private static final String[] BOOT_LINES = new String[]{"电传操纵系统 在线", "喷气推进单元 校准", "区块流送模块 自检", "座舱界面 上线"};

   public OnboardingScreen() {
      super(Component.literal("Project MACH"));
      Random random = new Random(1296122696L);

      for (int i = 0; i < 190; i++) {
         this.starAngle[i] = random.nextDouble() * Math.PI * 2.0;
         this.starRadius[i] = random.nextDouble();
         this.starSpeed[i] = 0.35 + random.nextDouble() * 0.9;
      }
   }

   protected void init() {
      this.gap = Math.max(14, 18);
      this.cardW = Math.min(236, (960 - this.gap * 3) / 2);
      this.cardH = Math.min(310, (int)(this.cardW * 0.62F) + 128);
      this.cardY = 270 - this.cardH / 2 + 26;
      this.setupPage = 0;
      this.pageAt = -1L;
      this.styleChoice = null;
      this.lastHover = -1;
   }

   private void renderBackdrop(GuiGraphics g, float warp, float darkness) {
      g.fill(0, 0, 960, 540, -16579061);
      this.drawNebula(g, darkness);
      long now = Util.getMillis();
      if (this.lastStarUpdate <= 0L) {
         this.lastStarUpdate = now;
      }

      double dt = Math.min(0.1, (now - this.lastStarUpdate) / 1000.0);
      this.lastStarUpdate = now;
      this.starTravel += dt * (0.05 + 0.22 * warp);
      int cx = 480;
      int cy = 270;
      double maxR = Math.sqrt(cx * cx + cy * cy);
      double warpAbs = Math.min(2.0, (double)Math.abs(warp));
      double time = now / 1000.0;

      for (int i = 0; i < 190; i++) {
         double rNorm = (this.starRadius[i] + this.starTravel * this.starSpeed[i]) % 1.0;
         if (rNorm < 0.0) {
            rNorm++;
         }

         double r = rNorm * maxR;
         double trail = (5.0 + 40.0 * warpAbs) * this.starSpeed[i];
         double prev = warp >= 0.0F ? Math.max(0.0, r - trail) : Math.min(maxR, r + trail);
         double x1 = cx + Math.cos(this.starAngle[i]) * prev;
         double y1 = cy + Math.sin(this.starAngle[i]) * prev * 0.62;
         double x2 = cx + Math.cos(this.starAngle[i]) * r;
         double y2 = cy + Math.sin(this.starAngle[i]) * r * 0.62;
         double twinkle = 0.65 + 0.35 * Math.sin(time * 2.1 + i * 1.7);
         double brightness = 0.35 + 0.65 * Math.min(1.0, warpAbs);
         int alpha = (int)(235.0 * Math.pow(1.0 - rNorm, 1.35) * twinkle * brightness * darkness);
         if (alpha >= 4) {
            int color = alpha << 24 | (i % 7 == 0 ? 8898815 : 16777215);
            int dot = rNorm < 0.3 ? 2 : 1;

            for (int s = 0; s < 3; s++) {
               float k = s / 3.0F;
               int px = (int)(x1 + (x2 - x1) * k);
               int py = (int)(y1 + (y2 - y1) * k);
               int sa = s == 2 ? alpha : Math.max(0, alpha - 100 * (2 - s));
               if (sa >= 4) {
                  int c = sa << 24 | color & 16777215;
                  int size = s == 2 ? dot : 1;
                  g.fill(px, py, px + size, py + size, c);
               }
            }
         }
      }

      this.renderGrid(g, warp, (float)warpAbs * darkness * 0.55F + darkness * 0.18F);
      g.fillGradient(0, 0, 960, Math.max(60, 135), -1275068416, 0);
      g.fillGradient(0, 540 - Math.max(80, 135), 960, 540, 0, -1073741824);
   }

   private void renderGrid(GuiGraphics g, float warp, float alpha) {
      if (!(alpha <= 0.01F)) {
         int cx = 480;
         int horizon = 334;
         int bottom = 580;
         int color = (int)(alpha * 255.0F) << 24 | 1192526;

         for (int i = -9; i <= 9; i++) {
            if (i != 0) {
               int xTop = cx + i * 14;
               int xBottom = cx + i * 150;
               int steps = 26;

               for (int s = 0; s < steps; s++) {
                  float t0 = (float)s / steps;
                  float t1 = (float)(s + 1) / steps;
                  int xa = (int)(xTop + (xBottom - xTop) * t0);
                  int xb = (int)(xTop + (xBottom - xTop) * t1);
                  int ya = (int)(horizon + (bottom - horizon) * t0 * t0);
                  int yb = (int)(horizon + (bottom - horizon) * t1 * t1);
                  if (Math.abs(xb - xa) <= 1) {
                     g.fill(xb, ya, xb + 1, yb + 1, color);
                  }
               }
            }
         }

         double phase = (Util.getMillis() / 2600.0 + this.starTravel * 0.35) % 1.0;
         int rows = 16;

         for (int row = 0; row < rows; row++) {
            double t = (row + phase) / rows;
            double depth = t * t;
            int y = (int)(horizon + (bottom - horizon) * depth);
            int a = (int)(alpha * 255.0 * (0.2 + 0.8 * t));
            if (a >= 3) {
               g.fill(0, y, 960, y + 1, a << 24 | 1788786);
            }
         }

         g.fill(0, horizon, 960, horizon + 1, (int)(alpha * 200.0F) << 24 | 2849973);
      }
   }

   private void drawNebula(GuiGraphics g, float darkness) {
      long now = Util.getMillis();
      float drift = (float)Math.sin(now / 9000.0);
      float breathe = 1.03F + 0.02F * (float)Math.sin(now / 5200.0);
      float fit = Math.max(0.75F, 0.75F) * breathe;
      int dw = Math.max(1, (int)(1280.0F * fit));
      int dh = Math.max(1, (int)(720.0F * fit));
      int x = (960 - dw) / 2 + (int)(drift * 9.0F);
      int y = (540 - dh) / 2 + (int)(drift * 4.0F);
      RenderSystem.enableBlend();
      RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.88F * darkness);
      g.blit(NEBULA, x, y, 0.0F, 0.0F, dw, dh, dw, dh);
      RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
      RenderSystem.disableBlend();
   }

   private void drawLogo(GuiGraphics g, float zoom, float alpha, float bobY, float centerY) {
      float a = Math.max(0.0F, Math.min(1.0F, alpha));
      if (!(a <= 0.01F)) {
         float maxW = Math.min(518.4F, 430.0F);
         float maxH = 183.6F;
         float fit = Math.min(maxW / 1024.0F, maxH / 591.0F) * zoom;
         int dw = Math.max(1, (int)(1024.0F * fit));
         int dh = Math.max(1, (int)(591.0F * fit));
         int cx = 480;
         int cy = (int)(centerY + bobY);
         long now = Util.getMillis();
         float breath = (float)Math.sin(now / 620.0);
         this.drawLogoReticle(g, cx, cy, (int)(dw * 0.62F), (int)(dh * 0.92F), now, a * 0.32F);
         PoseStack pose = g.pose();
         pose.pushPose();
         pose.translate(cx, cy, 0.0F);
         RenderSystem.enableBlend();
         float glow = 0.5F + 0.5F * (float)Math.sin(now / 1050.0);
         RenderSystem.blendFunc(SourceFactor.SRC_ALPHA, DestFactor.ONE);
         RenderSystem.setShaderColor(0.5F, 0.82F, 1.15F, a * (0.13F + 0.07F * glow));
         g.blit(LOGO, (int)(-dw * 0.515F), (int)(-dh * 0.515F), 0.0F, 0.0F, (int)(dw * 1.03F), (int)(dh * 1.03F), dw, dh);
         RenderSystem.setShaderColor(0.35F, 0.62F, 1.0F, a * (0.07F + 0.04F * glow));
         g.blit(LOGO, (int)(-dw * 0.545F), (int)(-dh * 0.545F), 0.0F, 0.0F, (int)(dw * 1.09F), (int)(dh * 1.09F), dw, dh);
         RenderSystem.defaultBlendFunc();
         float sheen = 1.0F + 0.13F * (0.5F + 0.5F * (float)Math.sin(now / 780.0)) + 0.02F * breath;
         RenderSystem.setShaderColor(sheen, sheen, sheen + 0.05F, a);
         g.blit(LOGO, -dw / 2, -dh / 2, 0.0F, 0.0F, dw, dh, dw, dh);
         if (a > 0.35F) {
            RenderSystem.blendFunc(SourceFactor.SRC_ALPHA, DestFactor.ONE);
            RenderSystem.setShaderColor(0.35F, 0.85F, 1.3F, a * 0.09F);
            g.blit(LOGO, -dw / 2 - 2, -dh / 2, 0.0F, 0.0F, dw, dh, dw, dh);
            RenderSystem.setShaderColor(1.3F, 0.62F, 0.35F, a * 0.06F);
            g.blit(LOGO, -dw / 2 + 2, -dh / 2, 0.0F, 0.0F, dw, dh, dw, dh);
            RenderSystem.defaultBlendFunc();
         }

         long scan = now % 2800L;
         if (scan < 900L && a > 0.5F) {
            float p = (float)scan / 900.0F;
            int ly = (int)(-dh / 2.0F + p * dh);
            RenderSystem.blendFunc(SourceFactor.SRC_ALPHA, DestFactor.ONE);
            RenderSystem.setShaderColor(0.6F, 0.9F, 1.2F, a * 0.3F * (float)Math.sin(Math.PI * p));
            g.fill(-dw / 2, ly, dw / 2, ly + 2, -1);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.defaultBlendFunc();
         }

         long glitch = now % 5500L;
         if (glitch < 110L && a > 0.4F) {
            int jitter = glitch < 55L ? 3 : -2;
            RenderSystem.blendFunc(SourceFactor.SRC_ALPHA, DestFactor.ONE);
            RenderSystem.setShaderColor(0.45F, 0.85F, 1.35F, a * 0.35F);
            g.blit(LOGO, -dw / 2 + jitter, -dh / 2, 0.0F, 0.0F, dw, dh, dw, dh);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.defaultBlendFunc();
         }

         RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
         RenderSystem.disableBlend();
         pose.popPose();

         for (int i = 0; i < 10; i++) {
            double ang = now / (2400.0 + i * 310.0) + i * 2.399;
            double rad = 0.62 + 0.16 * Math.sin(now / (1700.0 + i * 220.0) + i);
            int sx = cx + (int)(Math.cos(ang) * dw * rad);
            int sy = cy + (int)(Math.sin(ang) * dh * rad * 0.9);
            float tw = 0.4F + 0.6F * (float)Math.abs(Math.sin(now / 700.0 + i * 1.3));
            g.fill(sx, sy, sx + 2, sy + 2, withAlpha(i % 3 == 0 ? 10217471 : 16777215, a * tw * 0.55F));
         }
      }
   }

   private void drawLogoReticle(GuiGraphics g, int cx, int cy, int rx, int ry, long now, float alpha) {
      int color = withAlpha(-13058568, alpha);
      int segments = 64;
      double rot = now / 11000.0 * Math.PI * 2.0;

      for (int i = 0; i < segments; i++) {
         if ((i / 4 & 1) != 0) {
            double ang = rot + i * ((Math.PI * 2) / segments);
            int x = (int)(cx + Math.cos(ang) * rx);
            int y = (int)(cy + Math.sin(ang) * ry);
            g.fill(x, y, x + 2, y + 2, color);
         }
      }

      int bracket = 12;
      int[] xs = new int[]{cx - rx, cx + rx};
      int[] ys = new int[]{cy - ry, cy + ry};

      for (int bx : xs) {
         for (int by : ys) {
            int dx = bx < cx ? 1 : -1;
            int dy = by < cy ? 1 : -1;
            g.fill(Math.min(bx, bx + dx * bracket), by, Math.max(bx, bx + dx * bracket), by + 1, color);
            g.fill(bx, Math.min(by, by + dy * bracket), bx + 1, Math.max(by, by + dy * bracket), color);
         }
      }
   }

   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      this.uiScale = Math.min(this.width / 960.0F, this.height / 540.0F);
      this.originX = (this.width - 960.0F * this.uiScale) * 0.5F;
      this.originY = (this.height - 540.0F * this.uiScale) * 0.5F;
      g.fill(0, 0, this.width, this.height, -16579061);
      g.pose().pushPose();
      g.pose().translate(this.originX, this.originY, 0.0F);
      g.pose().scale(this.uiScale, this.uiScale, 1.0F);

      try {
         this.renderStage(g, (mouseX - this.originX) / this.uiScale, (mouseY - this.originY) / this.uiScale, partialTick);
      } finally {
         g.pose().popPose();
      }
   }

   private void renderStage(GuiGraphics g, float mouseX, float mouseY, float partialTick) {
      if (this.bootStart < 0L) {
         if (this.minecraft.getOverlay() != null) {
            g.fill(0, 0, 960, 540, -16579061);
            return;
         }

         this.bootStart = Util.getMillis();
         this.startWind();
         this.openedAt = this.bootStart + 5200L;
      }

      float boot = progress(this.bootStart, 5200L);
      if (boot < 1.0F) {
         this.renderBackdrop(g, 0.25F + 1.25F * smooth(boot / 0.28F), 1.0F);
         this.renderBoot(g, boot);
      } else if (!this.continueClicked) {
         this.renderBackdrop(g, -0.3F, 0.9F);
         this.renderReady(g);
      } else if (this.closingAt >= 0L && progress(this.closingAt, 320L) >= 1.0F) {
         this.finish();
      } else {
         float open = easeOut(progress(this.openedAt, 430L));
         float close = this.closingAt < 0L ? 0.0F : easeIn(progress(this.closingAt, 320L));
         float alpha = open * (1.0F - close);
         float warp = -0.35F;
         if (this.boomAt > 0L) {
            float blend = smooth(Math.min(1.0F, (float)(Util.getMillis() - this.boomAt) / 700.0F));
            warp = 1.6F + -1.95F * blend;
         }

         this.renderBackdrop(g, warp, 0.85F);
         g.fill(0, 0, 960, 540, 1711276032);
         if (this.boomAt > 0L) {
            long elapsed = Util.getMillis() - this.boomAt;
            if (elapsed < 800L) {
               float p = (float)elapsed / 800.0F;
               int cx = 480;
               int cy = 270;
               double maxR = Math.sqrt(cx * cx + cy * cy) * 1.45;

               for (int ring = 0; ring < 2; ring++) {
                  double rr = maxR * (0.3 + 0.7 * p) * (ring == 0 ? 1.0 : 0.68);
                  int a = (int)(230.0F * (1.0F - p) * (ring == 0 ? 1.0F : 0.55F));
                  this.drawRing(g, cx, cy, rr, rr * 0.62, a, 16777215);
               }

               int fa = (int)(200.0F * (1.0F - p));
               g.fill(0, 0, 960, 540, fa << 24 | 16777215);
            }
         }

         float headY = 62.100002F;
         int centerX = 480;
         this.textCenteredTracked(g, "首次设置", centerX, headY, 17.0F, withAlpha(-1510657, alpha), 0.1F);
         this.textCentered(g, "FIRST RUN SETUP", centerX, headY + 15.0F, 7.5F, withAlpha(-7362876, alpha * 0.85F));
         g.fill(centerX - 74, (int)headY + 23, centerX + 74, (int)headY + 24, withAlpha(-13877412, alpha));
         if (this.setupPage == 0) {
            this.textCentered(g, "选择区块跳过策略", centerX, headY + 42.0F, 11.0F, withAlpha(-1510657, alpha * 0.95F));
            this.textCentered(g, "高速飞行时可以跳过区块加载，换取帧率；关闭则逐块加载真实区块", centerX, headY + 58.0F, 7.0F, withAlpha(-7362876, alpha * 0.9F));
         } else {
            this.textCentered(g, "选择界面风格", centerX, headY + 42.0F, 11.0F, withAlpha(-1510657, alpha * 0.95F));
            this.textCentered(g, "控制面板和 HUD 的外观，功能完全一致；之后也能在面板右上角随时切换", centerX, headY + 58.0F, 7.0F, withAlpha(-7362876, alpha * 0.9F));
         }

         long now = Util.getMillis();
         float openPage = this.setupPage == 0 ? open : easeOut(progress(this.pageAt, 320L));
         float cardAlphaBase = 1.0F - close;
         int indexHover = this.cardAt(mouseX, mouseY);

         for (int i = 0; i < 2; i++) {
            float stagger = smooth((openPage - i * 0.12F) / 0.55F);
            if (!(stagger <= 0.0F)) {
               int x = this.cardX(i);
               int y = this.cardY + (int)((1.0F - stagger) * 26.0F) + (int)(close * 18.0F);
               float hovTarget = indexHover == i ? 1.0F : 0.0F;
               this.hover[i] = this.hover[i] + (hovTarget - this.hover[i]) * 0.18F;
               if (this.setupPage == 0) {
                  this.drawCard(g, i, x, y, alpha * stagger * cardAlphaBase, this.hover[i], now);
               } else {
                  this.drawStyleCard(g, i, x, y, alpha * stagger * cardAlphaBase, this.hover[i], now);
               }
            }
         }

         float footerY = this.cardY + this.cardH + 44.0F;
         String hint = this.setupPage == 0 ? "点击卡片进入下一步" : "点击卡片完成设置";
         this.textCentered(g, hint, centerX, footerY, 8.2F, withAlpha(-1510657, alpha * 0.75F));
         String pageLine = this.setupPage + 1 + " / 2" + (this.setupPage > 0 ? "    ·    ESC 返回上一步" : "");
         this.textCentered(g, pageLine, centerX, footerY + 14.0F, 6.4F, withAlpha(-7362876, alpha * 0.7F));
      }
   }

   private void drawStyleCard(GuiGraphics g, int index, int x, int y, float alpha, float hoverAmount, long now) {
      boolean selected = this.styleChoice != null && this.styleChoice == (index == 1);
      float lift = hoverAmount * 3.0F;
      y -= (int)lift;
      int panelColor = selected ? -233691873 : -234154976;
      if (hoverAmount > 0.01F) {
         panelColor = lerpColor(panelColor, -233166016, hoverAmount * 0.85F);
      }

      int a = (int)(alpha * 255.0F);
      g.fill(x, y, x + this.cardW, y + this.cardH, a << 24 | panelColor & 16777215);
      int bracket = selected ? -11020636 : (hoverAmount > 0.4F ? -13058568 : -13877412);
      int bAlpha = (int)(alpha * (selected ? 240.0F : 150.0F + 105.0F * hoverAmount));
      int bc = bAlpha << 24 | bracket & 16777215;
      int bl = 10;
      g.fill(x, y, x + bl, y + 1, bc);
      g.fill(x, y, x + 1, y + bl, bc);
      g.fill(x + this.cardW - bl, y, x + this.cardW, y + 1, bc);
      g.fill(x + this.cardW - 1, y, x + this.cardW, y + bl, bc);
      g.fill(x, y + this.cardH - 1, x + bl, y + this.cardH, bc);
      g.fill(x, y + this.cardH - bl, x + 1, y + this.cardH, bc);
      g.fill(x + this.cardW - bl, y + this.cardH - 1, x + this.cardW, y + this.cardH, bc);
      g.fill(x + this.cardW - 1, y + this.cardH - bl, x + this.cardW, y + this.cardH, bc);
      int previewH = (int)(this.cardH * 0.4F);
      this.drawStylePreview(g, x + 14, y + 14, this.cardW - 28, previewH, alpha, index == 1);
      int textY = y + 14 + previewH + 16;
      String title = index == 0 ? "现代风格" : "原版风格";
      String subtitle = index == 0 ? "MACH" : "VANILLA";
      this.textCenteredTracked(g, title, x + this.cardW / 2, textY, 10.0F, withAlpha(selected ? -11020636 : -1510657, alpha), 0.06F);
      this.textCentered(g, subtitle, x + this.cardW / 2, textY + 12.0F, 6.0F, withAlpha(-7362876, alpha * 0.8F));
      String[] lines = index == 0 ? new String[]{"白纸面板 · 蓝色强调", "光晕与滑入动画", "控制面板 / HUD 原设计"} : new String[]{"深色菜单底 · 灰色浮雕", "原版点阵字体 · 无光晕", "布局紧凑、读数干净"};
      int lineY = textY + 28;

      for (String line : lines) {
         this.textCentered(g, line, x + this.cardW / 2, lineY, 6.8F, withAlpha(-7362876, alpha * 0.92F));
         lineY += 12;
      }

      if (selected) {
         float check = smooth(Math.min(1.0F, progress(this.choiceAt, 260L)));
         this.text(g, "✓", x + this.cardW - 30 + (1.0F - check) * 4.0F, y + 26.0F, 16.0F * (0.7F + 0.3F * check), withAlpha(-11020636, alpha * check));
      }

      if (hoverAmount > 0.6F && !selected) {
         g.renderOutline(x, y, this.cardW, this.cardH, withAlpha(-13058568, alpha * 0.4F));
      }
   }

   private void drawStylePreview(GuiGraphics g, int x, int y, int w, int h, float alpha, boolean vanilla) {
      g.fill(x, y, x + w, y + h, (int)(alpha * 70.0F) << 24 | 329741);
      g.renderOutline(x, y, w, h, withAlpha(-13877412, alpha * 0.9F));
      int px = x + (int)(w * 0.16F);
      int py = y + (int)(h * 0.18F);
      int pw = (int)(w * 0.68F);
      int ph = (int)(h * 0.64F);
      if (!vanilla) {
         g.fill(px, py, px + pw, py + ph, (int)(alpha * 235.0F) << 24 | 16251902);
         g.renderOutline(px, py, pw, ph, withAlpha(2781096, alpha * 0.55F));
         g.fill(px + 6, py + 6, px + pw - 6, py + 8, withAlpha(2781096, alpha * 0.85F));
         g.fill(px + 6, py + 12, px + 6 + (int)(pw * 0.42F), py + 14, withAlpha(2781096, alpha * 0.55F));
         g.fill(px + 6, py + 17, px + 6 + (int)(pw * 0.58F), py + 19, withAlpha(2781096, alpha * 0.35F));
         g.fill(px + 6, py + 23, px + 6 + (int)(pw * 0.3F), py + 27, withAlpha(2781096, alpha * 0.75F));
      } else {
         g.fill(px, py, px + pw, py + ph, (int)(alpha * 235.0F) << 24 | 1052688);
         g.renderOutline(px, py, pw, ph, withAlpha(10132122, alpha * 0.6F));
         int bh = Math.max(5, ph / 5);

         for (int i = 0; i < 2; i++) {
            int by = py + 6 + i * (bh + 4);
            g.fill(px + 6, by, px + pw - 6, by + bh, withAlpha(9145227, alpha));
            g.fill(px + 6, by, px + pw - 6, by + 1, withAlpha(12632256, alpha));
            g.fill(px + 6, by + bh - 1, px + pw - 6, by + bh, withAlpha(4868682, alpha));
         }

         g.fill(px + 6, py + ph - 9, px + 6 + (int)(pw * 0.5F), py + ph - 7, withAlpha(8191100, alpha * 0.85F));
      }
   }

   private void renderBoot(GuiGraphics g, float t) {
      int cx = 480;
      float fade = 1.0F - smooth((t - 0.88F) / 0.12F);
      float in = smooth(t / 0.18F);
      this.drawLogo(g, 1.0F + 0.2F * (1.0F - in), in * fade, 2.0F * breathe(), 216.0F);
      this.textCenteredTracked(g, "马赫计划 · 超音速飞行系统", cx, 312.0F, 9.0F, withAlpha(-7362876, fade * in), 0.16F);
      int logY = 367;
      int lines = 0;

      for (int i = 0; i < BOOT_LINES.length; i++) {
         float lineIn = smooth((t - 0.16F - i * 0.14F) / 0.1F);
         if (!(lineIn <= 0.0F)) {
            lines++;
            String prefix = "> ";
            String s = prefix + BOOT_LINES[i];
            String typed = s.substring(0, Math.max(1, (int)(s.length() * Math.min(1.0F, lineIn * 1.6F))));
            this.text(g, typed, cx - 150.0F, logY + i * 13.0F, 7.0F, withAlpha(i == BOOT_LINES.length - 1 ? -11020636 : -7362876, fade * 0.95F));
         }
      }

      if (lines == 0) {
         this.text(g, "> 初始化", cx - 150.0F, logY, 7.0F, withAlpha(-7362876, fade));
      }

      float barP = smooth((t - 0.1F) / 0.7F);
      int barY = logY + BOOT_LINES.length * 13 + 14;
      int barW = 300;
      g.fill(cx - barW / 2, barY, cx + barW / 2, barY + 2, withAlpha(-13877412, fade * 0.9F));
      int filled = (int)(barW * barP);
      if (filled > 0) {
         g.fill(cx - barW / 2, barY, cx - barW / 2 + filled, barY + 2, withAlpha(-13058568, fade * 0.95F));
         g.fill(cx - barW / 2 + filled - 2, barY - 2, cx - barW / 2 + filled, barY + 4, withAlpha(-1510657, fade));
      }

      this.textCentered(g, (int)(barP * 100.0F) + "%", cx, barY + 16.0F, 6.4F, withAlpha(-7362876, fade * 0.9F));
      this.textCentered(g, "点击鼠标跳过", cx, 478.0F, 6.6F, withAlpha(-7362876, 0.45F + 0.25F * (float)Math.sin(Util.getMillis() / 340.0)));
   }

   private void renderReady(GuiGraphics g) {
      int cx = 480;
      float breath = breathe();
      this.drawLogo(g, 1.0F + 0.012F * breath, 1.0F, 3.0F * breath, 226.79999F);
      this.textCenteredTracked(g, "马赫计划 · 超音速飞行系统", cx, 322.8F, 9.5F, withAlpha(-7362876, 0.95F), 0.16F);
      float pulse = 0.5F + 0.5F * (float)Math.sin(Util.getMillis() / 300.0);
      this.textCenteredTracked(g, "点击鼠标继续", cx, 399.6F, 10.0F, withAlpha(-673470, 0.55F + 0.45F * pulse), 0.1F);
      g.fill(cx - (int)(40.0F * (0.4F + 0.6F * pulse)), 408, cx + (int)(40.0F * (0.4F + 0.6F * pulse)), 409, withAlpha(-673470, 0.25F + 0.25F * pulse));
   }

   private static float breathe() {
      return (float)Math.sin(Util.getMillis() / 620.0);
   }

   private int cardX(int index) {
      int total = this.cardW * 2 + this.gap;
      int x0 = 480 - total / 2;
      return x0 + index * (this.cardW + this.gap);
   }

   private void drawCard(GuiGraphics g, int index, int x, int y, float alpha, float hoverAmount, long now) {
      boolean selected = this.pageSelected(index);
      float lift = hoverAmount * 3.0F;
      y -= (int)lift;
      int panelColor = selected ? -233691873 : -234154976;
      if (hoverAmount > 0.01F) {
         panelColor = lerpColor(panelColor, -233166016, hoverAmount * 0.85F);
      }

      int a = (int)(alpha * 255.0F);
      g.fill(x, y, x + this.cardW, y + this.cardH, a << 24 | panelColor & 16777215);
      int bracket = selected ? -11020636 : (hoverAmount > 0.4F ? -13058568 : -13877412);
      int bAlpha = (int)(alpha * (selected ? 240.0F : 150.0F + 105.0F * hoverAmount));
      int bc = bAlpha << 24 | bracket & 16777215;
      int bl = 10;
      g.fill(x, y, x + bl, y + 1, bc);
      g.fill(x, y, x + 1, y + bl, bc);
      g.fill(x + this.cardW - bl, y, x + this.cardW, y + 1, bc);
      g.fill(x + this.cardW - 1, y, x + this.cardW, y + bl, bc);
      g.fill(x, y + this.cardH - 1, x + bl, y + this.cardH, bc);
      g.fill(x, y + this.cardH - bl, x + 1, y + this.cardH, bc);
      g.fill(x + this.cardW - bl, y + this.cardH - 1, x + this.cardW, y + this.cardH, bc);
      g.fill(x + this.cardW - 1, y + this.cardH - bl, x + this.cardW, y + this.cardH, bc);
      int imageW = this.cardW - 20;
      int imageH = (int)(imageW * 0.62F);
      int imgX = x + 10;
      int imgY = y + 10;
      g.blit(this.artFor(index), imgX, imgY, 0.0F, 0.0F, imageW, imageH, imageW, imageH);
      g.fill(imgX, imgY, imgX + imageW, imgY + imageH, (int)(alpha * 90.0F) << 24 | 329741);
      int scanY = imgY + (int)((now / 26.0 + index * 37.0) % Math.max(1, imageH));
      g.fill(imgX, scanY, imgX + imageW, scanY + 1, withAlpha(-13058568, alpha * 0.35F));
      g.renderOutline(imgX, imgY, imageW, imageH, withAlpha(-13877412, alpha * 0.9F));
      int textY = imgY + imageH + 16;
      String title = index == 0 ? "启用区块跳过" : "不启用区块跳过";
      String subtitle = index == 0 ? "SKIP CHUNKS" : "STREAM CHUNKS";
      this.textCenteredTracked(g, title, x + this.cardW / 2, textY, 11.0F, withAlpha(selected ? -11020636 : -1510657, alpha), 0.06F);
      this.textCentered(g, subtitle, x + this.cardW / 2, textY + 14.0F, 6.2F, withAlpha(-7362876, alpha * 0.8F));
      List<String> lines = index == 0 ? List.of("高速飞行时跳过区块加载", "帧率最高，推荐探索与长途", "需要 Distant Horizons 补画") : List.of("逐块加载真实区块", "高速时可能卡顿", "适合已探索区域的低速飞行");
      int lineY = textY + 34;

      for (String line : lines) {
         this.textCentered(g, line, x + this.cardW / 2, lineY, 7.0F, withAlpha(-7362876, alpha * 0.92F));
         lineY += 12;
      }

      if (selected) {
         float check = smooth(Math.min(1.0F, progress(this.choiceAt, 260L)));
         int checkSize = 16;
         int checkX = x + this.cardW - 30;
         int checkY = y + 14;
         this.text(g, "✓", checkX + (1.0F - check) * 4.0F, checkY + 12.0F, checkSize * (0.7F + 0.3F * check), withAlpha(-11020636, alpha * check));
      }
   }

   private boolean pageSelected(int index) {
      return this.skipChoice != null && this.skipChoice == (index == 0);
   }

   private ResourceLocation artFor(int index) {
      return index == 0 ? ART_SKIP_ON : ART_SKIP_OFF;
   }

   private void text(GuiGraphics g, String value, float x, float baselineY, float size, int color) {
      if (!MsdfFont.available() || !MsdfFont.supports(value, size) || !MsdfFont.draw(g, value, x, baselineY, size, color)) {
         this.drawVanilla(g, value, x, baselineY - size * 0.82F, size, color, false);
      }
   }

   private void textCentered(GuiGraphics g, String value, float centerX, float baselineY, float size, int color) {
      float width = msdfWidth(value, size, 0.0F);
      this.text(g, value, centerX - width * 0.5F, baselineY, size, color);
   }

   private void textCenteredTracked(GuiGraphics g, String value, float centerX, float baselineY, float size, int color, float trackingEm) {
      float width = msdfWidth(value, size, trackingEm);
      float x = centerX - width * 0.5F;
      if (!MsdfFont.available() || !MsdfFont.supports(value, size) || !MsdfFont.drawTracked(g, value, x, baselineY, size, color, trackingEm)) {
         this.text(g, value, x, baselineY, size, color);
      }
   }

   private static float msdfWidth(String value, float size, float trackingEm) {
      if (MsdfFont.available()) {
         float width = MsdfFont.width(value, size);
         if (trackingEm != 0.0F && value.length() > 1) {
            width += trackingEm * size * (value.length() - 1);
         }

         return width;
      } else {
         Minecraft mc = Minecraft.getInstance();
         return mc.font.width(value) * size / 9.0F;
      }
   }

   private void drawVanilla(GuiGraphics g, String value, float x, float y, float size, int color, boolean centered) {
      PoseStack pose = g.pose();
      pose.pushPose();
      pose.translate(x, y, 0.0F);
      float scale = size / 9.0F;
      pose.scale(scale, scale, 1.0F);
      int width = this.font.width(value);
      g.drawString(this.font, value, centered ? -width / 2 : 0, 0, color, false);
      pose.popPose();
   }

   private boolean bootRunning() {
      return this.bootStart >= 0L && progress(this.bootStart, 5200L) < 1.0F;
   }

   private void skipBoot() {
      if (this.bootRunning()) {
         this.bootStart = Util.getMillis() - 5200L;
         this.openedAt = Util.getMillis();
         this.boomPlayed = true;
         this.boomAt = -1L;
      }
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (this.bootRunning()) {
         this.skipBoot();
         return true;
      } else if (!this.continueClicked && button == 0) {
         this.continueClicked = true;
         this.openedAt = Util.getMillis();
         this.playClick();
         this.stopWind();
         this.boomPlayed = true;
         this.boomAt = Util.getMillis();
         this.playBoom();
         return true;
      } else if (this.closingAt < 0L && button == 0) {
         double stageX = (mouseX - this.originX) / Math.max(0.001F, this.uiScale);
         double stageY = (mouseY - this.originY) / Math.max(0.001F, this.uiScale);
         int index = this.cardAt(stageX, stageY);
         if (index < 0) {
            return super.mouseClicked(mouseX, mouseY, button);
         } else if (this.setupPage == 0) {
            this.playClick();
            this.skipChoice = index == 0;
            this.choiceAt = Util.getMillis();
            this.setupPage = 1;
            this.pageAt = Util.getMillis();
            this.hover[0] = 0.0F;
            this.hover[1] = 0.0F;
            return true;
         } else if (this.styleChoice != null) {
            return true;
         } else {
            this.playClick();
            this.styleChoice = index == 1;
            this.choiceAt = Util.getMillis();
            this.beginClose();
            return true;
         }
      } else {
         return super.mouseClicked(mouseX, mouseY, button);
      }
   }

   public void mouseMoved(double mouseX, double mouseY) {
      if (this.continueClicked && this.closingAt < 0L) {
         boolean selectable = this.setupPage == 0 || this.styleChoice == null;
         double stageX = (mouseX - this.originX) / Math.max(0.001F, this.uiScale);
         double stageY = (mouseY - this.originY) / Math.max(0.001F, this.uiScale);
         int index = selectable ? this.cardAt(stageX, stageY) : -1;
         if (index != this.lastHover) {
            this.lastHover = index;
            if (index >= 0) {
               this.playHover();
            }
         }

         super.mouseMoved(mouseX, mouseY);
      } else {
         this.lastHover = -1;
         super.mouseMoved(mouseX, mouseY);
      }
   }

   private int cardAt(double mouseX, double mouseY) {
      for (int i = 0; i < 2; i++) {
         int x = this.cardX(i);
         if (mouseX >= x && mouseX < x + this.cardW && mouseY >= this.cardY - 4 && mouseY < this.cardY + this.cardH + 4) {
            return i;
         }
      }

      return -1;
   }

   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      if (this.bootRunning()) {
         this.skipBoot();
         return true;
      } else if (this.continueClicked) {
         if (keyCode == 256) {
            if (this.closingAt >= 0L) {
               return true;
            } else {
               if (this.setupPage > 0) {
                  this.setupPage = 0;
                  this.pageAt = Util.getMillis();
                  this.hover[0] = 0.0F;
                  this.hover[1] = 0.0F;
                  this.playClick();
               } else {
                  this.beginClose();
               }

               return true;
            }
         } else {
            return super.keyPressed(keyCode, scanCode, modifiers);
         }
      } else {
         if (keyCode == 256 || keyCode == 32 || keyCode == 257) {
            this.continueClicked = true;
            this.openedAt = Util.getMillis();
            this.playClick();
            this.stopWind();
            this.boomPlayed = true;
            this.boomAt = Util.getMillis();
            this.playBoom();
         }

         return true;
      }
   }

   public void onClose() {
      this.beginClose();
   }

   public void removed() {
      this.stopWind();
      super.removed();
   }

   private void beginClose() {
      if (this.closingAt < 0L) {
         this.closingAt = Util.getMillis();
      }
   }

   private void finish() {
      this.stopWind();
      this.applyChoices();
      OnboardingHandler.markCompleted();
      this.minecraft.setScreen(new TitleScreen());
   }

   private void applyChoices() {
      if (FxConfig.SPEC.isLoaded()) {
         if (this.skipChoice != null) {
            FxConfig.setChunkSkipForAll(this.skipChoice);
         }

         if (this.styleChoice != null) {
            UiSkin.set(this.styleChoice);
         }

         FxConfig.setValue(FxConfig.FLIGHT_CONTROL_MODE, FxConfig.FlightControlMode.REALISTIC);
         FxConfig.saveClient();
      }
   }

   private void startWind() {
      if (this.wind == null) {
         this.wind = new WindLoopSound((SoundEvent)ElytraFlightFx.WIND_STAGE1.get());
         this.wind.setTarget(0.2F, 1.0F);
         Minecraft.getInstance().getSoundManager().play(this.wind);
      }
   }

   private void stopWind() {
      if (this.wind != null) {
         this.wind.fadeOut();
         this.wind = null;
      }
   }

   private void playHover() {
      Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI((SoundEvent)SoundEvents.UI_BUTTON_CLICK.value(), 1.7F, 0.25F));
   }

   private void playClick() {
      Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI((SoundEvent)SoundEvents.UI_BUTTON_CLICK.value(), 1.05F, 0.65F));
   }

   private void playBoom() {
      Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI((SoundEvent)ElytraFlightFx.BOOM_STAGE2.get(), 1.0F, 0.48F));
   }

   private static float progress(long start, long durationMs) {
      return start < 0L ? 0.0F : Math.max(0.0F, Math.min(1.0F, (float)(Util.getMillis() - start) / (float)durationMs));
   }

   private static float smooth(float t) {
      float x = Math.max(0.0F, Math.min(1.0F, t));
      return x * x * (3.0F - 2.0F * x);
   }

   private static float easeOut(float t) {
      float x = Math.max(0.0F, Math.min(1.0F, t));
      return 1.0F - (1.0F - x) * (1.0F - x);
   }

   private static float easeIn(float t) {
      float x = Math.max(0.0F, Math.min(1.0F, t));
      return x * x;
   }

   private static int withAlpha(int color, float alpha) {
      int a = (int)(Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F);
      return a << 24 | color & 16777215;
   }

   private static int lerpColor(int a, int b, float t) {
      float x = Math.max(0.0F, Math.min(1.0F, t));
      int aa = a >>> 24 & 0xFF;
      int ar = a >>> 16 & 0xFF;
      int ag = a >>> 8 & 0xFF;
      int ab = a & 0xFF;
      int ba = b >>> 24 & 0xFF;
      int br = b >>> 16 & 0xFF;
      int bg = b >>> 8 & 0xFF;
      int bb = b & 0xFF;
      return (int)(aa + (ba - aa) * x) << 24 | (int)(ar + (br - ar) * x) << 16 | (int)(ag + (bg - ag) * x) << 8 | (int)(ab + (bb - ab) * x);
   }

   private void drawRing(GuiGraphics g, int cx, int cy, double rx, double ry, int alpha, int rgb) {
      if (alpha > 3) {
         int steps = 150;
         int color = alpha << 24 | rgb & 16777215;

         for (int i = 0; i < steps; i++) {
            double ang = (Math.PI * 2) * i / steps;
            int x = (int)(cx + Math.cos(ang) * rx);
            int y = (int)(cy + Math.sin(ang) * ry);
            g.fill(x, y, x + 2, y + 2, color);
         }
      }
   }
}
