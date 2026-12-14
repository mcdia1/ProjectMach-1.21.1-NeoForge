package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.FxTheme;
import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;

final class ControlPanelPageTwo {
   private static final float COL_A_X = 14.0F;
   private static final float COL_B_X = 366.0F;
   private static final float COL_W = 340.0F;
   private static final float CONTENT_TOP = 57.0F;
   private static final float ROW_H = 21.0F;
   private static final float COMPACT_ROW = 18.0F;
   private static final float BOX_PAD_TOP = 4.0F;
   private static final float HEADER_H = 12.0F;
   private static final float PAD_X = 9.0F;
   private static final float PAD_BOTTOM = 5.0F;
   private static final double STICK_MIN = 0.03;
   private static final double STICK_MAX = 1.0;
   private static final double STICK_DEFAULT = 0.22;
   private static boolean draggingSlider;
   private static DoubleConsumer draggingSetter;
   private static double draggingMin;
   private static double draggingMax = 1.0;
   private static float sliderLeft;
   private static float sliderWidth;
   private static boolean colorOpen;
   private static int colorTarget;
   private static int draggingThemeSlider = -1;
   private static float themeSliderLeft;
   private static float themeSliderWidth;
   private static final float[] themeHue = new float[2];
   private static final float[] themeSat = new float[2];
   private static final float[] themeVal = new float[2];
   private static final int[] themeApplied = new int[2];
   private static boolean themeFieldsSynced;

   private ControlPanelPageTwo() {
   }

   static void render(GuiGraphics graphics, List<PanelHit> hits) {
      float displayHeight = compactBoxHeight(8);
      float colorTop = CONTENT_TOP + displayHeight + 6.0F;
      float settingsTop = colorTop + boxHeight(0) + 6.0F;
      float keysTop = settingsTop + boxHeight(1) + 6.0F;
      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.02F, 0.18F), 8.0F)) {
         box(COL_A_X, CONTENT_TOP, COL_W, displayHeight, "display");
         displayRows(CONTENT_TOP + boxRowStart(), hits);
         PanelDraw.popBlock();
      }

      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.1F, 0.18F), 8.0F)) {
         colorBox(14.0F, colorTop, 340.0F, hits);
         PanelDraw.popBlock();
      }

      if (!colorOpen && PanelDraw.pushBlock(PanelDraw.pageBlock(0.06F, 0.18F), 8.0F)) {
         box(14.0F, settingsTop, 340.0F, boxHeight(1), "settings");
         float rowTop = settingsTop + boxRowStart();
         double stick = (Double)FxConfig.MANEUVER_STICK_SENSITIVITY.get();
         double stickRatio = (1.0 - stick) / 0.97;
         PanelDraw.text(labelName("sensitivity"), 23.0F, rowTop + 13.0F, 6.2F, PanelDraw.INK2, 0.06F);
         slider(14.0F, 340.0F, rowTop, hits, "sensitivity", stickRatio, 0.0, 1.0, String.format("%.0f%%", stickRatio * 100.0), ratio -> {
            double cfg = 1.0 - ratio * 0.97;
            FxConfig.setValue(FxConfig.MANEUVER_STICK_SENSITIVITY, cfg);
            FxConfig.saveClient();
         }, 0.8041237113402062);
         PanelDraw.popBlock();
      }

      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.04F, 0.18F), 8.0F)) {
         box(366.0F, 57.0F, 340.0F, compactBoxHeight(15), "audio", 42.0F);
         previewChip(697.0F, 57.0F, hits);
         float firstRow = 57.0F + boxRowStart();
         volumeRow(
            366.0F,
            340.0F,
            firstRow,
            hits,
            "volMaster",
            (Double)FxConfig.MASTER_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.MASTER_VOLUME, v),
            SoundPreviews::master
         );
         volumeRow(
            366.0F,
            340.0F,
            firstRow + 18.0F,
            hits,
            "volWindPush",
            (Double)FxConfig.WIND_PUSH_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.WIND_PUSH_VOLUME, v),
            SoundPreviews::windPush
         );
         volumeRow(
            366.0F,
            340.0F,
            firstRow + 36.0F,
            hits,
            "volWindMax",
            (Double)FxConfig.WIND_MAX_VOLUME_MULT.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.WIND_MAX_VOLUME_MULT, v),
            SoundPreviews::windMax
         );
         volumeRow(
            366.0F,
            340.0F,
            firstRow + 54.0F,
            hits,
            "volWindOd",
            (Double)FxConfig.WIND_OD_VOLUME_MULT.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.WIND_OD_VOLUME_MULT, v),
            SoundPreviews::windOverdrive
         );
         volumeRow(
            366.0F,
            340.0F,
            firstRow + 72.0F,
            hits,
            "volBoostBoom",
            (Double)FxConfig.BOOST_BOOM_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.BOOST_BOOM_VOLUME, v),
            SoundPreviews::boostBoom
         );
         volumeRow(
            366.0F,
            340.0F,
            firstRow + 90.0F,
            hits,
            "volCrossing",
            (Double)FxConfig.CROSSING_BOOM_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.CROSSING_BOOM_VOLUME, v),
            SoundPreviews::crossingBoom
         );
         volumeRow(
            366.0F,
            340.0F,
            firstRow + 108.0F,
            hits,
            "voice",
            (Double)FxConfig.VOICE_VOLUME.get(),
            6.0,
            v -> FxConfig.setValue(FxConfig.VOICE_VOLUME, v),
            VoiceCallout::previewVoice
         );
         volumeRow(
            366.0F,
            340.0F,
            firstRow + 126.0F,
            hits,
            "alarm",
            (Double)FxConfig.ALARM_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.ALARM_VOLUME, v),
            HeatAlarm::previewAlarm
         );
         volumeRow(
            366.0F,
            340.0F,
            firstRow + 144.0F,
            hits,
            "cruiseEdge",
            (Double)FxConfig.CRUISE_EDGE_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.CRUISE_EDGE_VOLUME, v),
            SoundPreviews::cruiseEdge
         );
         volumeRow(
            366.0F,
            340.0F,
            firstRow + 162.0F,
            hits,
            "odBoom",
            (Double)FxConfig.OD_IGNITION_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.OD_IGNITION_VOLUME, v),
            SoundPreviews::overdriveBoom
         );
         volumeRow(
            366.0F,
            340.0F,
            firstRow + 180.0F,
            hits,
            "cooldown",
            (Double)FxConfig.COOLDOWN_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.COOLDOWN_VOLUME, v),
            SoundPreviews::cooldown
         );
         volumeRow(
            366.0F,
            340.0F,
            firstRow + 198.0F,
            hits,
            "panel",
            (Double)FxConfig.PANEL_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.PANEL_VOLUME, v),
            SoundPreviews::panel
         );
         volumeRow(
            366.0F,
            340.0F,
            firstRow + 216.0F,
            hits,
            "engine",
            (Double)FxConfig.ENGINE_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.ENGINE_VOLUME, v),
            SoundPreviews::engine
         );
         volumeRow(
            366.0F,
            340.0F,
            firstRow + 234.0F,
            hits,
            "jetpackBuild",
            (Double)FxConfig.JETPACK_BUILD_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.JETPACK_BUILD_VOLUME, v),
            SoundPreviews::jetpackBuild
         );
         row(
            366.0F,
            340.0F,
            firstRow + 252.0F,
            "sonic",
            null,
            painters -> toggle(
               697.0F,
               firstRow + 252.0F,
               (Boolean)FxConfig.ENABLE_SOUND.get(),
               true,
               hits,
               () -> setBoolean(FxConfig.ENABLE_SOUND, !(Boolean)FxConfig.ENABLE_SOUND.get())
            )
         );
         PanelDraw.popBlock();
      }

      if (!colorOpen && PanelDraw.pushBlock(PanelDraw.pageBlock(0.08F, 0.18F), 8.0F)) {
         box(14.0F, keysTop, 340.0F, compactBoxHeight(2), "keys");
         keyBinds(14.0F, keysTop + boxRowStart(), 340.0F, hits);
         PanelDraw.popBlock();
      }
   }

   private static final FxConfig.DriveLightMode[] DRIVE_MODES = {
      FxConfig.DriveLightMode.AUTO, FxConfig.DriveLightMode.NATIVE,
      FxConfig.DriveLightMode.ADAPTIVE, FxConfig.DriveLightMode.VANILLA
   };
   private static final String[] DRIVE_ZH = {"自动", "原生", "自适应", "原始（默认/基础）"};
   private static final String[] DRIVE_EN = {"AUTO", "NATIVE", "ADAPTIVE", "VANILLA"};

   private static void displayRows(float top, List<PanelHit> hits) {
      float right = COL_A_X + COL_W - PAD_X;
      row(COL_A_X, COL_W, top, "hud", null, painters -> {
         button(right - 70.0F, top, PanelText.t("调整位置", "POSITION"), hits, HudEditScreen::openEditor, 62.0F);
         toggle(right, top, FxConfig.ENABLE_HUD.get(), true, hits,
            () -> setBoolean(FxConfig.ENABLE_HUD, !FxConfig.ENABLE_HUD.get()));
      });
      displaySwitch(top + COMPACT_ROW, "hideHand", FxConfig.HIDE_HAND_FIRST_PERSON, true, hits);
      float unitTop = top + 2 * COMPACT_ROW;
      row(COL_A_X, COL_W, unitTop, "unit", null, painters ->
         segmented(right, unitTop, new String[]{"KPH", "MPH"}, FxConfig.usingMph() ? 1 : 0, hits, index -> {
            FxConfig.setValue(FxConfig.SPEED_UNIT, index == 1 ? FxConfig.SpeedUnit.MPH : FxConfig.SpeedUnit.KPH);
            FxConfig.saveClient();
         }));
      displaySwitch(top + 3 * COMPACT_ROW, "jetpack", FxConfig.JETPACK_ENABLED, true, hits);
      displaySwitch(top + 4 * COMPACT_ROW, "alwaysShowDrive", FxConfig.ALWAYS_SHOW_DRIVE, FxConfig.JETPACK_ENABLED.get(), hits);
      float modeTop = top + 5 * COMPACT_ROW;
      row(COL_A_X, COL_W, modeTop, "driveMode", null, painters -> {
         // A legacy disabled lighting config uses packed light. Picking another mode opts back in.
         var selected = FxConfig.DRIVE_LIGHT_ENABLED.get() ? FxConfig.DRIVE_LIGHT_MODE.get() : FxConfig.DriveLightMode.VANILLA;
         int active = 0;
         for (int i = 0; i < DRIVE_MODES.length; i++) if (DRIVE_MODES[i] == selected) active = i;
         segmented(right, modeTop, PanelText.chinese ? DRIVE_ZH : DRIVE_EN, active, hits, index -> {
            if (FxConfig.setValue(FxConfig.DRIVE_LIGHT_MODE, DRIVE_MODES[index])) {
               if (!FxConfig.DRIVE_LIGHT_ENABLED.get()) FxConfig.setValue(FxConfig.DRIVE_LIGHT_ENABLED, true);
               FxConfig.saveClient();
               DriveLighting.invalidate();
            }
         });
      });
      displaySwitch(top + 6 * COMPACT_ROW, "contrail", FxConfig.ENABLE_CONTRAIL, true, hits);
      float skipTop = top + 7 * COMPACT_ROW;
      row(COL_A_X, COL_W, skipTop, "chunkSkip", null, painters -> {
         Minecraft mc = Minecraft.getInstance();
         boolean on = mc.level != null && FxConfig.chunkSkipEnabled(mc.level);
         toggle(right, skipTop, on, true, hits, () -> {
            Minecraft current = Minecraft.getInstance();
            boolean next = current.level == null || !FxConfig.chunkSkipEnabled(current.level);
            FxConfig.setChunkSkipForAll(next);
            if (!next && current.player != null && ChunkSkip.isSkipping()) {
               ServerBridge.current(current).syncPlayer(current.player);
            }
         });
      });
   }

   private static void displaySwitch(float top, String key, BooleanValue value, boolean enabled, List<PanelHit> hits) {
      row(COL_A_X, COL_W, top, key, null, painters ->
         toggle(COL_A_X + COL_W - PAD_X, top, enabled && value.get(), enabled, hits, () -> setBoolean(value, !value.get())));
   }

   private static void keyBinds(float boxX, float top, float width, List<PanelHit> hits) {
      float columnWidth = width / 3.0F;

      for (int i = 0; i < 6; i++) {
         int action = i;
         float x = boxX + action % 3 * columnWidth;
         float rowTop = top + action / 3 * 18.0F;
         PanelDraw.text(MachBinds.name(action), x + 9.0F, rowTop + 13.0F, 6.0F, PanelDraw.INK2, 0.05F);
         String text = MachBinds.describe(action);
         float chipWidth = Math.max(52.0F, PanelDraw.textWidth(text, 5.4F, 0.06F) + 12.0F);
         float chipX = x + columnWidth - 9.0F - chipWidth;
         PanelDraw.box(chipX, rowTop + 2.0F, chipWidth, 15.0F, 0.0F, PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
         PanelDraw.textCenter(text, chipX + chipWidth * 0.5F, rowTop + 12.0F, 5.4F, PanelDraw.INK2, 0.06F);
         hits.add(new PanelHit(chipX, rowTop + 2.0F, chipWidth, 15.0F, () -> {
            PanelSounds.click();
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new KeyBindScreen(action, mc.screen));
         }));
      }
   }

   private static float boxHeight(int rows) {
      return 16.0F + rows * 21.0F + 5.0F;
   }

   private static float compactBoxHeight(int rows) {
      return 16.0F + rows * 18.0F + 5.0F;
   }

   private static float boxRowStart() {
      return 16.0F;
   }

   private static void box(float x, float top, float width, float height, String section) {
      box(x, top, width, height, section, 0.0F);
   }

   private static void box(float x, float top, float width, float height, String section, float ruleInset) {
      PanelDraw.box(x, top, width, height, 0.0F, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
      float fontSize = PanelText.chinese ? 6.8F : 6.2F;
      float tracking = PanelText.chinese ? 0.18F : 0.26F;
      PanelDraw.text(sectTitle(section), x + 9.0F, top + 4.0F + 8.0F, fontSize, PanelDraw.MUTED, tracking);
      float labelWidth = PanelDraw.textWidth(sectTitle(section), fontSize, tracking);
      float ruleLeft = x + 9.0F + labelWidth + 6.0F;
      PanelDraw.hline(ruleLeft, top + 4.0F + 6.0F, x + width - 9.0F - ruleInset - ruleLeft, PanelDraw.LINE);
   }

   private static void previewChip(float rightX, float boxTop, List<PanelHit> hits) {
      float width = 34.0F;
      float x = rightX - width;
      float y = boxTop + 4.0F + 1.0F;
      boolean hover = PanelDraw.inside(x, y, width, 12.0F);
      PanelDraw.box(x, y, width, 12.0F, 2.0F, hover ? PanelDraw.PALE : PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
      PanelDraw.textCenter(PanelText.t("试听", "TEST"), x + width * 0.5F, y + 8.6F, 4.8F, PanelDraw.BLUE, 0.04F);
      hits.add(new PanelHit(x, y, width, 12.0F, () -> {
         PanelSounds.click();
         VoiceCallout.previewVoice();
      }));
   }

   private static String sectTitle(String section) {
      return switch (section) {
         case "display" -> PanelText.t("显示", "DISPLAY");
         case "settings" -> PanelText.t("设置", "SETTINGS");
         case "audio" -> PanelText.t("音量", "VOLUME");
         case "remoteAudio" -> PanelText.t("远端音效", "REMOTE SOUND");
         case "keys" -> PanelText.t("按键", "KEY BINDINGS");
         case "sfx" -> PanelText.t("音效", "SOUND");
         case "system" -> PanelText.t("设置", "SETTINGS");
         default -> PanelText.t("生存规则", "SURVIVAL RULES");
      };
   }

   private static void row(float boxX, float boxWidth, float rowTop, String key, String chip, ControlPanelPageTwo.ControlPainter painter) {
      float labelX = boxX + 9.0F;
      PanelDraw.text(labelName(key), labelX, rowTop + 14.0F, 6.9F, PanelDraw.INK2, 0.08F);
      float after = labelX + PanelDraw.textWidth(labelName(key), 6.9F, 0.08F) + 6.0F;
      if (chip != null) {
         keyChip(after, rowTop, chip, PanelDraw.BLUE);
      }

      painter.paint(0);
   }

   private static String labelName(String key) {
      return switch (key) {
         case "hud" -> PanelText.t("HUD", "HUD");
         case "jetpackBuild" -> PanelText.t("构建背包", "JETPACK BUILD");
         case "hideHand" -> PanelText.t("隐藏第一人称手", "HIDE HAND");
         case "unit" -> PanelText.t("速度单位", "SPEED UNIT");
         case "jetpack" -> PanelText.t("推进单元", "MACH DRIVE");
         case "alwaysShowDrive" -> PanelText.t("装备后常显", "ALWAYS SHOW WHEN EQUIPPED");
         case "driveMode" -> PanelText.t("推进单元渲染模式", "DRIVE MODE");
         case "contrail" -> PanelText.t("航迹云", "CONTRAIL");
         case "chunkSkip" -> PanelText.t("区块跳过", "CHUNK SKIP");
         case "fxPreview" -> PanelText.t("特效预览", "EFFECT PREVIEW");
         case "sensitivity" -> PanelText.t("操作灵敏度", "STICK SENSITIVITY");
         case "volMaster" -> PanelText.t("总音量", "MASTER");
         case "volWindPush" -> PanelText.t("风噪 · PUSH", "WIND · PUSH");
         case "volWindMax" -> PanelText.t("风噪 · MAX", "WIND · MAX");
         case "volWindOd" -> PanelText.t("风噪 · OVERDRIVE", "WIND · OVERDRIVE");
         case "volBoostBoom" -> PanelText.t("BOOST 音爆", "BOOST BOOM");
         case "volCrossing" -> PanelText.t("音障音爆", "MACH 1 BOOM");
         case "voice" -> PanelText.t("语音提示", "VOICE");
         case "alarm" -> PanelText.t("警告声", "ALARMS");
         case "sonic" -> PanelText.t("音效总开关", "ALL SOUNDS");
         case "volRemoteMaster" -> PanelText.t("客机音量", "OBSERVER VOLUME");
         case "volRemoteBoom" -> PanelText.t("远端音爆", "REMOTE BOOM");
         case "volRemoteOd" -> PanelText.t("远端 OD 飞行声", "REMOTE OD LOOP");
         case "volRemoteFlight" -> PanelText.t("远端飞行声", "REMOTE FLIGHT");
         case "volRemoteAir" -> PanelText.t("气流声", "AIRFLOW");
         case "volRemoteSub" -> PanelText.t("亚音速飞行声", "SUBSONIC");
         case "volRemoteSuper" -> PanelText.t("超音速飞行声", "SUPERSONIC");
         case "cruiseEdge" -> PanelText.t("进出巡航", "CRUISE EDGE");
         case "odBoom" -> PanelText.t("OD 点火", "OD BOOM");
         case "cooldown" -> PanelText.t("冷却提示", "COOLDOWN");
         case "panel" -> PanelText.t("面板音效", "PANEL UI");
         case "engine" -> PanelText.t("喷气背包", "JETPACK");
         case "resetHud" -> PanelText.t("重置 HUD", "RESET HUD");
         default -> key;
      };
   }

   private static void keyChip(float x, float rowTop, String text, int color) {
      float width = PanelDraw.textWidth(text, 5.2F, 0.06F) + 6.0F;
      PanelDraw.box(x, rowTop + 6.5F, width, 9.0F, 0.0F, 0, PanelDraw.LINE, 1.0F);
      PanelDraw.text(text, x + 3.0F, rowTop + 13.5F, 5.2F, PanelDraw.FAINT, 0.06F);
   }

   private static void toggle(float rightX, float rowTop, boolean on, boolean enabled, List<PanelHit> hits, Runnable action) {
      String state = on ? PanelText.t("开", "ON") : PanelText.t("关", "OFF");
      PanelDraw.textRight(state, rightX - 32.0F, rowTop + 14.0F, 5.6F, enabled ? (on ? PanelDraw.BLUE : PanelDraw.FAINT) : PanelDraw.FAINT, 0.12F);
      float boxX = rightX - 24.0F;
      float boxY = rowTop + 6.0F;
      PanelDraw.box(boxX, boxY, 24.0F, 12.0F, 0.0F, on ? PanelDraw.BLUE : PanelDraw.SURFACE, enabled ? PanelDraw.LINE_BLUE : PanelDraw.LINE, 1.0F);
      PanelDraw.fill(boxX + (on ? 13.0F : 1.0F), boxY + 1.0F, 8.0F, 10.0F, on ? -1 : PanelDraw.FAINT);
      if (enabled) {
         hits.add(new PanelHit(boxX - 34.0F, boxY - 2.0F, 58.0F, 15.0F, () -> {
            PanelSounds.switchValue();
            action.run();
         }));
      }
   }

   private static void segmented(float rightX, float rowTop, String[] labels, int active, List<PanelHit> hits, IntConsumer onPick) {
      float cellWidthsTotal = 0.0F;
      float[] widths = new float[labels.length];

      for (int i = 0; i < labels.length; i++) {
         widths[i] = PanelDraw.textWidth(labels[i], 5.8F, 0.08F) + 14.0F;
         cellWidthsTotal += widths[i];
      }

      float x = rightX - cellWidthsTotal;
      float top = rowTop + 3.0F;
      PanelDraw.box(x, top, cellWidthsTotal, 16.0F, 0.0F, PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);

      for (int i = 0; i < labels.length; i++) {
         int index = i;
         if (i == active) {
            PanelDraw.fill(x, top, widths[i], 16.0F, PanelDraw.BLUE);
         }

         PanelDraw.textCenter(labels[i], x + widths[i] * 0.5F, top + 10.5F, 5.8F, i == active ? -1 : PanelDraw.MUTED, 0.08F);
         if (i != active) {
            hits.add(new PanelHit(x, top, widths[i], 16.0F, () -> {
               PanelSounds.switchValue();
               onPick.accept(index);
            }));
         }

         x += widths[i];
         if (i + 1 < labels.length) {
            PanelDraw.vline(x, top, 16.0F, PanelDraw.LINE_BLUE);
         }
      }
   }

   private static void button(float rightX, float rowTop, String label, List<PanelHit> hits, Runnable action, float width) {
      float height = 16.0F;
      float x = rightX - width;
      float y = rowTop + 2.5F;
      boolean hover = PanelDraw.inside(x, y, width, height);
      PanelDraw.box(x, y, width, height, 0.0F, hover ? PanelDraw.PALE : PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
      PanelDraw.textCenter(label, x + width * 0.5F, y + 10.5F, 5.8F, PanelDraw.BLUE, 0.08F);
      hits.add(new PanelHit(x, y, width, height, () -> {
         PanelSounds.click();
         action.run();
      }));
   }

   private static void slider(
      float boxX,
      float boxWidth,
      float rowTop,
      List<PanelHit> hits,
      String key,
      double value,
      double min,
      double max,
      String valueText,
      DoubleConsumer setter,
      double defaultValue
   ) {
      float rightX = boxX + boxWidth - 9.0F;
      float chip = 26.0F;
      float valueWidth = 40.0F;
      float width = 88.0F;
      float left = rightX - chip - 4.0F - valueWidth - 6.0F - width;
      double span = Math.max(1.0E-4, max - min);
      float ratio = (float)Math.max(0.0, Math.min(1.0, (value - min) / span));
      float trackY = rowTop + 9.5F;
      PanelDraw.fill(left, trackY, width, 2.0F, PanelDraw.TRACK_SOFT);
      PanelDraw.fill(left, trackY, width * ratio, 2.0F, PanelDraw.BLUE);
      PanelDraw.box(left + width * ratio - 4.0F, trackY - 3.0F, 8.0F, 8.0F, 4.0F, -1, PanelDraw.BLUE, 1.0F);
      PanelDraw.textRight(valueText, rightX - chip - 4.0F, rowTop + 12.5F, 6.0F, PanelDraw.INK2, 0.04F);
      hits.add(new PanelHit(left - 4.0F, rowTop + 1.0F, width + 8.0F, 17.0F, () -> {
         draggingSlider = true;
         draggingSetter = setter;
         draggingMin = min;
         draggingMax = span;
         sliderLeft = left;
         sliderWidth = width;
         drag(PanelDraw.mouseX());
      }));
      resetChip(rightX, rowTop, hits, () -> {
         draggingSetter = null;
         draggingSlider = false;
         setter.accept(defaultValue);
      });
   }

   static void thirdPersonVolumeRow(
      float boxX, float boxWidth, float rowTop, List<PanelHit> hits, String key, double value, double max, DoubleConsumer setter, Runnable preview
   ) {
      volumeRow(boxX, boxWidth, rowTop, hits, key, value, max, setter, preview);
   }

   private static void volumeRow(
      float boxX, float boxWidth, float rowTop, List<PanelHit> hits, String key, double value, double max, DoubleConsumer setter, Runnable preview
   ) {
      sliderWithPreview(boxX, boxWidth, rowTop, hits, key, value, 0.0, max, String.format("%.2f", value), v -> {
         setter.accept(v);
         FxConfig.saveClient();
      }, 1.0, preview);
   }

   private static void sliderWithPreview(
      float boxX,
      float boxWidth,
      float rowTop,
      List<PanelHit> hits,
      String key,
      double value,
      double min,
      double max,
      String valueText,
      DoubleConsumer setter,
      double defaultValue,
      Runnable preview
   ) {
      float labelX = boxX + 9.0F;
      PanelDraw.text(labelName(key), labelX, rowTop + 13.0F, 6.2F, PanelDraw.INK2, 0.06F);
      float rightX = boxX + boxWidth - 9.0F;
      float chip = 22.0F;
      float previewWidth = 24.0F;
      float valueWidth = 34.0F;
      float width = 70.0F;
      float previewX = rightX - chip - 4.0F - previewWidth;
      float valueRight = previewX - 4.0F;
      float left = valueRight - valueWidth - 6.0F - width;
      double span = Math.max(1.0E-4, max - min);
      float ratio = (float)Math.max(0.0, Math.min(1.0, (value - min) / span));
      float trackY = rowTop + 9.5F;
      PanelDraw.fill(left, trackY, width, 2.0F, PanelDraw.TRACK_SOFT);
      PanelDraw.fill(left, trackY, width * ratio, 2.0F, PanelDraw.BLUE);
      PanelDraw.box(left + width * ratio - 4.0F, trackY - 3.0F, 8.0F, 8.0F, 4.0F, -1, PanelDraw.BLUE, 1.0F);
      PanelDraw.textRight(valueText, valueRight, rowTop + 12.5F, 5.6F, PanelDraw.INK2, 0.02F);
      previewMini(previewX, rowTop, hits, preview);
      hits.add(new PanelHit(left - 4.0F, rowTop + 1.0F, width + 8.0F, 17.0F, () -> {
         draggingSlider = true;
         draggingSetter = setter;
         draggingMin = min;
         draggingMax = span;
         sliderLeft = left;
         sliderWidth = width;
         drag(PanelDraw.mouseX());
      }));
      resetChip(rightX, rowTop, hits, () -> {
         draggingSetter = null;
         draggingSlider = false;
         setter.accept(defaultValue);
      });
   }

   private static void previewMini(float x, float rowTop, List<PanelHit> hits, Runnable preview) {
      float w = 24.0F;
      float h = 11.0F;
      float y = rowTop + 4.0F;
      boolean hover = PanelDraw.inside(x, y, w, h);
      PanelDraw.box(x, y, w, h, 2.0F, hover ? PanelDraw.PALE : PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
      PanelDraw.textCenter(PanelText.t("试听", "TEST"), x + w * 0.5F, y + 7.8F, 4.2F, PanelDraw.BLUE, 0.0F);
      hits.add(new PanelHit(x, y, w, h, () -> {
         PanelSounds.click();
         preview.run();
      }));
   }

   private static void resetChip(float rightX, float rowTop, List<PanelHit> hits, Runnable action) {
      float width = 22.0F;
      float x = rightX - width;
      float y = rowTop + 4.0F;
      boolean hover = PanelDraw.inside(x, y, width, 11.0F);
      PanelDraw.box(x, y, width, 11.0F, 2.0F, hover ? PanelDraw.PALE : PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
      PanelDraw.textCenter(PanelText.t("默认", "DEF"), x + width * 0.5F, y + 7.8F, 4.4F, PanelDraw.BLUE, 0.0F);
      hits.add(new PanelHit(x, y, width, 11.0F, () -> {
         PanelSounds.switchValue();
         action.run();
      }));
   }

   static boolean isDraggingSlider() {
      return draggingSlider || draggingThemeSlider >= 0;
   }

   static void drag(float logicalX) {
      if (draggingThemeSlider >= 0) {
         themeDrag(logicalX);
      } else if (draggingSlider && !(sliderWidth <= 0.0F)) {
         double ratio = Math.max(0.0, Math.min(1.0, (double)((logicalX - sliderLeft) / sliderWidth)));
         double value = draggingMin + ratio * draggingMax;
         value = Math.round(value / 0.02) * 0.02;
         if (draggingSetter != null) {
            draggingSetter.accept(value);
            FxConfig.saveClient();
         }
      }
   }

   static void release() {
      draggingSlider = false;
      if (draggingThemeSlider >= 0) {
         draggingThemeSlider = -1;
         UiSkin.save();
      }
   }

   private static void colorBox(float x, float top, float width, List<PanelHit> hits) {
      if (!themeFieldsSynced) {
         syncThemeFields();
      }

      int rows = colorOpen ? 4 : 0;
      float height = 16.0F + rows * 21.0F + 5.0F;
      PanelDraw.box(x, top, width, height, 0.0F, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
      float fontSize = PanelText.chinese ? 6.8F : 6.2F;
      float tracking = PanelText.chinese ? 0.18F : 0.26F;
      String title = PanelText.t("颜色", "COLOUR");
      PanelDraw.text(title, x + 9.0F, top + 4.0F + 8.0F, fontSize, PanelDraw.MUTED, tracking);
      float labelWidth = PanelDraw.textWidth(title, fontSize, tracking);
      float ruleLeft = x + 9.0F + labelWidth + 6.0F;
      float arrowX = x + width - 9.0F - 9.0F;
      float textSwatchX = arrowX - 19.0F;
      float mainSwatchX = textSwatchX - 19.0F;
      float resetX = mainSwatchX - 48.0F;
      PanelDraw.hline(ruleLeft, top + 4.0F + 6.0F, resetX - 6.0F - ruleLeft, PanelDraw.LINE);
      themeSwatch(mainSwatchX, top + 4.0F + 1.5F, UiSkin.mainRgb(), colorTarget == 0);
      themeSwatch(textSwatchX, top + 4.0F + 1.5F, UiSkin.textRgb(), colorTarget == 1);
      hits.add(new PanelHit(mainSwatchX - 2.0F, top + 4.0F - 1.0F, 19.0F, 14.0F, () -> {
         PanelSounds.switchValue();
         colorTarget = 0;
         colorOpen = true;
      }));
      hits.add(new PanelHit(textSwatchX - 2.0F, top + 4.0F - 1.0F, 19.0F, 14.0F, () -> {
         PanelSounds.switchValue();
         colorTarget = 1;
         colorOpen = true;
      }));
      String reset = PanelText.t("默认", "DEF");
      float resetSize = 5.4F;
      float resetWidth = PanelDraw.textWidth(reset, resetSize, 0.08F) + 8.0F;
      PanelDraw.box(resetX, top + 4.0F + 1.0F, resetWidth, 10.0F, 2.0F, PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
      PanelDraw.textCenter(reset, resetX + resetWidth * 0.5F, top + 4.0F + 8.6F, resetSize, PanelDraw.BLUE, 0.08F);
      hits.add(new PanelHit(resetX, top + 4.0F, resetWidth, 12.0F, () -> {
         PanelSounds.switchValue();
         UiSkin.resetColors();
         themeFieldsSynced = false;
      }));
      PanelDraw.text(colorOpen ? "v" : ">", arrowX, top + 4.0F + 8.0F, 7.0F, PanelDraw.BLUE, 0.0F);
      hits.add(new PanelHit(x, top, width, 16.0F, () -> {
         colorOpen = !colorOpen;
         PanelSounds.switchValue();
      }));
      if (colorOpen) {
         float rowTop = top + boxRowStart();
         float innerX = x + 9.0F;
         float innerWidth = width - 18.0F;
         float gap = 6.0F;
         float cellWidth = (innerWidth - gap) * 0.5F;
         themeChoice(innerX, rowTop, cellWidth, PanelText.t("主色", "MAIN"), UiSkin.mainRgb(), colorTarget == 0, hits, () -> colorTarget = 0);
         themeChoice(innerX + cellWidth + gap, rowTop, cellWidth, PanelText.t("文字", "TEXT"), UiSkin.textRgb(), colorTarget == 1, hits, () -> colorTarget = 1);
         float sliderTop = rowTop + 21.0F;
         themeSlider(sliderTop, 0, PanelText.t("色相", "HUE"), hits);
         themeSlider(sliderTop + 21.0F, 1, PanelText.t("饱和度", "SATURATION"), hits);
         themeSlider(sliderTop + 42.0F, 2, PanelText.t("亮度", "BRIGHTNESS"), hits);
      }
   }

   private static void themeChoice(float x, float rowTop, float width, String label, int rgb, boolean active, List<PanelHit> hits, Runnable action) {
      float y = rowTop + 2.5F;
      float height = 16.0F;
      PanelDraw.box(x, y, width, height, 0.0F, active ? PanelDraw.BLUE : PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
      PanelDraw.box(x + 5.0F, y + 3.0F, 18.0F, 10.0F, 2.0F, 0xFF000000 | rgb & 16777215, active ? -1 : PanelDraw.LINE, 1.0F);
      PanelDraw.text(label, x + 29.0F, y + 10.5F, 6.2F, active ? -1 : PanelDraw.BLUE, 0.1F);
      PanelDraw.textRight(String.format("%06X", rgb & 16777215), x + width - 5.0F, y + 10.5F, 5.2F, active ? -1 : PanelDraw.FAINT, 0.03F);
      hits.add(new PanelHit(x, y, width, height, () -> {
         PanelSounds.switchValue();
         action.run();
      }));
   }

   private static void themeSwatch(float x, float y, int rgb, boolean active) {
      PanelDraw.box(x, y, 15.0F, 9.0F, 2.0F, 0xFF000000 | rgb & 16777215, active ? PanelDraw.BLUE : PanelDraw.LINE, active ? 2.0F : 1.0F);
   }

   private static void syncThemeFields() {
      for (int i = 0; i < 2; i++) {
         syncThemeColor(i);
      }

      themeFieldsSynced = true;
   }

   private static void syncThemeColor(int i) {
      int rgb = i == 0 ? UiSkin.mainRgb() : UiSkin.textRgb();
      themeHue[i] = FxTheme.hue(rgb);
      themeSat[i] = FxTheme.saturation(rgb);
      themeVal[i] = FxTheme.brightness(rgb);
      themeApplied[i] = rgb;
   }

   private static void refreshThemeFields() {
      for (int i = 0; i < 2; i++) {
         int rgb = i == 0 ? UiSkin.mainRgb() : UiSkin.textRgb();
         if (!themeFieldsSynced || rgb != themeApplied[i]) {
            syncThemeColor(i);
         }
      }

      themeFieldsSynced = true;
   }

   static void resetEditorState() {
      colorOpen = false;
      colorTarget = 0;
      draggingSlider = false;
      draggingThemeSlider = -1;
      refreshThemeFields();
   }

   private static void themeSlider(float rowTop, int index, String label, List<PanelHit> hits) {
      int target = colorTarget;
      float ratio;
      String valueText;
      switch (index) {
         case 0:
            ratio = themeHue[target] / 360.0F;
            valueText = String.format("%d°", (int)Math.min(359.0F, (float)Math.round(themeHue[target])));
            break;
         case 1:
            ratio = themeSat[target];
            valueText = String.format("%.0f%%", themeSat[target] * 100.0F);
            break;
         default:
            ratio = themeVal[target];
            valueText = String.format("%.0f%%", themeVal[target] * 100.0F);
      }

      float labelX = 23.0F;
      float labelSize = 6.9F;
      float tracking = 0.08F;
      PanelDraw.text(label, labelX, rowTop + 14.0F, labelSize, PanelDraw.INK2, tracking);
      float valueWidth = Math.max(34.0F, PanelDraw.textWidth(valueText, 6.6F, 0.04F) + 6.0F);
      float right = 345.0F;
      float trackLeft = labelX + Math.max(54.0F, PanelDraw.textWidth(label, labelSize, tracking) + 10.0F);
      float trackWidth = Math.max(40.0F, right - valueWidth - 8.0F - trackLeft);
      float clamped = Math.max(0.0F, Math.min(1.0F, ratio));
      float trackY = rowTop + 10.0F;
      PanelDraw.fill(trackLeft, trackY, trackWidth, 2.0F, PanelDraw.TRACK_SOFT);
      PanelDraw.fill(trackLeft, trackY, trackWidth * clamped, 2.0F, PanelDraw.BLUE);
      PanelDraw.box(trackLeft + trackWidth * clamped - 4.0F, trackY - 3.0F, 8.0F, 8.0F, 4.0F, -1, PanelDraw.BLUE, 1.0F);
      PanelDraw.textRight(valueText, right, rowTop + 14.0F, 6.6F, PanelDraw.INK2, 0.04F);
      hits.add(new PanelHit(trackLeft - 4.0F, rowTop + 2.0F, trackWidth + 8.0F, 18.0F, () -> {
         draggingThemeSlider = index;
         themeSliderLeft = trackLeft;
         themeSliderWidth = trackWidth;
         themeDrag(PanelDraw.mouseX());
      }));
   }

   private static void themeDrag(float logicalX) {
      if (draggingThemeSlider >= 0 && !(themeSliderWidth <= 0.0F)) {
         float ratio = (float)Math.max(0.0, Math.min(1.0, (double)((logicalX - themeSliderLeft) / themeSliderWidth)));
         int target = colorTarget;
         switch (draggingThemeSlider) {
            case 0:
               themeHue[target] = Math.min(359.9F, ratio * 360.0F);
               break;
            case 1:
               themeSat[target] = ratio;
               break;
            default:
               themeVal[target] = ratio;
         }

         UiSkin.setHsv(target == 1, themeHue[target], themeSat[target], themeVal[target]);
         themeApplied[target] = target == 1 ? UiSkin.textRgb() : UiSkin.mainRgb();
      }
   }

   private static void setBoolean(BooleanValue value, boolean next) {
      FxConfig.setValue(value, next);
      FxConfig.saveClient();
   }

   private interface ControlPainter {
      void paint(int var1);
   }
}
