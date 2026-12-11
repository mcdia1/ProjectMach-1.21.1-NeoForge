package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class EffectWheelScreen extends Screen {
   private static final float RADIUS = 112.0F;
   private static final float DISC = 152.0F;
   private static final float LABEL_HIT = 34.0F;
   private final long openedAt = System.currentTimeMillis();

   public EffectWheelScreen() {
      super(Component.literal("Effect offsets"));
   }

   public boolean isPauseScreen() {
      return false;
   }

   protected void init() {
      super.init();
      syncLanguage();
      PanelSounds.open();
   }

   public void onClose() {
      PanelSounds.close();
      Minecraft.getInstance().setScreen(null);
   }

   private static void syncLanguage() {
      if (FxConfig.SPEC.isLoaded()) {
         PanelText.chinese = !(Boolean)FxConfig.HUD_ENGLISH.get();
      }
   }

   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      syncLanguage();
      PanelDraw.begin(graphics, this.width, this.height, mouseX, mouseY, this.openedAt);

      try {
         float time = PanelDraw.animSeconds();
         float fade = Math.min(1.0F, time / 0.1F);
         graphics.fill(0, 0, this.width, this.height, PanelDraw.withAlpha(1711408651, fade));
         float cx = 360.0F;
         float cy = 196.5F;
         PanelRing.disc(
            graphics,
            PanelDraw.sx(cx),
            PanelDraw.sy(cy),
            PanelDraw.sl(152.0F),
            PanelDraw.tint(-1726996948),
            PanelDraw.tint(-1726733775),
            PanelDraw.tint(-867263528),
            PanelDraw.sl(1.2F)
         );
         PanelRing.ticks(graphics, PanelDraw.sx(cx), PanelDraw.sy(cy), PanelDraw.sl(132.0F), PanelDraw.sl(2.0F), 72, 0.6F, PanelDraw.tint(-1434466049));
         List<EffectOffsets.Entry> effects = EffectOffsets.EFFECTS;
         int count = effects.size();
         float mx = PanelDraw.mouseX();
         float my = PanelDraw.mouseY();
         int hovered = -1;

         for (int i = 0; i < count; i++) {
            double angle = (-Math.PI / 2) + (Math.PI * 2) * i / count;
            float x = cx + (float)Math.cos(angle) * 112.0F;
            float y = cy + (float)Math.sin(angle) * 112.0F;
            double dx = mx - x;
            double dy = my - y;
            boolean hover = dx * dx + dy * dy <= 1156.0;
            if (hover) {
               hovered = i;
            }

            EffectOffsets.Entry effect = effects.get(i);
            int colour = -1379073;
            if (hover) {
               colour = -7347201;
               PanelDraw.box(x - 47.0F, y - 13.0F, 94.0F, 20.0F, 4.0F, PanelDraw.tint(1429962160), PanelDraw.tint(-862985217), 1.0F);
            }

            if (effect.id().equals(EffectOffsets.currentId())) {
               colour = -11143;
            }

            PanelDraw.textCenter(name(effect), x, y + 4.0F, 9.5F, colour, 0.02F);
         }

         String current = EffectOffsets.currentId();
         PanelDraw.textCenter(name(entries().get(indexOf(current))), cx, cy - 8.0F, 12.0F, -7347201, 0.02F);
         PanelDraw.textCenter(EffectOffsets.lines(current).get(0), cx, cy + 10.0F, 8.5F, -4204312, 0.02F);
         PanelDraw.textCenter(PanelText.chinese ? "特效位置" : "Effect placement", cx, cy - 152.0F - 18.0F, 12.0F, -1379073, 0.02F);
         String hint = hovered >= 0 ? (PanelText.chinese ? "点击选择" : "Click to select") : (PanelText.chinese ? "选择要调整的特效" : "Pick the effect to adjust");
         PanelDraw.textCenter(hint, cx, cy + 152.0F + 22.0F, 8.0F, -4204312, 0.02F);
         PanelDraw.textCenter(
            PanelText.chinese
               ? "Y / Esc 关闭 · 方向键 X/Z · PgUp/PgDn Y · , / . 大小 · [ / ] 长度 · Delete 归零 · Enter 保存"
               : "Y / Esc close · Arrows X/Z · PgUp/PgDn Y · , / . size · [ / ] length · Delete reset · Enter save",
            cx,
            cy + 152.0F + 38.0F,
            7.5F,
            -7362888,
            0.02F
         );
      } finally {
         PanelDraw.end();
      }
   }

   private static List<EffectOffsets.Entry> entries() {
      return EffectOffsets.EFFECTS;
   }

   private static int indexOf(String id) {
      List<EffectOffsets.Entry> effects = entries();

      for (int i = 0; i < effects.size(); i++) {
         if (effects.get(i).id().equals(id)) {
            return i;
         }
      }

      return 0;
   }

   private static String name(EffectOffsets.Entry effect) {
      return PanelText.chinese ? effect.zh() : effect.en();
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      float cx = 360.0F;
      float cy = 196.5F;
      float mx = PanelDraw.logicalX(mouseX);
      float my = PanelDraw.logicalY(mouseY);
      List<EffectOffsets.Entry> effects = entries();
      int count = effects.size();

      for (int i = 0; i < count; i++) {
         double angle = (-Math.PI / 2) + (Math.PI * 2) * i / count;
         double x = cx + Math.cos(angle) * 112.0;
         double y = cy + Math.sin(angle) * 112.0;
         double dx = mx - x;
         double dy = my - y;
         if (dx * dx + dy * dy <= 1156.0) {
            EffectOffsets.select(effects.get(i).id());
            PanelSounds.open();
            this.onClose();
            return true;
         }
      }

      return super.mouseClicked(mouseX, mouseY, button);
   }

   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      if (keyCode >= 49 && keyCode < 49 + entries().size()) {
         EffectOffsets.select(entries().get(keyCode - 49).id());
         PanelSounds.open();
         this.onClose();
         return true;
      } else if (keyCode == 268) {
         this.onClose();
         return true;
      } else {
         return super.keyPressed(keyCode, scanCode, modifiers);
      }
   }
}
