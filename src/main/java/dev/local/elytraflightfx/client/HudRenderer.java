package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.FxTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Post;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

public class HudRenderer {
   private static final double KMH_PER_BLOCK_PER_TICK = 72.0;
   private static final double MACH_PER_BLOCK_PER_TICK = 0.05830903790087463;
   private static final int COLUMN_SPACING = 130;
   private static final float BIG_SCALE = 1.6F;
   private static final float UNIT_SCALE = 0.8F;
   private static final float SMALL_SCALE = 0.8F;
   private static final int SMALL_ROW = 23;
   private static final int BAR_WIDTH = 170;
   private static final float TAG_SCALE = 0.62F;
   private static final String STAGE_HOVER = "悬停";
   private static final String STAGE_CRUISE = "巡空";
   private static final String STAGE_PUSH = "推进";
   private static final String STAGE_MAX = "极限推进";
   private static final String STAGE_OVERDRIVE = "超限推进";
   private static final String LABEL_CHUNK = "区块未加载";
   private static Vec3 lastSamplePos;
   private static long lastSampleTick = -1L;
   private static double measuredSpeed;
   private static double measuredVertical;
   private static int lastBarX;
   private static int lastBarY;
   private static int lastBarWidth;
   private static float statusOpen;
   private static long statusFrameNanos;
   private static float chargeVis;
   private static boolean wasCharging;
   private static final float PILL_OPEN = 0.07F;
   private static final int[] FONT_SIZES = new int[]{12, 20, 30, 40, 60};
   private static final ResourceLocation[] FONTS = new ResourceLocation[FONT_SIZES.length];
   private static final ResourceLocation[] CJK_FONTS = new ResourceLocation[FONT_SIZES.length];
   private static final int[] SPEC_SIZES;
   private static final ResourceLocation[][] SPEC_FONTS;

   public static double kmhPerBlockTick() {
      return 72.0;
   }

   public static double machPerBlockTick() {
      return 0.05830903790087463;
   }

   private static int colorBig() {
      return 0xFF000000 | FxTheme.text();
   }

   private static int colorSmall() {
      return 0xFF000000 | FxTheme.textDim();
   }

   private static int colorBlinkA() {
      return -1;
   }

   private static int colorBlinkB() {
      return 0xFF000000 | FxTheme.text();
   }

   @SubscribeEvent
   public void sampleSpeed(ClientTickEvent.Post event) {
      {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player != null && mc.level != null) {
            Vec3 pos = player.position();
            long now = mc.level.getGameTime();
            if (lastSamplePos != null && now == lastSampleTick + 1L) {
               double moved = pos.distanceTo(lastSamplePos);
               double teleportLimit = BorderDash.isActive()
                  ? 5000000.0
                  : Math.max(2000.0, FxConfig.SPEC.isLoaded() ? (Double)FxConfig.ABSOLUTE_SPEED_LIMIT.get() * 10.0 : 2000.0);
               if (moved < teleportLimit) {
                  measuredSpeed = moved;
                  measuredVertical = pos.y - lastSamplePos.y;
               }
            }

            lastSamplePos = pos;
            lastSampleTick = now;
         } else {
            lastSamplePos = null;
            measuredSpeed = 0.0;
         }
      }
   }

   @SubscribeEvent
   public void onRenderOverlay(Post event) {
      if (!UiSpecRenderer.enabled && !UiSpecRenderer.suspended) {
         if (event.getName().equals(VanillaGuiLayers.HOTBAR)) {
            if (!CountdownOverlay.impactActive()) {
               if (cfgBool(FxConfig.ENABLE_HUD, true)) {
                  Minecraft mc = Minecraft.getInstance();
                  LocalPlayer player = mc.player;
                  if (player != null && !mc.options.hideGui && !player.isSpectator()) {
                     boolean debugHud = HudDebugLink.active();
                     if (ElytraPhysics.wearingUnit(player) || debugHud) {
                        int stage = debugHud ? HudDebugLink.stage() : DabrBoost.getStage();
                        if (debugHud || stage != 0 || !cfgBool(FxConfig.HUD_ONLY_IN_OVERDRIVE, true)) {
                           Vec3 motion = player.getDeltaMovement();
                           double blocksPerTick = debugHud ? HudDebugLink.speedKmh() / 72.0 : measuredSpeed;
                           double kmh = blocksPerTick * 72.0;
                           double mach = blocksPerTick * 0.05830903790087463;
                           String stageLabel;
                           if (debugHud ? HudDebugLink.fallFlying() : player.isFallFlying()) {
                              stageLabel = switch (stage) {
                                 case 1 -> en("PUSH", "推进");
                                 case 2 -> en("MAX", "极限推进");
                                 case 3 -> en("OVERDRIVE", "超限推进");
                                 default -> en("CRUISE", "巡空");
                              };
                           } else {
                              stageLabel = en("HOVER", "悬停");
                           }

                           double altitude = debugHud ? HudDebugLink.altitude() : player.getY();
                           double time = (float)(mc.level == null ? 0L : mc.level.getGameTime()) + event.getPartialTick().getGameTimeDeltaPartialTick(false);
                           boolean blink = stage >= 3 && cfgBool(FxConfig.HUD_BLINK, true);
                           int color = blink ? (((int)(time / 2.0) & 1) == 0 ? colorBlinkA() : colorBlinkB()) : baseColor(stage);
                           int smallColor = blink ? color : colorSmall();
                           GuiGraphics graphics = event.getGuiGraphics();
                           Font font = mc.font;
                           int screenWidth = event.getGuiGraphics().guiWidth();
                           int screenHeight = event.getGuiGraphics().guiHeight();
                           HudLayout.ensureLoaded(screenWidth, screenHeight);
                           HudLayout.reloadIfChanged();
                           int cx = screenWidth / 2 + cfgInt(FxConfig.HUD_X, 0);
                           int baseY = screenHeight - 96 + cfgInt(FxConfig.HUD_Y, 0);
                           int smallY = baseY + 23;
                           int chargeX = 100;
                           int chargeY = screenHeight / 2;
                           if (HudLayout.visible(HudLayout.Element.CHARGE)) {
                              HudLayout.push(graphics, HudLayout.Element.CHARGE, chargeX, chargeY, true);
                              if (debugHud) {
                                 drawDebugCharge(graphics, font, chargeX, chargeY, time);
                              } else {
                                 drawOverheatStatus(graphics, font, chargeX, chargeY, time);
                              }

                              HudLayout.pop(graphics);
                           }

                           if (HudLayout.visible(HudLayout.Element.SPEED)) {
                              HudLayout.push(graphics, HudLayout.Element.SPEED, cx - 130 - 100, baseY + 10, true);
                              int leftAnchor = cx - 130;
                              String speedText = String.format("%.0f", kmh);
                              String speedUnit = "km/h";
                              int speedWidth = measure(font, speedText, 1.6F);
                              int unitWidth = measure(font, speedUnit, 0.8F);
                              int speedStart = leftAnchor - speedWidth - 3 - unitWidth;
                              drawScaled(graphics, font, speedText, speedStart, baseY, 1.6F, color);
                              drawScaled(
                                 graphics,
                                 font,
                                 speedUnit,
                                 speedStart + speedWidth + 3,
                                 baseY + Math.round(9.0F * 1.6F) - Math.round(9.0F * 0.8F),
                                 0.8F,
                                 smallColor
                              );
                              String machText = String.format("M %.2f", mach);
                              drawScaled(graphics, font, machText, leftAnchor - measure(font, machText, 0.8F), smallY, 0.8F, smallColor);
                              HudLayout.pop(graphics);
                           }

                           if (HudLayout.visible(HudLayout.Element.CHUNK)) {
                              HudLayout.push(graphics, HudLayout.Element.CHUNK, cx, smallY + 8, true);
                              String chunkLabel = null;
                              String chunkSubLabel = null;
                              float chunkAlpha = 1.0F;
                              if (debugHud) {
                                 String debugChunk = HudDebugLink.chunk();
                                 switch (debugChunk) {
                                    case "skipping":
                                       chunkLabel = en("CHUNK SKIPPING", "区块跳跃中");
                                       chunkSubLabel = en("LOD CONTACT OR HOVER LOADS", "撞到LOD或悬浮即加载");
                                       chunkAlpha = 0.06F + 0.94F * (0.5F + 0.5F * (float)Math.sin(time * 0.5));
                                       break;
                                    case "fallback":
                                       chunkLabel = en("GROUND CONTACT", "已触底");
                                       chunkSubLabel = en("LOADING CHUNKS", "加载区块中");
                                       chunkAlpha = 0.1F + 0.9F * (0.5F + 0.5F * (float)Math.sin(time * 0.45));
                                       break;
                                    case "terrain":
                                       chunkLabel = en("CHUNK LOADING", "区块加载中");
                                       chunkAlpha = 0.75F + 0.25F * (0.5F + 0.5F * (float)Math.sin(time * 0.2));
                                 }
                              } else if (ChunkSkip.isSkipping()) {
                                 chunkLabel = en("CHUNK SKIPPING", "区块跳跃中");
                                 chunkSubLabel = en("LOD CONTACT OR HOVER LOADS", "撞到LOD或悬浮即加载");
                                 chunkAlpha = 0.06F + 0.94F * (0.5F + 0.5F * (float)Math.sin(time * 0.5));
                              } else if (ChunkSkip.isSurfaceTpPending()) {
                                 chunkLabel = en("TP RESCUE", "传送救援中");
                                 chunkSubLabel = en("WAITING FOR SURFACE", "等待服务器定位地表");
                                 chunkAlpha = 0.22F + 0.78F * (0.5F + 0.5F * (float)Math.sin(time * 0.35));
                              } else if (ChunkSkip.isFallbackLoading()) {
                                 chunkLabel = en("GROUND CONTACT", "已触底");
                                 chunkSubLabel = en("LOADING CHUNKS", "加载区块中");
                                 chunkAlpha = 0.1F + 0.9F * (0.5F + 0.5F * (float)Math.sin(time * 0.45));
                              } else if (ChunkSkip.isLandingCountdownActive() || ChunkSkip.isTerrainLoading()) {
                                 chunkLabel = en("CHUNK LOADING", "区块加载中");
                                 chunkAlpha = 0.75F + 0.25F * (0.5F + 0.5F * (float)Math.sin(time * 0.2));
                              }

                              if (chunkLabel != null) {
                                 int alpha = (int)(255.0F * Math.max(0.0F, Math.min(1.0F, chunkAlpha)));
                                 drawScaled(graphics, font, chunkLabel, cx - measure(font, chunkLabel, 0.8F) / 2, smallY, 0.8F, alpha << 24 | 16777215);
                                 if (chunkSubLabel != null) {
                                    float subScale = 0.71999997F;
                                    int subY = smallY + Math.round(9.0F * 0.8F) + 1;
                                    int subAlpha = (int)((alpha & 0xFF) * 0.85F);
                                    drawScaled(
                                       graphics,
                                       font,
                                       chunkSubLabel,
                                       cx - measure(font, chunkSubLabel, subScale) / 2,
                                       subY,
                                       subScale,
                                       subAlpha << 24 | 16777215
                                    );
                                 }
                              }

                              HudLayout.pop(graphics);
                           }

                           if (HudLayout.visible(HudLayout.Element.ALTITUDE)) {
                              HudLayout.push(graphics, HudLayout.Element.ALTITUDE, cx + 130 + 100, baseY + 10, true);
                              int rightAnchor = cx + 130;
                              String altText = String.format("%.0f", altitude);
                              int altWidth = drawScaled(graphics, font, altText, rightAnchor, baseY, 1.6F, color);
                              float unitScale = 0.9F;
                              int unitY = (int)(baseY + 9.0F * 1.6F - 9.0F * unitScale);
                              drawScaled(graphics, font, "m", rightAnchor + altWidth + 3, unitY, unitScale, smallColor);
                              drawScaled(graphics, font, "STG " + stageLabel, rightAnchor, smallY, 0.8F, smallColor);
                              HudLayout.pop(graphics);
                           }

                           lastBarX = cx;
                           lastBarY = smallY + Math.round(9.0F * 0.8F) + 5;
                           lastBarWidth = 170;
                           if (HudLayout.visible(HudLayout.Element.ALTITUDE)) {
                              HudLayout.push(graphics, HudLayout.Element.ALTITUDE, cx + 130 + 100, baseY + 10, true);
                              int rightAnchor = cx + 130;
                              double vertical = debugHud ? HudDebugLink.vertical() : measuredVertical;
                              int arrowX = rightAnchor - 14;
                              int arrowY = baseY + 2;
                              if (vertical > 0.02) {
                                 drawArrow(graphics, arrowX, arrowY, true, color);
                              } else if (vertical < -0.02) {
                                 drawArrow(graphics, arrowX, arrowY, false, color);
                              } else {
                                 graphics.fill(arrowX, arrowY + 4, arrowX + 7, arrowY + 6, color);
                              }

                              HudLayout.pop(graphics);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public static int chargeBarX() {
      return lastBarX;
   }

   public static int chargeBarY() {
      return lastBarY;
   }

   public static int chargeBarWidth() {
      return lastBarWidth;
   }

   private static void drawOverheatStatus(GuiGraphics graphics, Font font, int cx, int y, double time) {
      boolean charging = Stage3Sequence.getState() == 1;
      boolean alarm = HeatAlarm.active();
      boolean overdrive = DabrBoost.getStage() == 3 && Stage3Sequence.isBurning();
      int cooldown = Math.max(0, DabrBoost.getCooldownTicks());
      int tagColour;
      String tag;
      if (alarm) {
         double pulse = 0.5 + 0.5 * Math.abs(Math.sin(time * 2.2));
         int alpha = (int)(255.0 * (0.45 + 0.55 * pulse));
         tag = en("OVERHEAT", "过热");
         tagColour = alpha << 24 | 16726830;
      } else if (overdrive) {
         double pulse = 0.5 + 0.5 * Math.abs(Math.sin(time * 1.4));
         int alpha = (int)(255.0 * (0.55 + 0.45 * pulse));
         tag = en("OVERDRIVE", "超限推进");
         tagColour = alpha << 24 | 15398655;
      } else if (charging) {
         tag = en("CHARGING", "充能");
         tagColour = -6498049;
      } else if (cooldown > 0) {
         tag = en("COOLDOWN", "冷却");
         tagColour = -9531488;
      } else {
         tag = en("READY", "就绪");
         tagColour = -8405025;
      }

      drawScaled(graphics, font, tag, cx - measure(font, tag, 0.62F) / 2, y - 10, 0.62F, tagColour);
      int halfMax = 85;
      if (!charging) {
         wasCharging = false;
      }

      boolean resting = !charging && !overdrive && cooldown <= 0;
      float targetOpen = resting ? 0.07F : 1.0F;
      long nowNanos = System.nanoTime();
      float statusDt = statusFrameNanos == 0L ? 0.016F : Math.min(0.1F, (float)(nowNanos - statusFrameNanos) / 1.0E9F);
      statusFrameNanos = nowNanos;
      statusOpen = statusOpen + (targetOpen - statusOpen) * Math.min(1.0F, statusDt * 9.0F);
      int openHalf = Math.max(5, Math.round(halfMax * statusOpen));
      if (resting) {
         float blink = 0.45F + 0.55F * (0.5F + 0.5F * (float)Math.sin(time * 0.25));
         drawPill(graphics, cx, y, 6, (int)(255.0F * blink) << 24 | 16777215);
      } else if (alarm) {
         graphics.fill(cx - halfMax, y, cx + halfMax, y + 2, 1142956064);
         double pulse = 0.5 + 0.5 * Math.abs(Math.sin(time * 2.2));
         int alpha = (int)(255.0 * (0.45 + 0.55 * pulse));
         graphics.fill(cx - halfMax, y, cx + halfMax, y + 2, alpha << 24 | 16726830);
      } else if (overdrive) {
         graphics.fill(cx - halfMax, y, cx + halfMax, y + 2, 1142956064);
         double pulse = 0.5 + 0.5 * Math.abs(Math.sin(time * 1.4));
         int alpha = (int)(255.0 * (0.55 + 0.45 * pulse));
         graphics.fill(cx - halfMax, y, cx + halfMax, y + 2, alpha << 24 | 15398655);
      } else if (charging) {
         int total = Math.max(1, Stage3Sequence.totalCountdownTicks());
         float targetCharge = 1.0F - Math.min(1.0F, (float)Stage3Sequence.countdownTicksLeft() / total);
         if (!wasCharging) {
            chargeVis = 0.0F;
            wasCharging = true;
         }

         chargeVis = chargeVis + (targetCharge - chargeVis) * Math.min(1.0F, statusDt * 14.0F);
         graphics.fill(cx - openHalf, y - 1, cx + openHalf, y, -2002200321);
         graphics.fill(cx - openHalf, y + 2, cx + openHalf, y + 3, -2002200321);
         int half = Math.round(openHalf * chargeVis);
         if (half > 0) {
            graphics.fill(cx - half, y, cx + half, y + 2, -4200449);
         }
      } else {
         int totalx = (int)Math.max(1L, cooldownTotalTicks());
         graphics.fill(cx - openHalf, y - 1, cx + openHalf, y, -2002200321);
         graphics.fill(cx - openHalf, y + 2, cx + openHalf, y + 3, -2002200321);
         int half = Math.round(openHalf * Math.min(1.0F, (float)cooldown / totalx));
         if (half > 0) {
            float pulseCooldown = 0.55F + 0.45F * Math.abs((float)Math.sin(time * 0.22));
            int alphaCooldown = (int)(255.0F * pulseCooldown);
            graphics.fill(cx - half, y, cx + half, y + 2, alphaCooldown << 24 | 8368383);
         }

         if (openHalf <= 7) {
            float blink = 0.45F + 0.55F * (0.5F + 0.5F * (float)Math.sin(time * 0.25));
            drawPill(graphics, cx, y, 6, (int)(255.0F * blink) << 24 | 16777215);
         }
      }
   }

   private static void drawDebugCharge(GuiGraphics graphics, Font font, int cx, int y, double time) {
      String state = HudDebugLink.charge();

      String tag = switch (state) {
         case "charging" -> en("CHARGING", "充能");
         case "cooldown" -> en("COOLDOWN", "冷却");
         case "overheat" -> en("OVERHEAT", "过热");
         case "overdrive" -> en("OVERDRIVE", "超限推进");
         default -> en("READY", "就绪");
      };

      int tagColour = switch (state) {
         case "overheat" -> -50386;
         case "cooldown" -> -9531488;
         case "overdrive" -> -1378561;
         default -> -6498049;
      };
      drawScaled(graphics, font, tag, cx - measure(font, tag, 0.62F) / 2, y - 10, 0.62F, tagColour);
      int halfMax = 85;
      float pulse = 0.5F + 0.5F * Math.abs((float)Math.sin(time * 1.4));
      int alpha = (int)(255.0F * (0.55F + 0.45F * pulse));
      switch (state) {
         case "charging": {
            float fill = (float)(0.5 + 0.5 * Math.sin(time * 0.9));
            graphics.fill(cx - halfMax, y - 1, cx + halfMax, y, -2002200321);
            graphics.fill(cx - halfMax, y + 2, cx + halfMax, y + 3, -2002200321);
            int half = Math.round(halfMax * fill);
            graphics.fill(cx - half, y, cx + half, y + 2, -4200449);
            break;
         }
         case "cooldown": {
            graphics.fill(cx - halfMax, y - 1, cx + halfMax, y, -2002200321);
            graphics.fill(cx - halfMax, y + 2, cx + halfMax, y + 3, -2002200321);
            int half = Math.round(halfMax * 0.55F);
            graphics.fill(cx - half, y, cx + half, y + 2, alpha << 24 | 8368383);
            break;
         }
         case "overheat":
            graphics.fill(cx - halfMax, y, cx + halfMax, y + 2, alpha << 24 | 16726830);
            break;
         case "overdrive":
            graphics.fill(cx - halfMax, y, cx + halfMax, y + 2, alpha << 24 | 15398655);
            break;
         default:
            float blink = 0.45F + 0.55F * (0.5F + 0.5F * (float)Math.sin(time * 0.25));
            drawPill(graphics, cx, y, 6, (int)(255.0F * blink) << 24 | 16777215);
      }
   }

   private static void drawPill(GuiGraphics graphics, int cx, int y, int halfWidth, int colour) {
      graphics.fill(cx - halfWidth, y, cx + halfWidth, y + 2, colour);
      graphics.fill(cx - halfWidth + 1, y - 1, cx + halfWidth - 1, y + 3, colour);
   }

   private static long cooldownTotalTicks() {
      return FxConfig.SPEC.isLoaded() ? Math.max(1, (Integer)FxConfig.STAGE3_COOLDOWN.get()) : 400L;
   }

   private static void drawArrow(GuiGraphics graphics, int x, int bottomY, boolean up, int colour) {
      int glow = (colour >>> 24 & 0xFF) / 3;
      int glowColour = glow << 24 | 3718648;
      int cx = x + 3;
      if (up) {
         line(graphics, cx - 3, bottomY + 7, cx, bottomY + 1, 3, glowColour);
         line(graphics, cx, bottomY + 1, cx + 3, bottomY + 7, 3, glowColour);
         line(graphics, cx - 3, bottomY + 7, cx, bottomY + 1, 1, colour);
         line(graphics, cx, bottomY + 1, cx + 3, bottomY + 7, 1, colour);
      } else {
         line(graphics, cx - 3, bottomY + 1, cx, bottomY + 7, 3, glowColour);
         line(graphics, cx, bottomY + 7, cx + 3, bottomY + 1, 3, glowColour);
         line(graphics, cx - 3, bottomY + 1, cx, bottomY + 7, 1, colour);
         line(graphics, cx, bottomY + 7, cx + 3, bottomY + 1, 1, colour);
      }
   }

   private static void line(GuiGraphics graphics, int x0, int y0, int x1, int y1, int thickness, int colour) {
      int dx = Math.abs(x1 - x0);
      int dy = Math.abs(y1 - y0);
      int sx = x0 < x1 ? 1 : -1;
      int sy = y0 < y1 ? 1 : -1;
      int err = dx - dy;
      int half = thickness / 2;

      while (true) {
         graphics.fill(x0 - half, y0 - half, x0 - half + thickness, y0 - half + thickness, colour);
         if (x0 == x1 && y0 == y1) {
            return;
         }

         int e2 = err * 2;
         if (e2 > -dy) {
            err -= dy;
            x0 += sx;
         }

         if (e2 < dx) {
            err += dx;
            y0 += sy;
         }
      }
   }

   private static int fontIndexFor(float targetScreenPx) {
      int best = 0;
      float bestDiff = Float.MAX_VALUE;

      for (int i = 0; i < FONT_SIZES.length; i++) {
         float diff = Math.abs(FONT_SIZES[i] - targetScreenPx);
         if (diff < bestDiff) {
            bestDiff = diff;
            best = i;
         }
      }

      return best;
   }

   public static int drawScaled(GuiGraphics graphics, Font font, String text, int x, int y, float scale, int color) {
      int guiScale = Math.max(1, (int)Minecraft.getInstance().getWindow().getGuiScale());
      graphics.pose().pushPose();
      graphics.pose().translate(x, y, 0.0F);
      int offset = 0;
      int i = 0;

      while (i < text.length()) {
         boolean ascii = text.charAt(i) < 128;
         int start = i;

         while (i < text.length() && text.charAt(i) < 128 == ascii) {
            i++;
         }

         String run = text.substring(start, i);
         if (ascii) {
            int index = fontIndexFor(Math.max(4.0F, 8.0F * scale * guiScale));
            ResourceLocation fontId = FONTS[index];
            float runScale = 8.0F * scale / FONT_SIZES[index];
            Component component = Component.literal(run).withStyle(style -> style.withFont(fontId));
            graphics.pose().pushPose();
            graphics.pose().scale(runScale, runScale, 1.0F);
            graphics.drawString(font, component, Math.round(offset / runScale), 0, color, false);
            graphics.pose().popPose();
            offset += Math.round(font.width(component) * runScale);
         } else {
            int index = fontIndexFor(Math.max(4.0F, 8.0F * scale * guiScale));
            ResourceLocation cjkId = CJK_FONTS[index];
            float runScale = 8.0F * scale / FONT_SIZES[index];
            Component component = Component.literal(run).withStyle(style -> style.withFont(cjkId));
            graphics.pose().pushPose();
            graphics.pose().scale(runScale, runScale, 1.0F);
            graphics.drawString(font, component, Math.round(offset / runScale), 0, color, false);
            graphics.pose().popPose();
            offset += Math.round(font.width(component) * runScale);
         }
      }

      graphics.pose().popPose();
      return offset;
   }

   public static int measure(Font font, String text, float scale) {
      int guiScale = Math.max(1, (int)Minecraft.getInstance().getWindow().getGuiScale());
      int total = 0;
      int i = 0;

      while (i < text.length()) {
         boolean ascii = text.charAt(i) < 128;
         int start = i;

         while (i < text.length() && text.charAt(i) < 128 == ascii) {
            i++;
         }

         String run = text.substring(start, i);
         if (ascii) {
            int index = fontIndexFor(Math.max(4.0F, 8.0F * scale * guiScale));
            float runScale = 8.0F * scale / FONT_SIZES[index];
            Component component = Component.literal(run).withStyle(style -> style.withFont(FONTS[index]));
            total += Math.round(font.width(component) * runScale);
         } else {
            int index = fontIndexFor(Math.max(4.0F, 8.0F * scale * guiScale));
            float runScale = 8.0F * scale / FONT_SIZES[index];
            Component component = Component.literal(run).withStyle(style -> style.withFont(CJK_FONTS[index]));
            total += Math.round(font.width(component) * runScale);
         }
      }

      return total;
   }

   private static int familyIndex(String family) {
      if ("rajdhani".equalsIgnoreCase(family)) {
         return 1;
      } else {
         return "ibmplexmono".equalsIgnoreCase(family) ? 2 : 0;
      }
   }

   private static int specFontIndexFor(float target) {
      int best = 0;
      float diff = Float.MAX_VALUE;

      for (int i = 0; i < SPEC_SIZES.length; i++) {
         float d = Math.abs(SPEC_SIZES[i] - target);
         if (d < diff) {
            diff = d;
            best = i;
         }
      }

      return best;
   }

   public static int drawScaledFont(GuiGraphics graphics, Font font, String text, int x, int y, float scale, int color, String family) {
      float size = 8.0F * scale;
      MsdfFont.draw(graphics, text, x, y + size * 0.84F, size, color);
      return Math.round(MsdfFont.width(text, size));
   }

   public static void drawHudString(GuiGraphics graphics, String text, int x, int y, int color) {
      float size = 8.0F;
      MsdfFont.draw(graphics, text, x, y + size * 0.84F, size, color);
   }

   public static int measureFont(Font font, String text, float scale, String family) {
      return Math.round(MsdfFont.width(text, 8.0F * scale));
   }

   public static double measuredKmh() {
      return HudDebugLink.active() ? HudDebugLink.speedKmh() : measuredSpeed * 72.0;
   }

   public static double measuredVertical() {
      return HudDebugLink.active() ? HudDebugLink.vertical() : measuredVertical;
   }

   public static double measuredMach() {
      if (HudDebugLink.active()) {
         double blocksPerTick = HudDebugLink.speedKmh() / 72.0;
         return blocksPerTick * 0.05830903790087463;
      } else {
         return measuredSpeed * 0.05830903790087463;
      }
   }

   private static int baseColor(int stage) {
      return colorBig();
   }

   private static boolean cfgBool(BooleanValue value, boolean fallback) {
      return FxConfig.SPEC.isLoaded() ? (Boolean)value.get() : fallback;
   }

   private static boolean hudEnglish() {
      return !FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.HUD_ENGLISH.get();
   }

   private static String en(String english, String chinese) {
      return hudEnglish() ? english : chinese;
   }

   private static int cfgInt(IntValue value, int fallback) {
      return FxConfig.SPEC.isLoaded() ? (Integer)value.get() : fallback;
   }

   static {
      for (int i = 0; i < FONT_SIZES.length; i++) {
         FONTS[i] = ResourceLocation.fromNamespaceAndPath("projectmach", "hud_michroma_" + FONT_SIZES[i]);
         CJK_FONTS[i] = ResourceLocation.fromNamespaceAndPath("projectmach", "cjk_noto_" + FONT_SIZES[i]);
      }

      SPEC_SIZES = new int[]{12, 20, 30, 40, 60};
      SPEC_FONTS = new ResourceLocation[3][5];

      for (int i = 0; i < SPEC_SIZES.length; i++) {
         SPEC_FONTS[0][i] = ResourceLocation.fromNamespaceAndPath("projectmach", "hud_michroma_" + SPEC_SIZES[i]);
         SPEC_FONTS[1][i] = ResourceLocation.fromNamespaceAndPath("projectmach", "f_rajdhani_" + SPEC_SIZES[i]);
         SPEC_FONTS[2][i] = ResourceLocation.fromNamespaceAndPath("projectmach", "f_ibmplexmono_" + SPEC_SIZES[i]);
      }
   }
}
