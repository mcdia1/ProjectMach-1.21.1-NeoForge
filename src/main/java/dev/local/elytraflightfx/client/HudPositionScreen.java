package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

final class HudPositionScreen extends Screen {
   private double offsetX;
   private double offsetY;
   private double dragOriginX;
   private double dragOriginY;
   private boolean dragging;
   private boolean saveFailed;

   HudPositionScreen() {
      super(Component.translatable("key.projectmach.hud_edit"));
      offsetX = currentX();
      offsetY = currentY();
   }

   static double currentX() {
      if (Minecraft.getInstance().screen instanceof HudPositionScreen editor) {
         return editor.offsetX;
      }
      return FxConfig.SPEC.isLoaded() ? FxConfig.HUD_OFFSET_X.get() : 0.0;
   }

   static double currentY() {
      if (Minecraft.getInstance().screen instanceof HudPositionScreen editor) {
         return editor.offsetY;
      }
      return FxConfig.SPEC.isLoaded() ? FxConfig.HUD_OFFSET_Y.get() : 0.0;
   }

   private static String label(String chinese, String english) {
      return FxConfig.SPEC.isLoaded() && FxConfig.HUD_ENGLISH.get() ? english : chinese;
   }

   @Override
   protected void init() {
      dragging = false;
      moveTo(offsetX, offsetY);
      int w = Math.min(78, (width - 20) / 3);
      int left = (width - 3 * w - 8) / 2;
      addRenderableWidget(Button.builder(Component.literal(label("重置", "Reset")), b -> moveTo(0, 0))
         .bounds(left, 21, w, 18).build());
      addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> minecraft.setScreen(null))
         .bounds(left + w + 4, 21, w, 18).build());
      addRenderableWidget(Button.builder(Component.literal(label("保存", "Save")), b -> onClose())
         .bounds(left + 2 * (w + 4), 21, w, 18).build());
   }

   private void moveTo(double x, double y) {
      // Keep the instrument cluster inside the 854 x 480 design area, including the WARP readout.
      offsetX = Mth.clamp(x, -230.0, 230.0);
      offsetY = Mth.clamp(y, -264.0, 44.0);
   }

   @Override
   public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      // Keep the live HUD visible behind the controls.
      graphics.fill(0, 0, width, 43, 0xB010192A);
      String hint = label("拖动或用方向键移动  ·  Esc 保存", "Drag or use arrows  ·  Esc saves");
      String position = "   X " + Math.round(offsetX) + "   Y " + Math.round(offsetY);
      if (saveFailed) {
         hint = label("保存失败，请重试或取消", "Save failed. Retry or cancel.");
      }
      graphics.drawCenteredString(font, font.width(hint + position) <= width - 8 ? hint + position : hint,
         width / 2, 7, saveFailed ? 0xFFFF9999 : 0xFFFFFFFF);
   }

   @Override
   public boolean mouseClicked(double x, double y, int button) {
      if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || y < 43) {
         return super.mouseClicked(x, y, button);
      }
      double scale = UiScale.hud(width, height);
      dragOriginX = offsetX - x / scale;
      dragOriginY = offsetY - y / scale;
      dragging = true;
      return true;
   }

   @Override
   public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
      if (!dragging || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
         return super.mouseDragged(x, y, button, dx, dy);
      }
      double scale = UiScale.hud(width, height);
      moveTo(dragOriginX + x / scale, dragOriginY + y / scale);
      return true;
   }

   @Override
   public boolean mouseReleased(double x, double y, int button) {
      if (dragging && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
         dragging = false;
         return true;
      }
      return super.mouseReleased(x, y, button);
   }

   @Override
   public boolean keyPressed(int key, int scanCode, int modifiers) {
      switch (key) {
         case GLFW.GLFW_KEY_LEFT -> moveTo(offsetX - 1, offsetY);
         case GLFW.GLFW_KEY_RIGHT -> moveTo(offsetX + 1, offsetY);
         case GLFW.GLFW_KEY_UP -> moveTo(offsetX, offsetY - 1);
         case GLFW.GLFW_KEY_DOWN -> moveTo(offsetX, offsetY + 1);
         case GLFW.GLFW_KEY_R -> moveTo(0, 0);
         case GLFW.GLFW_KEY_ESCAPE -> onClose();
         default -> { return super.keyPressed(key, scanCode, modifiers); }
      }
      return true;
   }

   @Override
   public void onClose() {
      if (!FxConfig.SPEC.isLoaded()) {
         saveFailed = true;
         return;
      }
      double previousX = FxConfig.HUD_OFFSET_X.get();
      double previousY = FxConfig.HUD_OFFSET_Y.get();
      if (FxConfig.setValue(FxConfig.HUD_OFFSET_X, offsetX)
         && FxConfig.setValue(FxConfig.HUD_OFFSET_Y, offsetY) && FxConfig.saveClient()) {
         minecraft.setScreen(null);
      } else {
         FxConfig.setValue(FxConfig.HUD_OFFSET_X, previousX);
         FxConfig.setValue(FxConfig.HUD_OFFSET_Y, previousY);
         saveFailed = true;
      }
   }
}
