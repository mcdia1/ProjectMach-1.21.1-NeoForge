package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.survival.SurvivalClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;

final class ControlPanelPageFour {
   private static final float LEFT_X = 14.0F;
   private static final float RIGHT_X = 366.0F;
   private static final float COL_W = 340.0F;
   private static final float TOP = 57.0F;

   private ControlPanelPageFour() {
   }

   static void render(GuiGraphics graphics) {
      float y = 57.0F;
      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.02F, 0.18F), 8.0F)) {
         header(14.0F, y, 340.0F, PanelText.t("飞行日志", "FLIGHT LOG"), PanelText.t("跨死亡保留", "SURVIVES DEATH"));
         PanelDraw.popBlock();
      }

      float statsTop = y + 16.0F;
      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.06F, 0.18F), 8.0F)) {
         bigStat(14.0F, statsTop, 166.0F, PanelText.t("总飞行时长", "TOTAL TIME"), duration(SurvivalClientState.flightTicks()), "");
         bigStat(188.0F, statsTop, 166.0F, PanelText.t("总里程", "TOTAL DISTANCE"), PanelText.num(SurvivalClientState.distanceKm()), "km");
         bigStat(
            14.0F,
            statsTop + 46.0F,
            166.0F,
            PanelText.t("最高速度", "TOP SPEED"),
            PanelText.num(FxConfig.displaySpeed(SurvivalClientState.maxSpeedKmh())),
            FxConfig.speedUnitLabel()
         );
         bigStat(188.0F, statsTop + 46.0F, 166.0F, PanelText.t("最高高度", "TOP ALTITUDE"), PanelText.num(SurvivalClientState.maxAltitude()), "m");
         PanelDraw.popBlock();
      }

      float stageTop = statsTop + 92.0F + 10.0F;
      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.1F, 0.18F), 8.0F)) {
         header(14.0F, stageTop, 340.0F, PanelText.t("各档位累计", "TIME PER STAGE"), null);
         long longest = 0L;

         for (int i = 0; i < 6; i++) {
            longest = Math.max(longest, SurvivalClientState.stageTicks(i));
         }

         for (int i = 0; i < 6; i++) {
            long ticks = SurvivalClientState.stageTicks(i);
            logBar(14.0F, stageTop + 16.0F + i * 23.0F, 340.0F, PanelText.stage(i), duration(ticks), longest <= 0L ? 0.0F : (float)ticks / (float)longest);
         }

         PanelDraw.popBlock();
      }

      float rightY = 73.0F;
      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.08F, 0.18F), 8.0F)) {
         header(366.0F, 57.0F, 340.0F, PanelText.t("计数", "COUNTERS"), null);
         String[][] counters = new String[][]{
            {PanelText.t("超限点火", "OVERDRIVE"), count(0)},
            {PanelText.t("边界跃迁", "BORDER JUMPS"), count(1)},
            {PanelText.t("过热", "OVERHEATS"), count(2)},
            {PanelText.t("坠机", "CRASHES"), count(3)},
            {PanelText.t("升级次数", "UPGRADES"), count(4)},
            {PanelText.t("丢核心", "CORES LOST"), count(5)},
            {PanelText.t("充能次数", "CHARGES"), count(6)},
            {PanelText.t("飞行次数", "FLIGHTS"), count(7)},
            {PanelText.t("充能燃料", "FUEL CHARGED"), PanelText.num(SurvivalClientState.fuelCharged()) + PanelText.t(" 续航分", " END.")},
            {PanelText.t("总耗油", "FUEL BURNED"), PanelText.num(SurvivalClientState.fuelBurned()) + PanelText.t(" 续航分", " END.")},
            {PanelText.t("最长单次", "LONGEST FLIGHT"), duration(SurvivalClientState.maxSessionTicks())},
            {
                  PanelText.t("平均速度", "AVERAGE SPEED"),
                  PanelText.num(FxConfig.displaySpeed(SurvivalClientState.averageSpeedKmh())) + " " + FxConfig.speedUnitLabel()
            }
         };
         float columnWidth = 170.0F;

         for (int i = 0; i < counters.length; i++) {
            float x = 366.0F + i % 2 * columnWidth;
            float rowTop = rightY + i / 2 * 12.0F;
            counterRow(x, rowTop, columnWidth - 10.0F, counters[i][0], counters[i][1]);
         }

         PanelDraw.popBlock();
      }

      float recordTop = rightY + 72.0F + 10.0F;
      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.12F, 0.18F), 8.0F)) {
         header(366.0F, recordTop, 340.0F, PanelText.t("记录", "RECORDS"), null);
         long firstDay = SurvivalClientState.firstFlightDay();
         String first = firstDay < 0L ? PanelText.t("未首飞", "NEVER") : PanelText.t("第 ", "DAY ") + (firstDay / 24000L + 1L) + PanelText.t(" 天", "");
         int stageIndex = currentStageIndex();
         String[][] records = new String[][]{
            {PanelText.t("首次飞行", "FIRST FLIGHT"), first},
            {PanelText.t("当前 MK", "CURRENT MK"), PanelText.mk(SurvivalClientState.displayMk())},
            {PanelText.t("当前档位", "CURRENT STAGE"), PanelText.stage(stageIndex)},
            {
                  PanelText.t("核心", "CORE"),
                  SurvivalClientState.hasCore() ? (SurvivalClientState.offline() ? "OFFLINE" : PanelText.t("在线", "ONLINE")) : PanelText.t("未穿戴", "NOT WORN")
            }
         };

         for (int i = 0; i < records.length; i++) {
            counterRow(366.0F, recordTop + 16.0F + i * 13.0F, 340.0F, records[i][0], records[i][1]);
         }

         PanelDraw.popBlock();
      }
   }

   private static int currentStageIndex() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player == null) {
         return 0;
      } else if (!player.isFallFlying()) {
         return 0;
      } else {
         return switch (DabrBoost.getStage()) {
            case 1 -> 2;
            case 2 -> 3;
            case 3 -> 4;
            default -> 1;
         };
      }
   }

   private static void header(float x, float top, float width, String label, String right) {
      float pixelSize = PanelText.chinese ? 7.4F : 6.5F;
      float tracking = PanelText.chinese ? 0.18F : 0.28F;
      PanelDraw.text(label, x, top + pixelSize * 0.92F, pixelSize, PanelDraw.MUTED, tracking);
      float left = x + PanelDraw.textWidth(label, pixelSize, tracking) + 6.0F;
      float rightEdge = x + width - 4.0F;
      if (right != null) {
         PanelDraw.textRight(right, x + width, top + 5.98F, 6.5F, PanelDraw.FAINT, 0.14F);
         rightEdge -= PanelDraw.textWidth(right, 6.5F, 0.14F) + 6.0F;
      }

      if (rightEdge > left) {
         PanelDraw.hline(left, top + pixelSize * 0.55F, rightEdge - left, PanelDraw.LINE);
      }
   }

   private static void bigStat(float x, float top, float width, String label, String value, String unit) {
      PanelDraw.box(x, top, width, 40.0F, 0.0F, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
      PanelDraw.text(label, x + 8.0F, top + 11.0F, 5.3F, PanelDraw.MUTED, 0.18F);
      float valueWidth = PanelDraw.textWidth(value, 16.0F, 0.02F);
      PanelDraw.text(value, x + 8.0F, top + 32.0F, 16.0F, PanelDraw.INK, 0.02F);
      if (!unit.isEmpty()) {
         PanelDraw.text(unit, x + 8.0F + valueWidth + 3.0F, top + 32.0F, 6.0F, PanelDraw.MUTED, 0.06F);
      }
   }

   private static void logBar(float x, float top, float width, String label, String value, float ratio) {
      PanelDraw.text(label, x, top + 6.0F, 5.9F, PanelDraw.MUTED, 0.05F);
      PanelDraw.textRight(value, x + width, top + 6.0F, 6.2F, PanelDraw.INK2, 0.05F);
      PanelDraw.fill(x, top + 10.0F, width, 3.0F, PanelDraw.TRACK_SOFT);
      float clamped = Math.max(0.0F, Math.min(1.0F, ratio));
      if (clamped > 0.002F) {
         PanelDraw.bar(x, top + 10.0F, width * clamped, 3.0F, 1.0F, PanelDraw.TRACK_SOFT, PanelDraw.BLUE_BRIGHT, PanelDraw.BLUE);
      }
   }

   private static void counterRow(float x, float top, float width, String label, String value) {
      PanelDraw.text(label, x, top + 9.0F, 6.0F, PanelDraw.MUTED, 0.05F);
      PanelDraw.textRight(value, x + width, top + 9.0F, 6.4F, PanelDraw.INK2, 0.05F);
      dottedLine(x, top + 11.5F, width, PanelDraw.LINE);
   }

   private static void dottedLine(float x, float y, float width, int color) {
      float step = 3.0F;

      for (float cursor = 0.0F; cursor < width; cursor += step) {
         PanelDraw.fill(x + cursor, y, Math.min(1.5F, width - cursor), 0.6F, color);
      }
   }

   private static float noteHeight() {
      return 37.0F;
   }

   private static void note(float x, float top, float width, float height) {
      PanelDraw.box(x, top, width, height, 0.0F, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
      PanelDraw.fill(x, top, 2.0F, height, PanelDraw.BLUE_BRIGHT);
      PanelDraw.text(PanelText.t("统计说明", "ABOUT THE LOG"), x + 8.0F, top + 12.0F, 5.4F, PanelDraw.INK2, 0.2F);
      String body = PanelText.t("日志跟玩家走，跨死亡保留；多人服务器各记各的。", "The log follows the pilot through death; on a server every pilot keeps their own.");
      PanelDraw.text(body, x + 8.0F, top + 23.0F, 5.8F, PanelDraw.MUTED, 0.02F);
   }

   private static String count(int index) {
      return String.valueOf(SurvivalClientState.counter(index));
   }

   static String duration(long ticks) {
      long seconds = Math.max(0L, ticks / 20L);
      if (seconds < 60L) {
         return seconds + PanelText.t(" 秒", " s");
      } else {
         long minutes = seconds / 60L;
         if (minutes < 60L) {
            return minutes + PanelText.t(" 分", " m");
         } else {
            long hours = minutes / 60L;
            long rest = minutes % 60L;
            return hours + PanelText.t(" 时 ", " h ") + String.format("%02d", rest) + PanelText.t(" 分", " m");
         }
      }
   }
}
