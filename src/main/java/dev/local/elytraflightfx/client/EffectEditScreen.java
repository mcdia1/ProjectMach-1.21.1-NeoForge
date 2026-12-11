package dev.local.elytraflightfx.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class EffectEditScreen extends Screen {
   private static String pendingId = "afterburner";
   private final List<EffectEditScreen.Btn> buttons = new ArrayList<>();
   private final List<EffectEditScreen.Slider> sliders = new ArrayList<>();
   private final List<EffectEditScreen.EffectBtn> effectButtons = new ArrayList<>();
   private String current = "afterburner";
   private int draggingComponent = -1;
   private boolean orbiting;
   private double orbitLastX;
   private double orbitLastY;
   private double dragLastX;

   public EffectEditScreen() {
      super(Component.literal("Edit Effect"));
   }

   public static void open(String effectId) {
      if (CoreGate.allowPanel()) {
         pendingId = effectId;
         Minecraft.getInstance().setScreen(new EffectEditScreen());
      }
   }

   public boolean isPauseScreen() {
      return false;
   }

   protected void init() {
      super.init();
      this.current = pendingId;
      if (!EffectEditMode.isActive() || !this.current.equals(EffectEditMode.effectId())) {
         EffectEditMode.enter(this.current);
      }
   }

   private EffectOffsets.Entry entry(String id) {
      for (EffectOffsets.Entry entry : EffectOffsets.EFFECTS) {
         if (entry.id().equals(id)) {
            return entry;
         }
      }

      return EffectOffsets.EFFECTS.isEmpty() ? null : EffectOffsets.EFFECTS.get(0);
   }

   private String name(String id) {
      EffectOffsets.Entry entry = this.entry(id);
      return entry == null ? id : PanelText.t(entry.zh(), entry.en());
   }

   private List<Integer> components(String id) {
      List<Integer> components = new ArrayList<>(6);
      components.add(0);
      components.add(1);
      components.add(2);
      if (EffectOffsets.scalable(id)) {
         components.add(3);
      }

      if (EffectOffsets.lengthAdjustable(id)) {
         components.add(4);
      }

      if (EffectOffsets.spacingAdjustable(id)) {
         components.add(5);
      }

      return components;
   }

   private static String componentLabel(int component) {
      return switch (component) {
         case 0 -> PanelText.t("左右", "LEFT / RIGHT");
         case 1 -> PanelText.t("前后", "FRONT / BACK");
         case 2 -> PanelText.t("上下", "UP / DOWN");
         case 3 -> PanelText.t("大小", "SIZE");
         case 4 -> PanelText.t("长度", "LENGTH");
         default -> PanelText.t("间距", "SPACING");
      };
   }

   private static boolean vanilla() {
      return UiSkin.vanilla();
   }

   private void layout() {
      this.buttons.clear();
      this.sliders.clear();
      this.effectButtons.clear();
      float cardW = 306.0F;
      float cardX = this.width - cardW - 8.0F;
      float cardY = 10.0F;
      float bw = (cardW - 22.0F) * 0.5F;

      for (int i = 0; i < EffectOffsets.EFFECTS.size(); i++) {
         EffectOffsets.Entry entry = EffectOffsets.EFFECTS.get(i);
         float x = cardX + 8.0F + i % 2 * (bw + 6.0F);
         float y = cardY + 54.0F + i / 2 * 21.0F;
         this.effectButtons.add(new EffectEditScreen.EffectBtn(entry.id(), this.name(entry.id()), x, y, bw, 18.0F));
      }

      List<Integer> components = this.components(this.current);
      float rowY = cardY + 54.0F + (EffectOffsets.EFFECTS.size() + 1) / 2 * 21.0F + 8.0F;

      for (int component : components) {
         float min = (float)EffectOffsets.componentMin(this.current, component);
         float max = (float)EffectOffsets.componentMax(this.current, component);
         float trackLeft = cardX + 96.0F;
         float trackW = cardW - 96.0F - 54.0F;
         this.sliders
            .add(
               new EffectEditScreen.Slider(
                  trackLeft - 4.0F, rowY - 2.0F, trackW + 8.0F, 16.0F, component, (double)min, (double)Math.max(1.0E-4F, max - min), trackLeft, trackW
               )
            );
         rowY += 19.0F;
      }

      this.buttons.add(new EffectEditScreen.Btn(cardX + 8.0F, rowY + 6.0F, 100.0F, 18.0F, PanelText.t("重置此特效", "RESET EFFECT"), this::resetEffect));
      this.buttons.add(new EffectEditScreen.Btn(cardX + 116.0F, rowY + 6.0F, 100.0F, 18.0F, PanelText.t("退出编辑", "EXIT EDIT"), this::exitEditing));
   }

   private void select(String id) {
      this.current = id;
      EffectEditMode.setEffect(id);
      this.layout();
      PanelSounds.click();
   }

   private void resetEffect() {
      for (int component = 0; component <= 5; component++) {
         EffectOffsets.setComponent(this.current, component, EffectOffsets.componentDefault(this.current, component));
      }

      EffectOffsets.flush();
      PanelSounds.ok();
   }

   private void exitEditing() {
      EffectEditMode.exit();
      Minecraft.getInstance().setScreen(null);
   }

   private float textWidth(String text, float size) {
      return vanilla() ? this.font.width(text) * size / 8.0F : MsdfFont.width(text, size);
   }

   private void drawText(GuiGraphics graphics, String text, float x, float baseline, float size, int color) {
      if (text != null && !text.isEmpty()) {
         if (vanilla()) {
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

   private static void outline(GuiGraphics graphics, float x, float y, float w, float h, int color) {
      graphics.fill((int)x, (int)y, (int)(x + w), (int)y + 1, color);
      graphics.fill((int)x, (int)(y + h) - 1, (int)(x + w), (int)(y + h), color);
      graphics.fill((int)x, (int)y, (int)x + 1, (int)(y + h), color);
      graphics.fill((int)(x + w) - 1, (int)y, (int)(x + w), (int)(y + h), color);
   }

   private int titleColor() {
      return vanilla() ? -1513240 : -1379073;
   }

   private int subColor() {
      return vanilla() ? -5197648 : -7358768;
   }

   private int accentColor() {
      return vanilla() ? 0xFF000000 | UiSkin.mainRgb() & 16777215 : -13058568;
   }

   private int buttonTextColor() {
      return vanilla() ? -1 : -8530948;
   }

   private static void vanillaButton(GuiGraphics graphics, float x, float y, float w, float h, boolean hover, boolean active) {
      int fill = active ? -7631989 : (hover ? -6250336 : -9539986);
      graphics.fill((int)x, (int)y, (int)(x + w), (int)(y + h), fill);
      int light = !hover && !active ? -4144960 : -1;
      graphics.fill((int)x, (int)y, (int)(x + w), (int)y + 1, light);
      graphics.fill((int)x, (int)y, (int)x + 1, (int)(y + h), light);
      graphics.fill((int)x, (int)(y + h) - 1, (int)(x + w), (int)(y + h), -11908534);
      graphics.fill((int)(x + w) - 1, (int)y, (int)(x + w), (int)(y + h), -11908534);
      outline(graphics, x, y, w, h, -16777216);
      if (active) {
         outline(graphics, x, y, w, h, -1);
      }
   }

   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      this.layout();
      boolean vanilla = vanilla();
      float cardW = 306.0F;
      float cardX = this.width - cardW - 8.0F;
      float cardY = 10.0F;
      float cardH = this.height - 20.0F;
      if (vanilla) {
         graphics.fill((int)cardX, (int)cardY, (int)(cardX + cardW), (int)(cardY + cardH), -535818224);
         outline(graphics, cardX, cardY, cardW, cardH, -16777216);
      } else {
         graphics.fill((int)cardX, (int)cardY, (int)(cardX + cardW), (int)(cardY + cardH), -435481054);
         graphics.fill((int)cardX, (int)cardY, (int)cardX + 1, (int)(cardY + cardH), 2000207352);
      }

      this.drawText(graphics, PanelText.t("编辑特效", "EDIT EFFECT"), cardX + 10.0F, cardY + 20.0F, 7.2F, this.titleColor());
      this.drawText(
         graphics,
         PanelText.t("左侧拖动转视角 · 加力尾焰/喷气背包真实渲染，其余显示定位框", "DRAG LEFT TO ORBIT · PLUME LIVE, OTHERS MARKED"),
         cardX + 10.0F,
         cardY + 34.0F,
         4.6F,
         this.subColor()
      );

      for (EffectEditScreen.EffectBtn btn : this.effectButtons) {
         boolean hot = btn.id().equals(this.current);
         boolean hover = inside(mouseX, mouseY, btn.x(), btn.y(), btn.w(), btn.h());
         if (vanilla) {
            vanillaButton(graphics, btn.x(), btn.y(), btn.w(), btn.h(), hover, hot);
            this.drawText(graphics, btn.label(), btn.x() + 7.0F, btn.y() + 12.5F, 5.6F, -1);
         } else {
            graphics.fill(
               (int)btn.x(), (int)btn.y(), (int)(btn.x() + btn.w()), (int)(btn.y() + btn.h()), hot ? -14861481 : (hover ? -15192001 : -15588561)
            );
            if (hot) {
               graphics.fill((int)btn.x(), (int)btn.y(), (int)btn.x() + 2, (int)(btn.y() + btn.h()), -13058568);
            }

            MsdfFont.draw(graphics, btn.label(), btn.x() + 7.0F, btn.y() + 12.5F, 5.6F, hot ? -8530948 : -4599068);
         }
      }

      for (EffectEditScreen.Slider slider : this.sliders) {
         double value = EffectOffsets.component(this.current, slider.component());
         double ratio = Math.max(0.0, Math.min(1.0, (value - slider.min()) / slider.span()));
         float trackY = slider.y() + 7.0F;
         float knobX = slider.trackLeft() + slider.trackW() * (float)ratio;
         if (vanilla) {
            this.drawText(graphics, componentLabel(slider.component()), cardX + 10.0F, slider.y() + 12.0F, 5.6F, -3881788);
            graphics.fill((int)slider.trackLeft() - 1, (int)trackY - 1, (int)(slider.trackLeft() + slider.trackW()) + 1, (int)trackY + 3, -16777216);
            graphics.fill((int)slider.trackLeft(), (int)trackY, (int)(slider.trackLeft() + slider.trackW()), (int)trackY + 2, -12961222);
            int fillColor = this.accentColor();
            graphics.fill((int)slider.trackLeft(), (int)trackY, (int)knobX, (int)trackY + 2, fillColor);
            graphics.fill((int)slider.trackLeft(), (int)trackY, (int)knobX, (int)trackY + 1, 1442840575);
            graphics.fill((int)knobX - 4, (int)trackY - 3, (int)knobX + 4, (int)trackY + 5, -3750202);
            graphics.fill((int)knobX - 4, (int)trackY - 3, (int)knobX + 4, (int)trackY - 2, -1);
            graphics.fill((int)knobX - 4, (int)trackY + 4, (int)knobX + 4, (int)trackY + 5, -11908534);
            outline(graphics, knobX - 4.0F, trackY - 3.0F, 8.0F, 8.0F, -16777216);
         } else {
            MsdfFont.draw(graphics, componentLabel(slider.component()), cardX + 10.0F, slider.y() + 12.0F, 5.6F, -3876632);
            graphics.fill((int)slider.trackLeft(), (int)trackY, (int)(slider.trackLeft() + slider.trackW()), (int)trackY + 2, -14138537);
            graphics.fill((int)slider.trackLeft(), (int)trackY, (int)knobX, (int)trackY + 2, -13058568);
            graphics.fill((int)knobX - 4, (int)trackY - 3, (int)knobX + 4, (int)trackY + 5, -1);
         }

         String text = slider.component() <= 2 ? String.format("%+.2f", value) : String.format("%.2f", value);
         this.drawText(graphics, text, cardX + cardW - 8.0F - this.textWidth(text, 5.6F), slider.y() + 12.0F, 5.6F, this.titleColor());
      }

      for (EffectEditScreen.Btn btnx : this.buttons) {
         boolean hover = inside(mouseX, mouseY, btnx.x(), btnx.y(), btnx.w(), btnx.h());
         if (vanilla) {
            vanillaButton(graphics, btnx.x(), btnx.y(), btnx.w(), btnx.h(), hover, false);
            float labelWidth = this.textWidth(btnx.label(), 6.0F);
            this.drawText(graphics, btnx.label(), btnx.x() + btnx.w() / 2.0F - labelWidth / 2.0F, btnx.y() + btnx.h() / 2.0F + 5.0F, 6.0F, -1);
         } else {
            graphics.fill((int)btnx.x(), (int)btnx.y(), (int)(btnx.x() + btnx.w()), (int)(btnx.y() + btnx.h()), hover ? -14861481 : -15588561);
            graphics.fill((int)btnx.x(), (int)btnx.y(), (int)(btnx.x() + btnx.w()), (int)btnx.y() + 1, -12620660);
            MsdfFont.draw(graphics, btnx.label(), btnx.x() + 7.0F, btnx.y() + 12.5F, 5.4F, this.buttonTextColor());
         }
      }

      this.drawText(graphics, PanelText.t("ESC 退出 · 拖动滑杆实时生效", "ESC EXIT · DRAG TO TUNE"), cardX + 10.0F, cardY + cardH - 10.0F, 4.6F, this.subColor());
   }

   private static boolean inside(double mouseX, double mouseY, float x, float y, float w, float h) {
      return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
   }

   private boolean buttonClicked(double mouseX, double mouseY) {
      for (EffectEditScreen.Btn btn : this.buttons) {
         if (inside(mouseX, mouseY, btn.x(), btn.y(), btn.w(), btn.h())) {
            btn.action().run();
            return true;
         }
      }

      for (EffectEditScreen.EffectBtn btnx : this.effectButtons) {
         if (inside(mouseX, mouseY, btnx.x(), btnx.y(), btnx.w(), btnx.h())) {
            this.select(btnx.id());
            return true;
         }
      }

      for (int i = 0; i < this.sliders.size(); i++) {
         EffectEditScreen.Slider slider = this.sliders.get(i);
         if (inside(mouseX, mouseY, slider.x(), slider.y(), slider.w(), slider.h())) {
            this.draggingComponent = i;
            this.dragLastX = mouseX;
            return true;
         }
      }

      return false;
   }

   private void dragTo(double mouseX) {
      if (this.draggingComponent >= 0 && this.draggingComponent < this.sliders.size()) {
         EffectEditScreen.Slider slider = this.sliders.get(this.draggingComponent);
         double delta = (mouseX - this.dragLastX) / Math.max(1.0F, slider.trackW()) * slider.span() * 0.25;
         this.dragLastX = mouseX;
         if (delta != 0.0) {
            EffectOffsets.setComponent(this.current, slider.component(), EffectOffsets.component(this.current, slider.component()) + delta);
         }
      }
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (button == 0 && this.buttonClicked(mouseX, mouseY)) {
         return true;
      } else if (button == 0) {
         this.orbiting = true;
         this.orbitLastX = mouseX;
         this.orbitLastY = mouseY;
         return true;
      } else {
         return super.mouseClicked(mouseX, mouseY, button);
      }
   }

   public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
      if (this.draggingComponent >= 0) {
         this.dragTo(mouseX);
         return true;
      } else if (this.orbiting) {
         CameraController.nudgeEditOrbit((float)(mouseX - this.orbitLastX) * 0.45F, (float)(mouseY - this.orbitLastY) * 0.45F);
         this.orbitLastX = mouseX;
         this.orbitLastY = mouseY;
         return true;
      } else {
         return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
      }
   }

   public boolean mouseReleased(double mouseX, double mouseY, int button) {
      if (this.draggingComponent >= 0) {
         this.draggingComponent = -1;
         EffectOffsets.flush();
         return true;
      } else if (this.orbiting) {
         this.orbiting = false;
         return true;
      } else {
         return super.mouseReleased(mouseX, mouseY, button);
      }
   }

   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      if (keyCode == 256) {
         this.exitEditing();
         return true;
      } else {
         return super.keyPressed(keyCode, scanCode, modifiers);
      }
   }

   public void onClose() {
      this.exitEditing();
   }

   private record Btn(float x, float y, float w, float h, String label, Runnable action) {
   }

   private record EffectBtn(String id, String label, float x, float y, float w, float h) {
   }

   private record Slider(float x, float y, float w, float h, int component, double min, double span, float trackLeft, float trackW) {
   }
}
