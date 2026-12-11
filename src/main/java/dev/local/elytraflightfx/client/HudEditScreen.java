package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

public class HudEditScreen extends Screen {
   public static final KeyMapping HUD_EDIT_KEY = new KeyMapping("key.projectmach.hud_edit", Type.KEYSYM, 296, "key.categories.projectmach");
   private static HudLayout.Element dragging;
   private static double lastMouseX;
   private static double lastMouseY;
   private static HudLayout.Element hovered;

   public HudEditScreen() {
      super(Component.literal("HUD Layout"));
   }

   public static void registerKey(RegisterKeyMappingsEvent event) {
      event.register(HUD_EDIT_KEY);
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null) {
            HudLayout.ensureLoaded(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
            HudLayout.reloadIfChanged();
            if (mc.screen == null) {
               if (ClientKeys.pressed(HUD_EDIT_KEY) && CoreGate.allowPanel()) {
                  mc.setScreen(new HudEditScreen());
                  HudLayout.save();
               }
            }
         }
      }
   }

   public boolean isPauseScreen() {
      return true;
   }

   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      int w = this.width;
      int h = this.height;
      HudLayout.ensureLoaded(w, h);
      hovered = elementAt(mouseX, mouseY);
      g.fill(0, 0, w, h, 805306368);

      for (HudLayout.Element element : HudLayout.Element.values()) {
         float[] b = HudLayout.bounds(element, w, h);
         boolean visible = HudLayout.visible(element);
         boolean hover = element == hovered || element == dragging;
         int colour = hover ? -13058568 : (visible ? -1722122328 : 1728009557);
         g.renderOutline((int)b[0], (int)b[1], (int)(b[2] - b[0]), (int)(b[3] - b[1]), colour);
         String label = name(element) + "  x" + String.format("%.2f", HudLayout.scale(element));
         g.drawString(this.font, label, (int)b[0], (int)b[1] - 10, visible ? -3151617 : -26215, true);
      }

      int boxW = 360;
      int boxH = 54;
      int x = (w - boxW) / 2;
      int y = h - 70;
      g.fill(x, y, x + boxW, y + boxH, -1341451744);
      g.renderOutline(x, y, boxW, boxH, -13058568);
      g.drawString(this.font, "拖动 = 移动   滚轮 = 缩放   右键 = 显示/隐藏", x + 10, y + 10, -1510657, true);
      g.drawString(this.font, "R = 重置   ESC = 保存并关闭", x + 10, y + 28, -6506280, true);
      super.render(g, mouseX, mouseY, partialTick);
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      HudLayout.Element element = elementAt(mouseX, mouseY);
      if (element == null) {
         return super.mouseClicked(mouseX, mouseY, button);
      } else if (button == 1) {
         HudLayout.setVisible(element, !HudLayout.visible(element));
         return true;
      } else if (button == 0) {
         dragging = element;
         lastMouseX = mouseX;
         lastMouseY = mouseY;
         return true;
      } else {
         return super.mouseClicked(mouseX, mouseY, button);
      }
   }

   public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
      if (dragging != null) {
         float[] centre = HudLayout.centre(dragging, this.width, this.height);
         HudLayout.setCentre(dragging, (float)(centre[0] + mouseX - lastMouseX), (float)(centre[1] + mouseY - lastMouseY), this.width, this.height);
         lastMouseX = mouseX;
         lastMouseY = mouseY;
         return true;
      } else {
         return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
      }
   }

   public boolean mouseReleased(double mouseX, double mouseY, int button) {
      if (dragging != null) {
         dragging = null;
         return true;
      } else {
         return super.mouseReleased(mouseX, mouseY, button);
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double delta) {
      HudLayout.Element element = elementAt(mouseX, mouseY);
      if (element != null) {
         HudLayout.setScale(element, HudLayout.scale(element) + (float)delta * 0.05F);
         return true;
      } else {
         return super.mouseScrolled(mouseX, mouseY, horizontal, delta);
      }
   }

   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      if (keyCode == 82) {
         HudLayout.resetAll(this.width, this.height);
         return true;
      } else if (keyCode == 256) {
         HudLayout.save();
         this.minecraft.setScreen(null);
         return true;
      } else {
         return super.keyPressed(keyCode, scanCode, modifiers);
      }
   }

   public void onClose() {
      HudLayout.save();
      super.onClose();
   }

   private static HudLayout.Element elementAt(double mouseX, double mouseY) {
      Minecraft mc = Minecraft.getInstance();
      int w = mc.getWindow().getGuiScaledWidth();
      int h = mc.getWindow().getGuiScaledHeight();

      for (HudLayout.Element element : HudLayout.Element.values()) {
         float[] b = HudLayout.bounds(element, w, h);
         if (mouseX >= b[0] && mouseX <= b[2] && mouseY >= b[1] && mouseY <= b[3]) {
            return element;
         }
      }

      return null;
   }

   private static String name(HudLayout.Element element) {
      return switch (element) {
         case SPEED -> "速度";
         case ALTITUDE -> "高度";
         case CHUNK -> "区块状态";
         case CHARGE -> "蓄力 / 过热";
         case STICK -> "杆量";
      };
   }
}
