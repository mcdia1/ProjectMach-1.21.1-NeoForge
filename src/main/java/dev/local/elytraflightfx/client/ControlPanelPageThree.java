package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

final class ControlPanelPageThree {
   private static final float LEFT_X = 14.0F;
   private static final float RIGHT_X = 230.0F;
   private static final float LIST_W = 206.0F;
   private static final float RIGHT_W = 476.0F;
   private static final float TOP = 57.0F;
   private static final float ROW_H = 21.0F;
   private static final float BOX_PAD_TOP = 4.0F;
   private static final float HEADER_H = 12.0F;
   private static final float PAD_X = 9.0F;
   private static final float PAD_BOTTOM = 5.0F;
   private static String selected = "afterburner";
   private static int draggingRow = -1;
   private static double draggingMin;
   private static double draggingMax;
   private static int draggingComponent;
   private static float draggingLeft;
   private static float draggingWidth;

   private ControlPanelPageThree() {
   }

   static void render(GuiGraphics graphics, List<PanelHit> hits) {
      if (!EffectOffsets.EFFECTS.isEmpty()) {
         if (indexOf(selected) < 0) {
            selected = EffectOffsets.EFFECTS.get(0).id();
         }

         renderList(hits);
         renderParams(hits);
         renderSoundGroup(hits);
      }
   }

   private static void renderSoundGroup(List<PanelHit> hits) {
      String id = selected;
      float paramsHeight = boxHeight(rowsFor(id).size() + 1);
      float top = 57.0F + paramsHeight + 8.0F;
      float rows = 5.0F;
      float rowH = 18.0F;
      float height = 16.0F + rows * rowH + 5.0F;
      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.11F, 0.18F), 8.0F)) {
         PanelDraw.box(230.0F, top, 476.0F, height, 0.0F, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
         header(230.0F, top, 476.0F, PanelText.t("第三人称音效", "THIRD PERSON SOUND"), null);
         float rowTop = top + 4.0F + 12.0F;
         ControlPanelPageTwo.thirdPersonVolumeRow(
            230.0F,
            476.0F,
            rowTop,
            hits,
            "volRemoteMaster",
            (Double)FxConfig.REMOTE_MASTER_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.REMOTE_MASTER_VOLUME, v),
            SoundPreviews::remoteMaster
         );
         ControlPanelPageTwo.thirdPersonVolumeRow(
            230.0F,
            476.0F,
            rowTop + rowH,
            hits,
            "volRemoteBoom",
            (Double)FxConfig.REMOTE_BOOM_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.REMOTE_BOOM_VOLUME, v),
            SoundPreviews::remoteBoomPass
         );
         ControlPanelPageTwo.thirdPersonVolumeRow(
            230.0F,
            476.0F,
            rowTop + 2.0F * rowH,
            hits,
            "volRemoteAir",
            (Double)FxConfig.REMOTE_AIR_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.REMOTE_AIR_VOLUME, v),
            SoundPreviews::remoteAir
         );
         ControlPanelPageTwo.thirdPersonVolumeRow(
            230.0F,
            476.0F,
            rowTop + 3.0F * rowH,
            hits,
            "volRemoteSuper",
            (Double)FxConfig.REMOTE_SUPER_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.REMOTE_SUPER_VOLUME, v),
            SoundPreviews::remoteSuper
         );
         ControlPanelPageTwo.thirdPersonVolumeRow(
            230.0F,
            476.0F,
            rowTop + 4.0F * rowH,
            hits,
            "volRemoteOd",
            (Double)FxConfig.REMOTE_OD_VOLUME.get(),
            4.0,
            v -> FxConfig.setValue(FxConfig.REMOTE_OD_VOLUME, v),
            SoundPreviews::remoteOdPass
         );
         PanelDraw.popBlock();
      }
   }

   private static void renderList(List<PanelHit> hits) {
      List<EffectOffsets.Entry> effects = EffectOffsets.EFFECTS;
      float height = boxHeight(effects.size());
      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.02F, 0.18F), 8.0F)) {
         PanelDraw.box(14.0F, 57.0F, 206.0F, height, 0.0F, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
         header(14.0F, 57.0F, 206.0F, PanelText.t("特效", "EFFECTS"), null);

         for (int i = 0; i < effects.size(); i++) {
            EffectOffsets.Entry entry = effects.get(i);
            float rowTop = 57.0F + boxRowStart() + i * 21.0F;
            boolean active = entry.id().equals(selected);
            if (active) {
               PanelDraw.fill(14.0F, rowTop, 206.0F, 21.0F, PanelDraw.PALE);
               PanelDraw.fill(14.0F, rowTop, 2.0F, 21.0F, PanelDraw.BLUE);
            }

            PanelDraw.text(name(entry), 23.0F + (active ? 4.0F : 0.0F), rowTop + 14.0F, 6.9F, active ? PanelDraw.BLUE : PanelDraw.INK2, 0.08F);
            String id = entry.id();
            hits.add(new PanelHit(14.0F, rowTop, 206.0F, 21.0F, () -> {
               PanelSounds.click();
               selected = id;
            }));
         }

         PanelDraw.popBlock();
      }
   }

   private static List<ControlPanelPageThree.Row> rowsFor(String id) {
      List<ControlPanelPageThree.Row> rows = new ArrayList<>(6);
      rows.add(
         new ControlPanelPageThree.Row(PanelText.t("左右", "LEFT / RIGHT"), 0, EffectOffsets.componentMin(id, 0), EffectOffsets.componentMax(id, 0), "%+.2f")
      );
      rows.add(
         new ControlPanelPageThree.Row(PanelText.t("前后", "FRONT / BACK"), 1, EffectOffsets.componentMin(id, 1), EffectOffsets.componentMax(id, 1), "%+.2f")
      );
      rows.add(new ControlPanelPageThree.Row(PanelText.t("上下", "UP / DOWN"), 2, EffectOffsets.componentMin(id, 2), EffectOffsets.componentMax(id, 2), "%+.2f"));
      if (EffectOffsets.scalable(id)) {
         rows.add(new ControlPanelPageThree.Row(PanelText.t("大小", "SIZE"), 3, EffectOffsets.componentMin(id, 3), EffectOffsets.componentMax(id, 3), "%.2f"));
      }

      if (EffectOffsets.lengthAdjustable(id)) {
         rows.add(new ControlPanelPageThree.Row(PanelText.t("长度", "LENGTH"), 4, EffectOffsets.componentMin(id, 4), EffectOffsets.componentMax(id, 4), "%.2f"));
      }

      if (EffectOffsets.spacingAdjustable(id)) {
         rows.add(new ControlPanelPageThree.Row(PanelText.t("间距", "SPACING"), 5, EffectOffsets.componentMin(id, 5), EffectOffsets.componentMax(id, 5), "%.2f"));
      }

      return rows;
   }

   private static void renderParams(List<PanelHit> hits) {
      String id = selected;
      List<ControlPanelPageThree.Row> rows = rowsFor(id);
      float height = boxHeight(rows.size() + 1);
      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.06F, 0.18F), 8.0F)) {
         PanelDraw.box(230.0F, 57.0F, 476.0F, height, 0.0F, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
         header(230.0F, 57.0F, 476.0F, PanelText.t("参数", "PARAMETERS"), PanelText.t("方向：左右 / 前后 / 上下（按飞行姿态）", "LEFT/RIGHT · FRONT/BACK · UP/DOWN"));
         float firstTop = 57.0F + boxRowStart();

         for (int i = 0; i < rows.size(); i++) {
            ControlPanelPageThree.Row row = rows.get(i);
            sliderRow(230.0F, 476.0F, firstTop + i * 21.0F, hits, row, id);
         }

         float resetTop = firstTop + rows.size() * 21.0F;
         button(697.0F, resetTop, PanelText.t("重置此特效", "RESET EFFECT"), hits, () -> {
            for (int component = 0; component <= 5; component++) {
               EffectOffsets.setComponent(id, component, EffectOffsets.componentDefault(id, component));
            }

            EffectOffsets.flush();
            ControlPanelScreen.showHint(PanelText.t("特效位置已恢复默认", "Effect placement reset"));
         }, 88.0F);
         button(599.0F, resetTop, PanelText.t("编辑特效", "EDIT"), hits, () -> EffectEditScreen.open(selected), 88.0F);
         PanelDraw.text(PanelText.t("位置 / 大小 / 长度 / 间距", "POSITION / SIZE / LENGTH / SPACING"), 239.0F, resetTop + 14.0F, 6.2F, PanelDraw.MUTED, 0.06F);
         PanelDraw.popBlock();
      }
   }

   private static void sliderRow(float boxX, float boxWidth, float rowTop, List<PanelHit> hits, ControlPanelPageThree.Row row, String id) {
      float labelX = boxX + 9.0F;
      PanelDraw.text(row.label(), labelX, rowTop + 14.0F, 6.9F, PanelDraw.INK2, 0.08F);
      float rightX = boxX + boxWidth - 9.0F;
      double value = EffectOffsets.component(id, row.component());
      double span = Math.max(1.0E-4, row.max() - row.min());
      float ratio = (float)Math.max(0.0, Math.min(1.0, (value - row.min()) / span));
      float valueWidth = 40.0F;
      float chip = 20.0F;
      float trackWidth = 150.0F;
      float trackLeft = rightX - chip - 5.0F - valueWidth - 5.0F - trackWidth;
      float trackY = rowTop + 9.5F;
      PanelDraw.fill(trackLeft, trackY, trackWidth, 2.0F, PanelDraw.TRACK_SOFT);
      PanelDraw.fill(trackLeft, trackY, trackWidth * ratio, 2.0F, PanelDraw.BLUE);
      PanelDraw.box(trackLeft + trackWidth * ratio - 4.0F, trackY - 3.0F, 8.0F, 8.0F, 4.0F, -1, PanelDraw.BLUE, 1.0F);
      PanelDraw.textRight(String.format(row.format(), value), rightX - chip - 5.0F, rowTop + 12.5F, 6.2F, PanelDraw.INK2, 0.04F);
      resetChip(rightX, rowTop, hits, () -> {
         EffectOffsets.setComponent(id, row.component(), EffectOffsets.componentDefault(id, row.component()));
         EffectOffsets.flush();
      });
      double fMin = row.min();
      int component = row.component();
      hits.add(new PanelHit(trackLeft - 4.0F, rowTop + 1.0F, trackWidth + 8.0F, 18.0F, () -> {
         draggingRow = component;
         draggingComponent = component;
         draggingMin = fMin;
         draggingMax = span;
         draggingLeft = trackLeft;
         draggingWidth = trackWidth;
         drag(PanelDraw.mouseX(), id);
      }));
   }

   private static void resetChip(float rightX, float rowTop, List<PanelHit> hits, Runnable action) {
      float width = 20.0F;
      float x = rightX - width;
      float y = rowTop + 3.0F;
      boolean hover = PanelDraw.inside(x, y, width, 13.0F);
      PanelDraw.box(x, y, width, 13.0F, 2.0F, hover ? PanelDraw.PALE : PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
      PanelDraw.textCenter(PanelText.t("默认", "DEF"), x + width * 0.5F, y + 9.0F, 4.6F, PanelDraw.BLUE, 0.02F);
      hits.add(new PanelHit(x, y, width, 13.0F, () -> {
         PanelSounds.switchValue();
         action.run();
      }));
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

   private static void header(float x, float top, float width, String label, String right) {
      float pixelSize = PanelText.chinese ? 6.8F : 6.2F;
      float tracking = PanelText.chinese ? 0.18F : 0.26F;
      PanelDraw.text(label, x + 9.0F, top + 4.0F + 8.0F, pixelSize, PanelDraw.MUTED, tracking);
      float left = x + 9.0F + PanelDraw.textWidth(label, pixelSize, tracking) + 6.0F;
      float rightEdge = x + width - 9.0F;
      if (right != null) {
         PanelDraw.textRight(right, x + width - 9.0F, top + 4.0F + 8.0F, 5.2F, PanelDraw.FAINT, 0.04F);
         rightEdge -= PanelDraw.textWidth(right, 5.2F, 0.04F) + 6.0F;
      }

      if (rightEdge > left) {
         PanelDraw.hline(left, top + 4.0F + 6.0F, rightEdge - left, PanelDraw.LINE);
      }
   }

   private static float boxHeight(int rows) {
      return 16.0F + rows * 21.0F + 5.0F;
   }

   private static float boxRowStart() {
      return 16.0F;
   }

   static boolean isDragging() {
      return draggingRow >= 0;
   }

   static void drag(float logicalX, String id) {
      if (draggingRow >= 0 && !(draggingWidth <= 0.0F)) {
         float ratio = (float)Math.max(0.0, Math.min(1.0, (double)((logicalX - draggingLeft) / draggingWidth)));
         double value = draggingMin + ratio * draggingMax;
         EffectOffsets.setComponent(id, draggingComponent, value);
      }
   }

   static void release() {
      if (draggingRow >= 0) {
         draggingRow = -1;
         EffectOffsets.flush();
      }
   }

   static void dragOnPage(float logicalX) {
      drag(logicalX, selected);
   }

   private static String name(EffectOffsets.Entry entry) {
      return PanelText.chinese ? entry.zh() : entry.en();
   }

   private static int indexOf(String id) {
      for (int i = 0; i < EffectOffsets.EFFECTS.size(); i++) {
         if (EffectOffsets.EFFECTS.get(i).id().equals(id)) {
            return i;
         }
      }

      return -1;
   }

   private record Row(String label, int component, double min, double max, String format) {
   }
}
