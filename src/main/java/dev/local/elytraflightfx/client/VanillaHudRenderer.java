package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Post;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Vector3f;

public final class VanillaHudRenderer {
   private static final int YELLOW = -11702;
   private static final int ORANGE = -25027;
   private static final int RED = -42422;
   private static int WHITE = -1;
   private static int GREY = -5592406;
   private static int DIM = -7697782;
   private static int GREEN = -8586116;
   private static final int FULL_W = 352;
   private static final int FULL_H = 62;
   private static final int IDLE_W = 330;
   private static final int IDLE_H = 34;
   private static final int BLOCK_MARGIN_BOTTOM = 52;

   @SubscribeEvent
   public void onRenderOverlay(Post event) {
      if (UiSkin.vanilla()) {
         if (!UiSpecRenderer.suspended) {
            if (event.getName().equals(VanillaGuiLayers.HOTBAR)) {
               if (!ControlPanelScreen.isOpen() && !EffectEditMode.isActive() && !CountdownOverlay.impactActive()) {
                  if (Minecraft.getInstance().screen instanceof HudPositionScreen || !FxConfig.SPEC.isLoaded() || FxConfig.ENABLE_HUD.get()) {
                     Minecraft mc = Minecraft.getInstance();
                     LocalPlayer player = mc.player;
                     if (player != null && !mc.options.hideGui && !player.isSpectator()) {
                        boolean debugHud = HudDebugLink.active();
                        if (ElytraPhysics.wearingUnit(player) || debugHud) {
                           int stage = debugHud ? HudDebugLink.stage() : DabrBoost.getStage();
                           if (mc.screen instanceof HudPositionScreen || debugHud || stage != 0 || !FxConfig.SPEC.isLoaded() || !(Boolean)FxConfig.HUD_ONLY_IN_OVERDRIVE.get()) {
                              UiSpec.ensureLoaded();
                              UiSpec.tickReload();
                              refreshPalette();
                              GuiGraphics graphics = event.getGuiGraphics();
                              int guiWidth = event.getGuiGraphics().guiWidth();
                              int guiHeight = event.getGuiGraphics().guiHeight();
                              double time = (mc.level == null ? 0.0 : mc.level.getGameTime()) + event.getPartialTick().getGameTimeDeltaPartialTick(false);
                              Map<String, UiSpec.Element> spec = new HashMap<>();

                              for (UiSpec.Element element : UiSpec.elements()) {
                                 if (element.name != null) {
                                    spec.put(element.name, element);
                                 }
                              }

                              boolean flying = player.isFallFlying();
                              UiScale.pushHud(graphics, guiWidth, guiHeight);
                              int width = 854;
                              int height = 480;

                              try {
                                 if (flying) {
                                    this.renderFlight(graphics, mc.font, player, width, height, time, spec);
                                    UiScale.pushFlightMarker(graphics);
                                    try {
                                       this.renderFpm(graphics, width, height);
                                    } finally {
                                       graphics.pose().popPose();
                                    }
                                 } else {
                                    this.renderIdle(graphics, mc.font, player, width, height, time, spec);
                                 }
                              } finally {
                                 UiScale.popHud(graphics);
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void renderFlight(GuiGraphics graphics, Font font, LocalPlayer player, int width, int height, double time, Map<String, UiSpec.Element> spec) {
      int left = width / 2 - 176;
      int top = height - 52 - 62;
      backdrop(graphics, left, top, 352, 62);
      float pen = left + 8.0F;
      float row = top + 12.0F;
      pen = seg(graphics, font, this.value(spec, "speed", player, ""), pen, row, 1.55F, WHITE);
      pen = seg(graphics, font, " " + this.speedUnit(spec), pen, row, 0.85F, GREY);
      pen = seg(graphics, font, "   MACH ", pen, row, 0.85F, GREY);
      pen = seg(graphics, font, this.value(spec, "mach", player, "0.00"), pen, row, 1.15F, WHITE);
      pen = seg(graphics, font, "   ALT ", pen, row, 0.85F, GREY);
      pen = seg(graphics, font, this.value(spec, "altitude", player, "0"), pen, row, 1.55F, WHITE);
      pen = seg(graphics, font, " M   RALT ", pen, row, 0.85F, GREY);
      pen = seg(graphics, font, this.value(spec, "altitude_real", player, "0"), pen, row, 1.15F, WHITE);
      seg(graphics, font, " M", pen, row, 0.85F, GREY);
      pen = left + 8.0F;
      row = top + 27.0F;
      pen = seg(graphics, font, "STG ", pen, row, 0.85F, GREY);
      pen = seg(graphics, font, this.value(spec, "stage", player, ""), pen, row, 1.0F, WHITE);
      pen = seg(graphics, font, "   ", pen, row, 1.0F, GREY);
      pen = seg(graphics, font, this.value(spec, "attitude_heading", player, ""), pen, row, 0.85F, GREY);
      pen = seg(graphics, font, "  ", pen, row, 1.0F, GREY);
      pen = seg(graphics, font, this.value(spec, "attitude_slip", player, ""), pen, row, 0.85F, GREY);
      pen = seg(graphics, font, "  ", pen, row, 1.0F, GREY);
      seg(graphics, font, this.value(spec, "vertical", player, ""), pen, row, 0.85F, DIM);
      row = top + 39.0F;
      double fuel = Math.max(0.0, Math.min(100.0, FuelGauge.percent()));
      int fuelColour = fuel < 10.0 ? blink(-42422, time, 2.0, 0.3F) : (fuel < 25.0 ? -25027 : (fuel < 50.0 ? -11702 : GREEN));
      pen = left + 8.0F;
      pen = seg(graphics, font, "FUEL", pen, row, 0.85F, GREY);
      drawBar(graphics, pen, row + 1.0F, 56.0F, 6.0F, (float)(fuel / 100.0), fuelColour);
      pen += 60.0F;
      pen = seg(graphics, font, this.fuelPercentText(spec, player), pen, row, 0.85F, WHITE);
      pen += 14.0F;
      double heat = Math.max(0.0, Math.min(100.0, FuelGauge.heatPercent()));
      int heatColour = FuelGauge.heatCritical() ? blink(-42422, time, 2.0, 0.35F) : (FuelGauge.heatWarn() ? -25027 : -2528708);
      pen = seg(graphics, font, "HEAT", pen, row, 0.85F, GREY);
      drawBar(graphics, pen, row + 1.0F, 56.0F, 6.0F, (float)(heat / 100.0), heatColour);
      pen += 60.0F;
      pen = seg(graphics, font, String.format("%.0f%%", heat), pen, row, 0.85F, WHITE);
      pen += 14.0F;
      pen = seg(graphics, font, "OD", pen, row, 0.85F, GREY);
      float odProgress = odProgress();
      int odColour = odColour(time);
      drawBar(graphics, pen, row + 1.0F, 42.0F, 6.0F, odProgress, odColour);
      pen += 46.0F;
      seg(graphics, font, odLabel(), pen, row, 0.78F, odTextColour(time));
      row = top + 52.0F;
      String warning = this.warningLine(player, spec, time);
      int warningColour = this.warningColour(time);
      pen = left + 8.0F;
      if (!warning.isEmpty()) {
         pen = seg(graphics, font, warning, pen, row, 0.85F, warningColour) + 12.0F;
      }

      String extra = this.extraTags(player, spec);
      if (!extra.isEmpty() && pen + font.width(extra) * 0.85F < left + 352 - 8.0F) {
         seg(graphics, font, extra, pen, row, 0.85F, GREEN);
      }

      this.renderStick(graphics, left + 352 - 30.0F, top + 31.0F);
   }

   private void renderIdle(GuiGraphics graphics, Font font, LocalPlayer player, int width, int height, double time, Map<String, UiSpec.Element> spec) {
      String stage = this.value(spec, "stage", player, "");
      String alt = this.value(spec, "altitude", player, "0");
      String ralt = this.value(spec, "altitude_real", player, "0");
      String fuelPercent = this.fuelPercentText(spec, player);
      String heatPercent = String.format("%.0f%%", FuelGauge.heatPercent());
      float row1Width = 8.0F
         + textWidth(font, "STG ", 0.85F)
         + textWidth(font, stage, 1.0F)
         + textWidth(font, "   ALT ", 0.85F)
         + textWidth(font, alt, 1.15F)
         + textWidth(font, " M   RALT ", 0.85F)
         + textWidth(font, ralt, 1.0F)
         + textWidth(font, " M", 0.85F)
         + 8.0F;
      float row2Width = 8.0F
         + textWidth(font, "FUEL", 0.85F)
         + 48.0F
         + textWidth(font, fuelPercent, 0.85F)
         + 12.0F
         + textWidth(font, "HEAT", 0.85F)
         + 48.0F
         + textWidth(font, heatPercent, 0.85F)
         + 8.0F;
      int blockW = Math.max(150, Math.round(Math.max(row1Width, row2Width)));
      int left = width / 2 - blockW / 2;
      int top = height - 52 - 34;
      backdrop(graphics, left, top, blockW, 34);
      float pen = left + 8.0F;
      float row = top + 9.0F;
      pen = seg(graphics, font, "STG ", pen, row, 0.85F, GREY);
      pen = seg(graphics, font, stage, pen, row, 1.0F, WHITE);
      pen = seg(graphics, font, "   ALT ", pen, row, 0.85F, GREY);
      pen = seg(graphics, font, alt, pen, row, 1.15F, WHITE);
      pen = seg(graphics, font, " M   RALT ", pen, row, 0.85F, GREY);
      pen = seg(graphics, font, ralt, pen, row, 1.0F, WHITE);
      seg(graphics, font, " M", pen, row, 0.85F, GREY);
      row = top + 21.0F;
      pen = left + 8.0F;
      double fuel = Math.max(0.0, Math.min(100.0, FuelGauge.percent()));
      int fuelColour = fuel < 10.0 ? blink(-42422, time, 2.0, 0.3F) : (fuel < 25.0 ? -25027 : (fuel < 50.0 ? -11702 : GREEN));
      pen = seg(graphics, font, "FUEL", pen, row, 0.85F, GREY);
      drawBar(graphics, pen, row + 1.0F, 44.0F, 6.0F, (float)(fuel / 100.0), fuelColour);
      pen += 48.0F;
      pen = seg(graphics, font, fuelPercent, pen, row, 0.85F, WHITE);
      pen += 12.0F;
      double heat = Math.max(0.0, Math.min(100.0, FuelGauge.heatPercent()));
      int heatColour = FuelGauge.heatCritical() ? blink(-42422, time, 2.0, 0.35F) : (FuelGauge.heatWarn() ? -25027 : -2528708);
      pen = seg(graphics, font, "HEAT", pen, row, 0.85F, GREY);
      drawBar(graphics, pen, row + 1.0F, 44.0F, 6.0F, (float)(heat / 100.0), heatColour);
      pen += 48.0F;
      seg(graphics, font, heatPercent, pen, row, 0.85F, WHITE);
   }

   private static float textWidth(Font font, String text, float scale) {
      return text == null ? 0.0F : font.width(text) * scale;
   }

   private static void refreshPalette() {
      int text = UiSkin.textRgb() & 16777215;
      int accent = UiSkin.mainRgb() & 16777215;
      WHITE = 0xFF000000 | text;
      GREY = 0xFF000000 | scaleRgb(text, 0.62F);
      DIM = 0xFF000000 | scaleRgb(text, 0.42F);
      GREEN = 0xFF000000 | accent;
   }

   private static int scaleRgb(int rgb, float k) {
      int r = Math.round((rgb >> 16 & 0xFF) * k);
      int g = Math.round((rgb >> 8 & 0xFF) * k);
      int b = Math.round((rgb & 0xFF) * k);
      return Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, b);
   }

   private static void backdrop(GuiGraphics graphics, int left, int top, int width, int height) {
      graphics.fill(left, top, left + width, top + height, -1879048192);
      graphics.fill(left, top, left + width, top + 1, 1358954495);
      graphics.fill(left, top + height - 1, left + width, top + height, 1342177280);
      graphics.fill(left, top, left + 1, top + height, 1358954495);
      graphics.fill(left + width - 1, top, left + width, top + height, 1342177280);
   }

   private String value(Map<String, UiSpec.Element> spec, String name, LocalPlayer player, String fallback) {
      UiSpec.Element element = spec.get(name);
      if (element != null && element.visible) {
         String value = UiSpecRenderer.resolve(element, player);
         return value == null ? fallback : value;
      } else {
         return fallback;
      }
   }

   private String speedUnit(Map<String, UiSpec.Element> spec) {
      UiSpec.Element element = spec.get("speed");
      String suffix = element != null && element.suffix != null && !element.suffix.isEmpty() ? element.suffix.trim() : "km/h";
      if (FxConfig.usingMph() && suffix.contains("km/h")) {
         suffix = suffix.replace("km/h", "mph");
      }

      return suffix;
   }

   private String fuelPercentText(Map<String, UiSpec.Element> spec, LocalPlayer player) {
      String value = this.value(spec, "fuel_pct", player, "");
      return value.isEmpty() ? String.format("%.0f%%", FuelGauge.percent()) : value;
   }

   private String warningLine(LocalPlayer player, Map<String, UiSpec.Element> spec, double time) {
      StringBuilder out = new StringBuilder();
      appendWarning(out, this.terrainWarning(spec, player));
      appendWarning(out, this.heatWarning());
      if (ChunkSkip.isSkipping()) {
         appendWarning(out, "CHUNK SKIP  HOVER TO LOAD");
      } else if (ChunkSkip.isFallbackLoading()) {
         appendWarning(out, "GROUND CONTACT  LOADING CHUNKS");
      } else if (ChunkSkip.isLandingCountdownActive() || ChunkSkip.isTerrainLoading()) {
         appendWarning(out, "CHUNK LOADING");
      }

      appendWarning(out, this.fuelWarning(spec, player));
      return out.toString();
   }

   private static void appendWarning(StringBuilder out, String text) {
      if (text != null && !text.isEmpty()) {
         if (out.length() > 0) {
            out.append("   ");
         }

         out.append(text);
      }
   }

   private int warningColour(double time) {
      if (!terrainWarningText(this.player()).isEmpty()) {
         return blink(-42422, time, 2.6, 0.2F);
      } else if (HeatAlarm.active()) {
         return blink(-42422, time, 2.2, 0.35F);
      } else if (ChunkSkip.isSkipping()) {
         return blink(-11702, time, 2.0, 0.35F);
      } else {
         return !ChunkSkip.isFallbackLoading() && !ChunkSkip.isLandingCountdownActive() && !ChunkSkip.isTerrainLoading() ? -25027 : -11702;
      }
   }

   private LocalPlayer player() {
      return Minecraft.getInstance().player;
   }

   private String terrainWarning(Map<String, UiSpec.Element> spec, LocalPlayer player) {
      return this.value(spec, "terrain_warning", player, terrainWarningText(player));
   }

   private static String terrainWarningText(LocalPlayer player) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return "";
      } else {
         UiSpec.Element element = null;

         for (UiSpec.Element candidate : UiSpec.elements()) {
            if ("terrain_warning".equals(candidate.name)) {
               element = candidate;
               break;
            }
         }

         if (element == null) {
            return "";
         } else {
            String text = UiSpecRenderer.resolve(element, mc.player);
            return text == null ? "" : text;
         }
      }
   }

   private String heatWarning() {
      if (HeatAlarm.active()) {
         return "OVERHEAT";
      } else {
         return Stage3Sequence.getState() == 1 ? "CHARGING" : "";
      }
   }

   private String fuelWarning(Map<String, UiSpec.Element> spec, LocalPlayer player) {
      return this.value(spec, "fuel_warning", player, "");
   }

   private String extraTags(LocalPlayer player, Map<String, UiSpec.Element> spec) {
      StringBuilder out = new StringBuilder();
      if (SpeedLock.isLocked()) {
         out.append("S-LOCK ").append(Math.round(FxConfig.displaySpeed(SpeedLock.lockedKmh())));
      }

      if (Autopilot.isActive()) {
         if (out.length() > 0) {
            out.append("   ");
         }

         out.append("AP ").append(Math.round(Autopilot.targetAltitude())).append(" M");
      }

      if (BorderDash.isActive()) {
         if (out.length() > 0) {
            out.append("   ");
         }

         String dash = this.value(spec, "dash_readout", player, "");
         out.append(dash.isEmpty() ? "WARP" : dash);
      }

      return out.toString();
   }

   private void renderStick(GuiGraphics graphics, float cx, float cy) {
      float half = 13.0F;
      int ix = Math.round(cx);
      int iy = Math.round(cy);
      int arm = Math.round(half * 0.55F);
      int gap = Math.round(half * 0.55F);
      graphics.fill(ix - gap - arm, iy, ix - gap, iy + 1, WHITE);
      graphics.fill(ix + gap, iy, ix + gap + arm, iy + 1, WHITE);
      graphics.fill(ix, iy - gap - arm, ix + 1, iy - gap, WHITE);
      graphics.fill(ix, iy + gap, ix + 1, iy + gap + arm, WHITE);
      graphics.fill(ix - 1, iy - 1, ix + 1, iy + 1, WHITE);
      float stickX = RealisticFlight.getStickRoll();
      float stickY = -RealisticFlight.getStickPitch();
      int dotX = Mth.clamp(Math.round(cx + stickX * half * 0.72F), ix - Math.round(half), ix + Math.round(half));
      int dotY = Mth.clamp(Math.round(cy - stickY * half * 0.72F), iy - Math.round(half), iy + Math.round(half));
      graphics.fill(dotX - 1, dotY - 1, dotX + 2, dotY + 2, GREEN);
   }

   private void renderFpm(GuiGraphics graphics, int width, int height) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && (player.isFallFlying() || ElytraPhysics.isHovering(player))) {
         if (!CameraController.isFreeLooking() && !CameraController.isFlybyActive()) {
            Vec3 motion = player.getDeltaMovement();
            double speed = motion.length();
            if (!(speed < 0.08)) {
               Camera camera = mc.gameRenderer.getMainCamera();
               Vector3f look = camera.getLookVector();
               Vector3f up = camera.getUpVector();
               Vector3f left = camera.getLeftVector();
               double dx = motion.x / speed;
               double dy = motion.y / speed;
               double dz = motion.z / speed;
               double forward = dx * look.x + dy * look.y + dz * look.z;
               if (!(forward < 0.15)) {
                  double rightDot = -(dx * left.x + dy * left.y + dz * left.z);
                  double upDot = dx * up.x + dy * up.y + dz * up.z;
                  double angleX = Math.toDegrees(Math.atan2(rightDot, forward));
                  double angleY = Math.toDegrees(Math.atan2(-upDot, forward));
                  double deadX = Math.signum(angleX) * Math.max(0.0, Math.abs(angleX) - 0.35);
                  double deadY = Math.signum(angleY) * Math.max(0.0, Math.abs(angleY) - 0.35);
                  float gain = 1.04F;
                  float limit = 32.0F;
                  float offsetX = (float)Math.max((double)(-limit), Math.min((double)limit, deadX * gain));
                  float offsetY = (float)Math.max((double)(-limit), Math.min((double)limit, deadY * gain));
                  float cx = width / 2.0F + offsetX;
                  float cy = height / 2.0F + offsetY;
                  int ix = Math.round(cx);
                  int iy = Math.round(cy);
                  int arm = 4;
                  graphics.fill(ix - 2 - arm, iy, ix - 2, iy + 1, WHITE);
                  graphics.fill(ix + 3, iy, ix + 3 + arm, iy + 1, WHITE);
                  graphics.fill(ix, iy - 2 - arm, ix + 1, iy - 2, WHITE);
                  graphics.fill(ix, iy + 3, ix + 1, iy + 3 + arm, WHITE);
                  graphics.fill(ix - 1, iy - 1, ix + 2, iy + 2, GREEN);
               }
            }
         }
      }
   }

   private static float seg(GuiGraphics graphics, Font font, String text, float x, float rowTop, float scale, int colour) {
      if (text != null && !text.isEmpty()) {
         graphics.pose().pushPose();
         graphics.pose().translate(x, rowTop - (scale - 1.0F) * 8.0F, 0.0F);
         graphics.pose().scale(scale, scale, 1.0F);
         graphics.drawString(font, text, 0, 0, colour, true);
         graphics.pose().popPose();
         return x + font.width(text) * scale;
      } else {
         return x;
      }
   }

   private static void drawBar(GuiGraphics graphics, float x, float y, float width, float height, float progress, int colour) {
      int left = Math.round(x);
      int top = Math.round(y);
      int right = Math.round(x + width);
      int bottom = Math.round(y + height);
      if (right > left && bottom > top) {
         graphics.fill(left - 1, top - 1, right + 1, bottom + 1, -16777216);
         graphics.fill(left, top, right, bottom, -12961222);
         float clamped = Math.max(0.0F, Math.min(1.0F, progress));
         int filled = Math.round((right - left) * clamped);
         if (filled > 0) {
            graphics.fill(left, top, left + filled, bottom, colour);
            graphics.fill(left, top, left + filled, top + 1, 1442840575);
         }
      }
   }

   private static int blink(int colour, double time, double hz, float low) {
      float phase = (float)(time * hz % 1.0);
      float k = phase < 0.5F ? 1.0F : low;
      int alpha = Math.round(255.0F * k);
      return alpha << 24 | colour & 16777215;
   }

   private static boolean overdriveBurning() {
      return DabrBoost.getStage() == 3 && Stage3Sequence.isBurning();
   }

   private static float odProgress() {
      if (Stage3Sequence.getState() == 1) {
         int total = Math.max(1, Stage3Sequence.totalCountdownTicks());
         return 1.0F - Math.min(1.0F, (float)Stage3Sequence.countdownTicksLeft() / total);
      } else if (overdriveBurning()) {
         return 1.0F;
      } else if (DabrBoost.getCooldownTicks() > 0) {
         int total = FxConfig.SPEC.isLoaded() ? Math.max(1, (Integer)FxConfig.STAGE3_COOLDOWN.get()) : 600;
         return Math.min(1.0F, (float)DabrBoost.getCooldownTicks() / total);
      } else {
         return 0.0F;
      }
   }

   private static int odColour(double time) {
      if (HeatAlarm.active()) {
         return -42422;
      } else if (overdriveBurning()) {
         return blink(WHITE, time, 1.4, 0.6F);
      } else if (Stage3Sequence.getState() == 1) {
         return WHITE;
      } else {
         return DabrBoost.getCooldownTicks() > 0 ? -6503192 : GREEN;
      }
   }

   private static String odLabel() {
      if (HeatAlarm.active()) {
         return "OVERHEAT";
      } else if (overdriveBurning()) {
         return "OVERDRIVE";
      } else if (Stage3Sequence.getState() == 1) {
         return "CHARGING";
      } else {
         int cooldown = DabrBoost.getCooldownTicks();
         return cooldown > 0 ? "COOLDOWN " + Math.max(0, (cooldown + 19) / 20) + "s" : "READY";
      }
   }

   private static int odTextColour(double time) {
      if (HeatAlarm.active()) {
         return blink(-42422, time, 2.2, 0.35F);
      } else if (overdriveBurning()) {
         return blink(WHITE, time, 1.4, 0.55F);
      } else {
         return Stage3Sequence.getState() == 1 ? WHITE : GREY;
      }
   }
}
