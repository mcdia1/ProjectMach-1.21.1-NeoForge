package dev.local.elytraflightfx.client;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class KeyBindScreen extends Screen {
   private static final int[] PRESS_OPTIONS = new int[]{2, 3, 4, 5};
   private static final int[] INTERVAL_OPTIONS = new int[]{150, 250, 400, 600};
   private final int action;
   private final Screen parent;
   private int step;
   private int pendingType = -1;
   private int presses = 3;
   private int interval = 250;
   private final Set<Integer> comboDown = new LinkedHashSet<>();
   private final List<Integer> comboOrder = new ArrayList<>();

   public KeyBindScreen(int action, Screen parent) {
      super(Component.literal("Key Binding"));
      this.action = action;
      this.parent = parent;
      MachBinds.ensureLoaded();
   }

   public boolean isPauseScreen() {
      return true;
   }

   public void onClose() {
      Minecraft.getInstance().setScreen(this.parent);
   }

   private float cardX() {
      return this.width / 2.0F - 190.0F;
   }

   private float cardY() {
      return this.height / 2.0F - 96.0F;
   }

   private boolean inside(double mouseX, double mouseY, float x, float y, float w, float h) {
      return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
   }

   private boolean vanilla() {
      return UiSkin.vanilla();
   }

   private float textWidth(String text, float size) {
      return this.vanilla() ? this.font.width(text) * size / 8.0F : MsdfFont.width(text, size);
   }

   private void drawText(GuiGraphics graphics, String text, float x, float baseline, float size, int color) {
      if (text != null && !text.isEmpty()) {
         if (this.vanilla()) {
            float glyphScale = size / 8.0F;
            graphics.pose().pushPose();
            graphics.pose().translate(x, baseline - size * 0.82F, 0.0F);
            graphics.pose().scale(glyphScale, glyphScale, 1.0F);
            graphics.drawString(this.font, text, 0, 0, color, true);
            graphics.pose().popPose();
         } else {
            MsdfFont.draw(graphics, text, x, baseline, size, color);
         }
      }
   }

   private void drawButton(GuiGraphics graphics, float x, float y, float w, float h, String label, boolean primary, int mouseX, int mouseY) {
      boolean hover = this.inside(mouseX, mouseY, x, y, w, h);
      if (this.vanilla()) {
         int fill = primary ? (hover ? -10575030 : -11630020) : (hover ? -6250336 : -7631989);
         graphics.fill((int)x, (int)y, (int)(x + w), (int)(y + h), fill);
         int light = !primary && !hover ? -4144960 : -1;
         int dark = -11908534;
         graphics.fill((int)x, (int)y, (int)(x + w), (int)y + 1, light);
         graphics.fill((int)x, (int)y, (int)x + 1, (int)(y + h), light);
         graphics.fill((int)x, (int)(y + h) - 1, (int)(x + w), (int)(y + h), dark);
         graphics.fill((int)(x + w) - 1, (int)y, (int)(x + w), (int)(y + h), dark);
         outline(graphics, x, y, w, h, -16777216);
         if (hover && !primary) {
            outline(graphics, x, y, w, h, -1);
         }

         float textWidth = this.textWidth(label, 6.0F);
         this.drawText(graphics, label, x + w / 2.0F - textWidth / 2.0F, y + h / 2.0F + 5.0F, 6.0F, -1);
      } else {
         int fill = !primary && !hover ? -1 : -1379329;
         graphics.fill((int)x, (int)y, (int)(x + w), (int)(y + h), fill);
         graphics.fill((int)x, (int)y, (int)(x + w), (int)y + 1, -6307616);
         graphics.fill((int)x, (int)(y + h) - 1, (int)(x + w), (int)(y + h), -6307616);
         graphics.fill((int)x, (int)y, (int)x + 1, (int)(y + h), -6307616);
         graphics.fill((int)(x + w) - 1, (int)y, (int)(x + w), (int)(y + h), -6307616);
         this.drawText(
            graphics, label, x + w / 2.0F - this.textWidth(label, 6.0F) / 2.0F, y + h / 2.0F + 5.0F, 6.0F, !hover && !primary ? -14732473 : this.accentColor()
         );
      }
   }

   private static void outline(GuiGraphics graphics, float x, float y, float w, float h, int color) {
      graphics.fill((int)x, (int)y, (int)(x + w), (int)y + 1, color);
      graphics.fill((int)x, (int)(y + h) - 1, (int)(x + w), (int)(y + h), color);
      graphics.fill((int)x, (int)y, (int)x + 1, (int)(y + h), color);
      graphics.fill((int)(x + w) - 1, (int)y, (int)(x + w), (int)(y + h), color);
   }

   private int cardBackground() {
      return this.vanilla() ? -535818224 : -525314;
   }

   private int cardBorder() {
      return this.vanilla() ? -16777216 : -8476984;
   }

   private int titleColor() {
      return this.vanilla() ? -1513240 : -15322550;
   }

   private int subColor() {
      return this.vanilla() ? -5197648 : -10848880;
   }

   private int accentColor() {
      return this.vanilla() ? 0xFF000000 | UiSkin.mainRgb() & 16777215 : -14395720;
   }

   private int hintColor() {
      return this.vanilla() ? -7434610 : -8744022;
   }

   private int scrimColor() {
      return this.vanilla() ? -1341124592 : 1711276032;
   }

   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      boolean vanilla = this.vanilla();
      graphics.fill(0, 0, this.width, this.height, this.scrimColor());
      float cx = this.cardX();
      float cy = this.cardY();
      graphics.fill((int)cx, (int)cy, (int)cx + 380, (int)cy + 192, this.cardBackground());
      if (vanilla) {
         graphics.fill((int)cx, (int)cy, (int)cx + 380, (int)cy + 1, -6645094);
         graphics.fill((int)cx, (int)cy, (int)cx + 1, (int)cy + 192, -6645094);
         graphics.fill((int)cx, (int)cy + 191, (int)cx + 380, (int)cy + 192, -12961222);
         graphics.fill((int)cx + 379, (int)cy, (int)cx + 380, (int)cy + 192, -12961222);
         outline(graphics, cx, cy, 380.0F, 192.0F, -16777216);
      } else {
         graphics.fill((int)cx, (int)cy, (int)cx + 380, (int)cy + 1, this.cardBorder());
         graphics.fill((int)cx, (int)cy + 191, (int)cx + 380, (int)cy + 192, this.cardBorder());
         graphics.fill((int)cx, (int)cy, (int)cx + 1, (int)cy + 192, this.cardBorder());
         graphics.fill((int)cx + 379, (int)cy, (int)cx + 380, (int)cy + 192, this.cardBorder());
      }

      this.drawText(graphics, MachBinds.name(this.action), cx + 16.0F, cy + 22.0F, 8.0F, this.titleColor());
      this.drawText(graphics, PanelText.t("当前：", "NOW: ") + MachBinds.describe(this.action), cx + 16.0F, cy + 36.0F, 5.6F, this.subColor());
      switch (this.step) {
         case 0:
            this.renderChoose(graphics, cx, cy, mouseX, mouseY);
            break;
         case 2:
            this.renderMultiOptions(graphics, cx, cy, mouseX, mouseY);
            break;
         default:
            this.renderCapture(graphics, cx, cy);
      }

      this.drawText(graphics, PanelText.t("ESC 返回", "ESC BACK"), cx + 16.0F, cy + 184.0F, 5.0F, this.hintColor());
   }

   private void renderChoose(GuiGraphics graphics, float cx, float cy, int mouseX, int mouseY) {
      this.drawText(graphics, PanelText.t("先选类型，再录按键", "PICK A TYPE, THEN CAPTURE"), cx + 16.0F, cy + 56.0F, 5.4F, this.subColor());
      float x = cx + 16.0F;
      float w = 348.0F;
      float y = cy + 64.0F;
      this.drawButton(graphics, x, y, w, 22.0F, PanelText.t("单点按键", "SINGLE KEY"), false, mouseX, mouseY);
      this.drawButton(graphics, x, y + 26.0F, w, 22.0F, PanelText.t("组合键（同时按住多个键）", "COMBO (HOLD SEVERAL)"), false, mouseX, mouseY);
      this.drawButton(graphics, x, y + 52.0F, w, 22.0F, PanelText.t("连按（点几下 + 间隔）", "MULTI PRESS (COUNT + GAP)"), false, mouseX, mouseY);
      this.drawButton(graphics, x, y + 78.0F, w, 22.0F, PanelText.t("清除绑定", "CLEAR BINDING"), false, mouseX, mouseY);
   }

   private void renderMultiOptions(GuiGraphics graphics, float cx, float cy, int mouseX, int mouseY) {
      this.drawText(graphics, PanelText.t("连按设置", "MULTI PRESS SETUP"), cx + 16.0F, cy + 58.0F, 6.4F, this.accentColor());
      this.drawText(graphics, PanelText.t("点几下：", "PRESSES:"), cx + 16.0F, cy + 78.0F, 5.6F, this.subColor());

      for (int i = 0; i < PRESS_OPTIONS.length; i++) {
         float x = cx + 74.0F + i * 46.0F;
         boolean selected = this.presses == PRESS_OPTIONS[i];
         this.drawButton(graphics, x, cy + 66.0F, 40.0F, 16.0F, String.valueOf(PRESS_OPTIONS[i]), selected, mouseX, mouseY);
      }

      this.drawText(graphics, PanelText.t("间隔：", "GAP:"), cx + 16.0F, cy + 106.0F, 5.6F, this.subColor());

      for (int i = 0; i < INTERVAL_OPTIONS.length; i++) {
         float x = cx + 74.0F + i * 62.0F;
         boolean selected = this.interval == INTERVAL_OPTIONS[i];
         this.drawButton(graphics, x, cy + 94.0F, 56.0F, 16.0F, INTERVAL_OPTIONS[i] + " ms", selected, mouseX, mouseY);
      }

      this.drawButton(graphics, cx + 16.0F, cy + 126.0F, 150.0F, 22.0F, PanelText.t("开始录制按键", "RECORD KEY"), true, mouseX, mouseY);
      this.drawButton(graphics, cx + 174.0F, cy + 126.0F, 90.0F, 22.0F, PanelText.t("返回", "BACK"), false, mouseX, mouseY);
   }

   private void renderCapture(GuiGraphics graphics, float cx, float cy) {
      String hint;
      if (this.pendingType == 0) {
         hint = PanelText.t("请按下一个按键（也可以按鼠标键）", "PRESS A KEY (OR A MOUSE BUTTON)");
      } else if (this.pendingType == 2) {
         hint = PanelText.t("请按一下要连按的按键", "PRESS THE KEY TO REPEAT");
      } else {
         hint = PanelText.t("请按住组合键，松开后保存", "HOLD THE COMBO, RELEASE TO SAVE");
      }

      this.drawText(graphics, hint, cx + 16.0F, cy + 74.0F, 6.4F, this.accentColor());
      if (this.pendingType == 1) {
         StringBuilder held = new StringBuilder();

         for (int token : this.comboOrder) {
            if (held.length() > 0) {
               held.append(" + ");
            }

            held.append(MachBinds.label(token));
         }

         this.drawText(
            graphics, held.length() == 0 ? PanelText.t("（还没有按键）", "(nothing held yet)") : held.toString(), cx + 16.0F, cy + 100.0F, 7.0F, this.titleColor()
         );
      } else {
         this.drawText(graphics, PanelText.t("等待输入…", "WAITING..."), cx + 16.0F, cy + 100.0F, 6.0F, this.hintColor());
      }

      if (this.pendingType == 2) {
         this.drawText(
            graphics,
            PanelText.t("当前设置：", "SETUP: ") + this.presses + PanelText.t(" 下 / ", " x / ") + this.interval + " ms",
            cx + 16.0F,
            cy + 120.0F,
            5.4F,
            this.subColor()
         );
      }
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      float cx = this.cardX();
      float cy = this.cardY();
      if (this.step == 0) {
         float x = cx + 16.0F;
         float w = 348.0F;
         float y = cy + 64.0F;
         if (this.inside(mouseX, mouseY, x, y, w, 22.0F)) {
            this.startCapture(0);
            return true;
         } else if (this.inside(mouseX, mouseY, x, y + 26.0F, w, 22.0F)) {
            this.startCapture(1);
            return true;
         } else if (this.inside(mouseX, mouseY, x, y + 52.0F, w, 22.0F)) {
            this.step = 2;
            PanelSounds.click();
            return true;
         } else if (this.inside(mouseX, mouseY, x, y + 78.0F, w, 22.0F)) {
            MachBinds.clear(this.action);
            PanelSounds.ok();
            this.onClose();
            return true;
         } else {
            return super.mouseClicked(mouseX, mouseY, button);
         }
      } else if (this.step == 2) {
         for (int i = 0; i < PRESS_OPTIONS.length; i++) {
            if (this.inside(mouseX, mouseY, cx + 74.0F + i * 46.0F, cy + 66.0F, 40.0F, 16.0F)) {
               this.presses = PRESS_OPTIONS[i];
               PanelSounds.switchValue();
               return true;
            }
         }

         for (int ix = 0; ix < INTERVAL_OPTIONS.length; ix++) {
            if (this.inside(mouseX, mouseY, cx + 74.0F + ix * 62.0F, cy + 94.0F, 56.0F, 16.0F)) {
               this.interval = INTERVAL_OPTIONS[ix];
               PanelSounds.switchValue();
               return true;
            }
         }

         if (this.inside(mouseX, mouseY, cx + 16.0F, cy + 126.0F, 150.0F, 22.0F)) {
            this.startCapture(2);
            return true;
         } else if (this.inside(mouseX, mouseY, cx + 174.0F, cy + 126.0F, 90.0F, 22.0F)) {
            this.step = 0;
            PanelSounds.click();
            return true;
         } else {
            return super.mouseClicked(mouseX, mouseY, button);
         }
      } else if (button != 0 && button != 1) {
         return super.mouseClicked(mouseX, mouseY, button);
      } else {
         int token = MachBinds.mouseToken(button);
         if (this.pendingType == 0) {
            MachBinds.bindSingle(this.action, token);
            this.finish();
            return true;
         } else if (this.pendingType == 2) {
            MachBinds.bindMulti(this.action, token, this.presses, this.interval);
            this.finish();
            return true;
         } else {
            if (!this.comboDown.contains(token)) {
               this.comboDown.add(token);
               this.comboOrder.add(token);
            }

            return true;
         }
      }
   }

   private void startCapture(int type) {
      this.pendingType = type;
      this.step = 1;
      this.comboDown.clear();
      this.comboOrder.clear();
      PanelSounds.click();
   }

   private void finish() {
      PanelSounds.ok();
      this.onClose();
   }

   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      if (keyCode == 256) {
         if (this.step == 1) {
            this.step = this.pendingType == 2 ? 2 : 0;
            this.pendingType = -1;
            this.comboDown.clear();
            this.comboOrder.clear();
            return true;
         } else {
            this.onClose();
            return true;
         }
      } else if (this.step != 1) {
         return super.keyPressed(keyCode, scanCode, modifiers);
      } else if (keyCode == -1) {
         return true;
      } else {
         int token = MachBinds.keyToken(keyCode);
         if (this.pendingType == 1) {
            if (!this.comboDown.contains(token)) {
               this.comboDown.add(token);
               this.comboOrder.add(token);
            }

            return true;
         } else if (this.pendingType == 2) {
            MachBinds.bindMulti(this.action, token, this.presses, this.interval);
            this.finish();
            return true;
         } else {
            MachBinds.bindSingle(this.action, token);
            this.finish();
            return true;
         }
      }
   }

   public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
      if (this.step == 1 && this.pendingType == 1) {
         this.comboDown.remove(MachBinds.keyToken(keyCode));
         if (this.comboDown.isEmpty() && !this.comboOrder.isEmpty()) {
            int[] tokens = new int[this.comboOrder.size()];

            for (int i = 0; i < tokens.length; i++) {
               tokens[i] = this.comboOrder.get(i);
            }

            MachBinds.bindCombo(this.action, tokens);
            this.finish();
         }

         return true;
      } else {
         return super.keyReleased(keyCode, scanCode, modifiers);
      }
   }

   public boolean mouseReleased(double mouseX, double mouseY, int button) {
      if (this.step == 1 && this.pendingType == 1) {
         this.comboDown.remove(MachBinds.mouseToken(button));
         if (this.comboDown.isEmpty() && !this.comboOrder.isEmpty()) {
            int[] tokens = new int[this.comboOrder.size()];

            for (int i = 0; i < tokens.length; i++) {
               tokens[i] = this.comboOrder.get(i);
            }

            MachBinds.bindCombo(this.action, tokens);
            this.finish();
         }

         return true;
      } else {
         return super.mouseReleased(mouseX, mouseY, button);
      }
   }
}
