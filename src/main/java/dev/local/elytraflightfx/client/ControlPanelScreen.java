package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.FxPrefs;
import dev.local.elytraflightfx.survival.ClientFeedback;
import dev.local.elytraflightfx.survival.MachCosts;
import dev.local.elytraflightfx.survival.SurvivalClientState;
import dev.local.elytraflightfx.survival.SurvivalFeedback;
import dev.local.elytraflightfx.survival.SurvivalNetwork;
import dev.local.elytraflightfx.survival.SurvivalRules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

public final class ControlPanelScreen extends Screen {
   private static final float HEAD_H = 46.0F;
   private static final float PAGES_TOP = 46.0F;
   private static final float PAGES_H = 322.0F;
   private static final float FOOT_TOP = 368.0F;
   private static final float CONTENT_X = 14.0F;
   private static final float CONTENT_TOP = 57.0F;
   private static final float COL_UP_X = 14.0F;
   private static final float COL_UP_W = 202.0F;
   private static final float COL_CORE_X = 228.0F;
   private static final float COL_CORE_W = 214.0F;
   private static final float COL_SYS_X = 454.0F;
   private static final float COL_SYS_W = 252.0F;
   private static final float LADDER_ROW = 29.0F;
   private static final float PAGES = 4.0F;
   private final List<PanelHit> hits = new ArrayList<>();
   private int page = 1;
   private static final int LAST_PAGE = 4;
   private final long openedAt = System.currentTimeMillis();
   private int lastHovered = -1;
   private static String localHintText = "";
   private static long localHintExpires;
   private SurvivalFeedback lastFeedback;
   private static String version = "";
   private static boolean open;

   public ControlPanelScreen() {
      super(Component.literal("Project MACH Control Panel"));
   }

   public static boolean isOpen() {
      return open;
   }

   public boolean isPauseScreen() {
      return false;
   }

   protected void init() {
      super.init();
      open = true;
      ControlPanelPageTwo.resetEditorState();
      if (FxConfig.SPEC.isLoaded()) {
         PanelText.chinese = !(Boolean)FxConfig.HUD_ENGLISH.get();
      }

      PanelSounds.open();
   }

   public void removed() {
      open = false;
      super.removed();
   }

   public void onClose() {
      open = false;
      PanelSounds.close();
      super.onClose();
   }

   private static String version() {
      if (version.isEmpty()) {
         version = ModList.get().getModContainerById("projectmach").map(container -> container.getModInfo().getVersion().toString()).orElse("");
      }

      return version;
   }

   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      PanelDraw.begin(graphics, this.width, this.height, mouseX, mouseY, this.openedAt);

      try {
         this.hits.clear();
         float time = PanelDraw.animSeconds();
         int scrim = PanelDraw.vanilla() ? -1072689136 : 1510082059;
         float scrimFade = PanelDraw.vanilla() ? Math.min(1.0F, time / 0.05F) : Math.min(1.0F, time / 0.1F);
         graphics.fill(0, 0, this.width, this.height, PanelDraw.withAlpha(scrim, scrimFade));
         PanelDraw.pushPanel(PanelDraw.block(0.0F, 0.18F));
         PanelDraw.panelShadow();
         PanelDraw.gradientV(0.0F, 0.0F, 720.0F, 393.0F, PanelDraw.PAPER, PanelDraw.PAPER_BOTTOM);
         PanelDraw.watermark();
         this.panelBorder();
         if (PanelDraw.pushBlock(PanelDraw.block(0.05F, 0.16F), 8.0F)) {
            this.header();
            PanelDraw.popBlock();
         }

         if (this.page == 1) {
            this.pageOne(graphics);
         } else if (this.page == 2) {
            ControlPanelPageTwo.render(graphics, this.hits);
         } else if (this.page == 3) {
            ControlPanelPageThree.render(graphics, this.hits);
         } else if (this.page == 4) {
            ControlPanelPageFour.render(graphics);
         }

         if (PanelDraw.pushBlock(PanelDraw.block(0.26F, 0.16F), 6.0F)) {
            this.footer();
            PanelDraw.popBlock();
         }

         this.updateHoverSound();
         this.updateFeedbackSound();
         PanelDraw.popPanel();
      } finally {
         PanelDraw.end();
      }
   }

   private void changePage(int next) {
      if (next >= 1 && next <= 4 && next != this.page) {
         this.page = next;
         this.hits.clear();
         this.lastHovered = -1;
         PanelDraw.resetPageAnim();
         PanelSounds.switchValue();
      }
   }

   static void showHint(String text) {
      localHintText = text == null ? "" : text;
      localHintExpires = System.currentTimeMillis() + 3000L;
   }

   private static String activeHint() {
      return System.currentTimeMillis() < localHintExpires ? localHintText : "";
   }

   private void updateHoverSound() {
      if (!(PanelDraw.animSeconds() < 0.45F)) {
         float logicalX = PanelDraw.mouseX();
         float logicalY = PanelDraw.mouseY();
         int hovered = -1;

         for (int i = 0; i < this.hits.size(); i++) {
            PanelHit hit = this.hits.get(i);
            if (hit.contains(logicalX, logicalY)) {
               hovered = i;
               break;
            }
         }

         if (hovered != this.lastHovered) {
            this.lastHovered = hovered;
            if (hovered >= 0) {
               PanelSounds.hover();
            }
         }
      }
   }

   private void updateFeedbackSound() {
      SurvivalFeedback feedback = ClientFeedback.get();
      if (feedback != this.lastFeedback) {
         this.lastFeedback = feedback;
         if (feedback != null) {
            if (feedback.success()) {
               PanelSounds.ok();
            } else {
               PanelSounds.deny();
            }
         }
      }
   }

   private void panelBorder() {
      if (PanelDraw.vanilla()) {
         float t = 1.0F;
         PanelDraw.hline(0.0F, 0.0F, 720.0F, -6645094);
         PanelDraw.vline(0.0F, 0.0F, 393.0F, -6645094);
         PanelDraw.hline(0.0F, 393.0F - t, 720.0F, -12961222);
         PanelDraw.vline(720.0F - t, 0.0F, 393.0F, -12961222);
         PanelDraw.stroke(0.0F, 0.0F, 720.0F, 393.0F, -16777216);
      } else {
         PanelDraw.stroke(0.0F, 0.0F, 720.0F, 393.0F, PanelDraw.LINE_BLUE);
         PanelDraw.fill(0.0F, 0.0F, 15.0F, 2.0F, PanelDraw.BLUE);
         PanelDraw.fill(0.0F, 0.0F, 2.0F, 15.0F, PanelDraw.BLUE);
         PanelDraw.fill(705.0F, 0.0F, 15.0F, 2.0F, PanelDraw.BLUE_BRIGHT);
         PanelDraw.fill(718.0F, 0.0F, 2.0F, 15.0F, PanelDraw.BLUE_BRIGHT);
         PanelDraw.fill(0.0F, 391.0F, 15.0F, 2.0F, PanelDraw.BLUE_BRIGHT);
         PanelDraw.fill(0.0F, 378.0F, 2.0F, 15.0F, PanelDraw.BLUE_BRIGHT);
         PanelDraw.fill(705.0F, 391.0F, 15.0F, 2.0F, PanelDraw.BLUE);
         PanelDraw.fill(718.0F, 378.0F, 2.0F, 15.0F, PanelDraw.BLUE);
      }
   }

   private void header() {
      if (PanelDraw.vanilla()) {
         PanelDraw.fill(1.0F, 1.0F, 718.0F, 43.0F, -13882324);
         PanelDraw.hline(0.0F, 44.0F, 720.0F, -11908534);
         PanelDraw.hline(0.0F, 45.0F, 720.0F, -16777216);
         float titleSize = PanelText.chinese ? 12.0F : 11.0F;
         String title = PanelText.t("控制面板", "CONTROL PANEL");
         PanelDraw.text(title, 12.0F, 27.5F, titleSize, PanelDraw.INK, 0.1F);
         float chipX = 12.0F + PanelDraw.textWidth(title, titleSize, 0.1F) + 12.0F;
         this.chip(chipX, 15.5F, PanelText.mk(SurvivalClientState.displayMk()), 7.5F, PanelDraw.BLUE, PanelDraw.PALE, PanelDraw.LINE_BLUE, 0.22F);
         this.headerControls();
      } else {
         PanelDraw.gradientV(1.0F, 1.0F, 718.0F, 44.0F, -262657, -722435);
         PanelDraw.hline(0.0F, 45.0F, 720.0F, PanelDraw.LINE);
         PanelDraw.logo();
         float x = 91.3F;
         float titleSize = PanelText.chinese ? 12.0F : 11.0F;
         float titleTracking = PanelText.chinese ? 0.16F : 0.2F;
         String title = PanelText.t("控制面板", "CONTROL PANEL");
         PanelDraw.text(title, x, 27.5F, titleSize, PanelDraw.INK, titleTracking);
         float dividerX = x + PanelDraw.textWidth(title, titleSize, titleTracking) + 10.0F;
         PanelDraw.vline(dividerX, 15.0F, 16.0F, PanelDraw.LINE);
         float chipX = dividerX + 1.0F + 12.0F;
         this.chip(chipX, 15.5F, PanelText.mk(SurvivalClientState.displayMk()), 7.5F, PanelDraw.BLUE, PanelDraw.PALE, PanelDraw.LINE_BLUE, 0.22F);
         this.headerControls();
      }
   }

   private void headerControls() {
      float right = 708.0F;
      float closeSize = 20.0F;
      float buttonY = 13.0F;
      float closeX = right - closeSize;
      this.navButton(closeX, buttonY, closeSize, "X", 9.0F, true, this::onClose);
      float nextX = closeX - 8.0F - closeSize;
      this.navButton(nextX, buttonY, closeSize, ">", 9.0F, this.page < 4.0F, () -> this.changePage(this.page + 1));
      String pageNo = String.format("%02d / %02d", this.page, 4);
      float pageNoRight = nextX - 8.0F;
      PanelDraw.textRight(pageNo, pageNoRight, 27.5F, 6.5F, PanelDraw.FAINT, 0.2F);
      float pageNoLeft = pageNoRight - PanelDraw.textWidth(pageNo, 6.5F, 0.2F);
      float prevX = pageNoLeft - 8.0F - closeSize;
      this.navButton(prevX, buttonY, closeSize, "<", 9.0F, this.page > 1, () -> this.changePage(this.page - 1));
      float segRight = prevX - 8.0F;
      float segH = 20.0F;
      float zhW = PanelDraw.textWidth("中", 6.5F, 0.1F) + 14.0F;
      float enW = PanelDraw.textWidth("EN", 6.5F, 0.1F) + 14.0F;
      float segX = segRight - zhW - enW;
      PanelDraw.box(segX, buttonY, zhW + enW, segH, 0.0F, PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
      this.langCell(segX, buttonY, zhW, segH, "中", PanelText.chinese, true);
      this.langCell(segX + zhW, buttonY, enW, segH, "EN", !PanelText.chinese, false);
      String modern = PanelText.t("现代", "MACH");
      String vanilla = PanelText.t("原版", "VANILLA");
      float modernW = PanelDraw.textWidth(modern, 6.2F, 0.08F) + 12.0F;
      float vanillaW = PanelDraw.textWidth(vanilla, 6.2F, 0.08F) + 12.0F;
      float styleRight = segX - 8.0F;
      float styleX = styleRight - modernW - vanillaW;
      PanelDraw.box(styleX, buttonY, modernW + vanillaW, segH, 0.0F, PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
      this.styleCell(styleX, buttonY, modernW, segH, modern, !UiSkin.vanilla(), false);
      this.styleCell(styleX + modernW, buttonY, vanillaW, segH, vanilla, UiSkin.vanilla(), true);
      PanelDraw.textRight(PanelText.t("风格", "SKIN"), styleX - 6.0F, 27.5F, 6.2F, PanelDraw.FAINT, 0.12F);
   }

   private void navButton(float x, float y, float size, String label, float pixelSize, boolean enabled, Runnable action) {
      boolean hover = enabled && PanelDraw.inside(x, y, size, size);
      if (PanelDraw.vanilla()) {
         PanelDraw.vanillaButton(x, y, size, size, hover, enabled);
      } else {
         PanelDraw.box(
            x,
            y,
            size,
            size,
            0.0F,
            enabled ? (hover ? PanelDraw.PALE : -1) : PanelDraw.PALE2,
            enabled ? (hover ? PanelDraw.BLUE : PanelDraw.LINE_BLUE) : PanelDraw.LINE,
            1.0F
         );
      }

      PanelDraw.textCenter(
         label,
         x + size * 0.5F,
         y + size * 0.5F + pixelSize * 0.35F,
         pixelSize,
         enabled ? (PanelDraw.vanilla() ? PanelDraw.INK : PanelDraw.BLUE) : PanelDraw.FAINT,
         0.0F
      );
      if (enabled && action != null) {
         this.hits.add(new PanelHit(x, y, size, size, action));
      }
   }

   private void langCell(float x, float y, float width, float height, String label, boolean on, boolean chinese) {
      if (PanelDraw.vanilla()) {
         if (on) {
            PanelDraw.fill(x, y, width, height, PanelDraw.BLUE_STRONG);
            PanelDraw.stroke(x, y, width, height, -1);
         }

         PanelDraw.textCenter(label, x + width * 0.5F, PanelDraw.centeredBaseline(y, height, 6.5F), 6.5F, on ? -1 : PanelDraw.INK, 0.1F);
      } else {
         if (on) {
            PanelDraw.fill(x, y, width, height, PanelDraw.BLUE);
         }

         PanelDraw.textCenter(label, x + width * 0.5F, PanelDraw.centeredBaseline(y, height, 6.5F), 6.5F, on ? -1 : PanelDraw.MUTED, 0.1F);
      }

      if (!on) {
         this.hits.add(new PanelHit(x, y, width, height, () -> {
            PanelText.chinese = chinese;
            PanelSounds.switchValue();
            if (FxConfig.SPEC.isLoaded()) {
               FxConfig.setValue(FxConfig.HUD_ENGLISH, !chinese);
               FxPrefs.capture("hudEnglish");
               FxConfig.saveClient();
            }
         }));
      }
   }

   private void styleCell(float x, float y, float width, float height, String label, boolean on, boolean vanilla) {
      if (PanelDraw.vanilla()) {
         if (on) {
            PanelDraw.fill(x, y, width, height, PanelDraw.BLUE_STRONG);
            PanelDraw.stroke(x, y, width, height, -1);
         }

         PanelDraw.textCenter(label, x + width * 0.5F, PanelDraw.centeredBaseline(y, height, 6.2F), 6.2F, on ? -1 : PanelDraw.INK, 0.08F);
      } else {
         if (on) {
            PanelDraw.fill(x, y, width, height, PanelDraw.BLUE);
         }

         PanelDraw.textCenter(label, x + width * 0.5F, PanelDraw.centeredBaseline(y, height, 6.2F), 6.2F, on ? -1 : PanelDraw.MUTED, 0.08F);
      }

      if (!on) {
         this.hits.add(new PanelHit(x, y, width, height, () -> {
            PanelSounds.switchValue();
            UiSkin.set(vanilla);
            ControlPanelPageTwo.resetEditorState();
         }));
      }
   }

   private float chip(float x, float y, String label, float pixelSize, int textColor, int background, int border, float tracking) {
      float width = PanelDraw.textWidth(label, pixelSize, tracking) + 12.0F;
      float height = 15.0F;
      PanelDraw.box(x, y, width, height, 0.0F, background, border, 1.0F);
      PanelDraw.textCenter(label, x + width * 0.5F, y + height * 0.5F + pixelSize * 0.35F, pixelSize, textColor, tracking);
      return x + width;
   }

   private void footer() {
      if (PanelDraw.vanilla()) {
         PanelDraw.hline(0.0F, 367.0F, 720.0F, -11908534);
         PanelDraw.hline(0.0F, 368.0F, 720.0F, -16777216);
         PanelDraw.fill(0.0F, 369.0F, 720.0F, 23.0F, -14803426);
      } else {
         PanelDraw.hline(0.0F, 368.0F, 720.0F, PanelDraw.LINE);
         PanelDraw.fill(0.0F, 369.0F, 720.0F, 24.0F, -262657);
      }

      float baseline = 383.0F;
      SurvivalFeedback feedback = ClientFeedback.get();
      String feedbackText = PanelText.feedback(feedback);
      String hintText = activeHint();
      String line = !hintText.isEmpty() ? hintText : feedbackText;
      String hint = PanelText.t("R / ESC 关闭", "R / ESC CLOSE");
      int feedbackColor = !hintText.isEmpty() ? PanelDraw.OK : (feedback == null ? PanelDraw.FAINT : (feedback.success() ? PanelDraw.BLUE : PanelDraw.BAD));
      PanelDraw.text(line.isEmpty() ? hint : line, 12.0F, baseline, 5.8F, line.isEmpty() ? PanelDraw.FAINT : feedbackColor, 0.12F);
      String right = PanelText.t("马赫计划", "PROJECT MACH") + (version().isEmpty() ? "" : " · " + version());
      PanelDraw.textRight(right, 708.0F, baseline, 5.8F, PanelDraw.FAINT, 0.16F);
   }

   private void pageOne(GuiGraphics graphics) {
      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.09F, 0.18F), 10.0F)) {
         this.upgradeColumn();
         PanelDraw.popBlock();
      }

      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.12F, 0.18F), 10.0F)) {
         this.coreColumn(graphics);
         PanelDraw.popBlock();
      }

      this.systemsColumn();
   }

   private void sectionHeader(float x, float top, float width, String label, String right) {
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

   private void upgradeColumn() {
      int mk = SurvivalClientState.displayMk();
      float x = 14.0F;
      float width = 202.0F;
      float y = 57.0F;
      this.sectionHeader(x, y, width, PanelText.t("升级", "UPGRADE"), PanelText.mk(mk));
      y += 16.0F;
      PanelDraw.text(PanelText.t("核心等级", "CORE LEVEL"), x, y + 5.1F, 6.2F, PanelDraw.MUTED, 0.14F);
      PanelDraw.textRight(PanelText.mk(mk) + " / MK-VI", x + width, y + 6.6F, 8.0F, PanelDraw.BLUE, 0.06F);
      PanelDraw.bar(x, y + 10.0F, width, 3.0F, mk / 6.0F, PanelDraw.BAR_TRACK, PanelDraw.BLUE_BRIGHT, PanelDraw.BLUE);
      y += 20.0F;
      float ladderTop = y;
      PanelDraw.vline(x + 3.5F, y + 10.0F, 154.0F, PanelDraw.LINE_BLUE);

      for (int i = 0; i < 6; i++) {
         float rowTop = ladderTop + i * 29.0F;
         boolean unlocked = i < mk - 1;
         boolean active = i == mk - 1;
         boolean locked = !unlocked && !active;
         if (active) {
            PanelDraw.fill(x, rowTop, width, 29.0F, PanelDraw.PALE);
         }

         float bulletX = x + 0.5F;
         float bulletY = rowTop + 14.5F - 3.5F;
         if (active) {
            PanelDraw.fill(bulletX - 3.0F, bulletY - 3.0F, 13.0F, 13.0F, 776903640);
         }

         PanelDraw.fill(bulletX, bulletY, 7.0F, 7.0F, !unlocked && !active ? -1 : PanelDraw.BLUE);
         PanelDraw.stroke(bulletX, bulletY, 7.0F, 7.0F, !unlocked && !active ? PanelDraw.BLUE_BRIGHT : PanelDraw.BLUE);
         float textX = x + 13.0F;
         int nameColor = active ? PanelDraw.BLUE : PanelDraw.INK;
         int speedColor = PanelDraw.MUTED;
         int stateColor = active ? PanelDraw.BLUE : (unlocked ? PanelDraw.BLUE_BRIGHT : PanelDraw.FAINT);
         if (locked) {
            nameColor = fade(nameColor, 0.52F);
            speedColor = fade(speedColor, 0.52F);
            stateColor = fade(stateColor, 0.52F);
         }

         PanelDraw.text(PanelText.mk(i + 1) + " · " + PanelText.stage(i), textX, rowTop + 13.0F, 8.0F, nameColor, 0.12F);
         PanelDraw.text(PanelText.speed(i), textX, rowTop + 21.0F, 6.0F, speedColor, 0.04F);
         String state = active ? PanelText.t("当前", "ACTIVE") : (unlocked ? PanelText.t("已解锁", "UNLOCKED") : PanelText.t("锁定", "LOCKED"));
         float stateRight = x + width - 4.0F;
         if (i == 5) {
            stateRight -= this.warpToggle(stateRight, rowTop, mk >= 6) + 6.0F;
         }

         PanelDraw.textRight(state, stateRight, rowTop + 15.0F, 5.4F, stateColor, 0.14F);
      }

      y = ladderTop + 174.0F;
      float nextTop = y + 7.0F;
      if (mk >= 6) {
         PanelDraw.text(PanelText.t("已达最高档", "HIGHEST TIER REACHED"), x, nextTop + 5.0F, 6.2F, PanelDraw.MUTED, 0.1F);
         PanelDraw.textRight(PanelText.mk(mk), x + width, nextTop + 5.0F, 6.2F, PanelDraw.BLUE, 0.12F);
         y = nextTop + 11.0F;
      } else {
         PanelDraw.text(PanelText.t("下一解锁", "NEXT UNLOCK"), x, nextTop + 5.0F, 6.2F, PanelDraw.MUTED, 0.1F);
         PanelDraw.textRight(PanelText.mk(mk + 1) + " · " + PanelText.stage(mk), x + width, nextTop + 5.0F, 6.2F, PanelDraw.BLUE, 0.12F);
         y = nextTop + 11.0F;
         y += this.requirements(x, y, width, mk) + 6.0F;
      }

      boolean canUpgrade = SurvivalClientState.survivalActive() && !SurvivalClientState.creative() && mk < 6;
      String label = mk >= 6 ? PanelText.t("已达最高档", "HIGHEST TIER") : PanelText.t("升级核心", "UPGRADE CORE") + " → " + PanelText.mk(mk + 1);
      this.primaryButton(x, y, width, 22.0F, label, 6.8F, 0, canUpgrade);
   }

   private float warpToggle(float rightX, float rowTop, boolean unlocked) {
      float boxSize = 12.0F;
      float boxX = rightX - boxSize;
      float boxY = rowTop + 14.5F - boxSize * 0.5F;
      String label = PanelText.t("边界跃迁", "WARP");
      float labelSize = 5.4F;
      float labelWidth = PanelDraw.textWidth(label, labelSize, 0.12F);
      PanelDraw.textRight(label, boxX - 5.0F, boxY + 9.0F, labelSize, unlocked ? PanelDraw.BLUE : PanelDraw.FAINT, 0.12F);
      boolean on = FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.BORDER_DASH.get();
      PanelDraw.box(boxX, boxY, boxSize, boxSize, 2.0F, unlocked && on ? PanelDraw.BLUE : -1, unlocked ? PanelDraw.LINE_BLUE : PanelDraw.LINE, 1.0F);
      if (unlocked && on) {
         PanelDraw.fill(boxX + 3.0F, boxY + 3.0F, boxSize - 6.0F, boxSize - 6.0F, -1);
      }

      if (unlocked) {
         this.hits.add(new PanelHit(boxX - labelWidth - 10.0F, boxY - 3.0F, labelWidth + boxSize + 16.0F, boxSize + 6.0F, () -> {
            PanelSounds.switchValue();
            FxConfig.setValue(FxConfig.BORDER_DASH, !(Boolean)FxConfig.BORDER_DASH.get());
            FxConfig.saveClient();
         }));
      }

      return labelWidth + boxSize + 6.0F;
   }

   private float requirements(float x, float top, float width, int mk) {
      List<ControlPanelScreen.Seg> segments = new ArrayList<>();
      double mileage = SurvivalClientState.mileageKm();
      double requiredMileage = SurvivalRules.MK_MILEAGE_KM[Math.min(mk, 5)];
      segments.add(new ControlPanelScreen.Seg(PanelText.t("飞行里程 ", "MILEAGE "), PanelDraw.MUTED));
      segments.add(
         new ControlPanelScreen.Seg(
            PanelText.num(mileage) + " / " + PanelText.num(requiredMileage) + " km ", mileage >= requiredMileage ? PanelDraw.BLUE : PanelDraw.BAD
         )
      );
      int[] branchTracks = SurvivalRules.MK_BRANCH_TRACKS[mk];
      int[] branchLevels = SurvivalRules.MK_BRANCH_LEVELS[mk];
      segments.add(new ControlPanelScreen.Seg(PanelText.t("分支要求 ", "BRANCH "), PanelDraw.MUTED));
      if (branchTracks.length == 0) {
         segments.add(new ControlPanelScreen.Seg(PanelText.t("无 ", "NONE "), PanelDraw.INK2));
      } else {
         for (int i = 0; i < branchTracks.length; i++) {
            int level = trackLevel(branchTracks[i]);
            boolean ok = level >= branchLevels[i];
            String name = trackName(branchTracks[i]);
            segments.add(new ControlPanelScreen.Seg(name + " " + level + "/" + branchLevels[i] + "  ", ok ? PanelDraw.INK2 : PanelDraw.BAD));
         }
      }

      int level = Minecraft.getInstance().player == null ? 0 : Minecraft.getInstance().player.experienceLevel;
      int requiredXp = SurvivalRules.MK_XP[Math.min(mk, 5)];
      segments.add(new ControlPanelScreen.Seg(PanelText.t("经验 ", "XP "), PanelDraw.MUTED));
      segments.add(new ControlPanelScreen.Seg(level + " / " + requiredXp + PanelText.t(" 级  ", "  "), level >= requiredXp ? PanelDraw.INK2 : PanelDraw.BAD));

      for (MachCosts.ItemCost cost : MachCosts.mkBill(mk)) {
         ItemStack stack = new ItemStack(cost.item());
         String name = stack.getHoverName().getString();
         int have = count(cost.item());
         segments.add(new ControlPanelScreen.Seg(name + " ×" + cost.count() + "  ", have >= cost.count() ? PanelDraw.INK2 : PanelDraw.BAD));
      }

      return this.paragraph(x, top, width, 5.7F, 0.03F, segments);
   }

   private void coreColumn(GuiGraphics graphics) {
      float x = 228.0F;
      float width = 214.0F;
      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.1F, 0.16F), 8.0F)) {
         this.sectionHeader(x, 57.0F, width, PanelText.t("核心", "CORE"), null);
         PanelDraw.popBlock();
      }

      float wrapTop = 73.0F;
      float centerX = x + width * 0.5F;
      float centerY = wrapTop + 66.0F;
      boolean available = SurvivalClientState.available();
      double fuelPercent = available ? SurvivalClientState.fuelPercent() : 0.0;
      double heatPercent = available ? SurvivalClientState.heatPercent() : 0.0;
      boolean offlineCore = SurvivalClientState.offline();
      float coreFlash = 0.5F + 0.5F * (float)Math.sin(PanelDraw.animSeconds() * 2.0F * (float) Math.PI);
      int coreOfflineColor = Math.round(255.0F * (0.3F + 0.7F * coreFlash)) << 24 | 14232351;
      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.13F, 0.2F), 12.0F)) {
         if (PanelDraw.vanilla()) {
            this.vanillaCore(centerX, centerY, fuelPercent, heatPercent, offlineCore, coreOfflineColor);
         } else {
            PanelRing.ticks(
               graphics,
               PanelDraw.sx(centerX),
               PanelDraw.sy(centerY),
               PanelDraw.sl(69.25F),
               PanelDraw.sl(3.5F),
               48,
               0.7F,
               offlineCore ? PanelDraw.tint(coreOfflineColor) : PanelDraw.tint(942305192)
            );
            PanelRing.arc(
               graphics,
               PanelDraw.sx(centerX),
               PanelDraw.sy(centerY),
               PanelDraw.sl(61.25F),
               PanelDraw.sl(5.5F),
               offlineCore ? 1.0F : (float)heatPercent / 100.0F,
               offlineCore ? PanelDraw.tint(coreOfflineColor) : PanelDraw.tint(PanelDraw.HEAT_SOFT),
               offlineCore ? PanelDraw.tint(coreOfflineColor) : PanelDraw.tint(PanelDraw.HEAT),
               offlineCore ? PanelDraw.tint(869870367) : PanelDraw.tint(PanelDraw.HEAT_TRACK)
            );
            PanelRing.arc(
               graphics,
               PanelDraw.sx(centerX),
               PanelDraw.sy(centerY),
               PanelDraw.sl(54.5F),
               PanelDraw.sl(7.0F),
               offlineCore ? 1.0F : (float)fuelPercent / 100.0F,
               offlineCore ? PanelDraw.tint(coreOfflineColor) : PanelDraw.tint(PanelDraw.BLUE),
               offlineCore ? PanelDraw.tint(coreOfflineColor) : PanelDraw.tint(PanelDraw.BLUE_BRIGHT),
               offlineCore ? PanelDraw.tint(869870367) : PanelDraw.tint(-1773834)
            );
            PanelRing.disc(
               graphics,
               PanelDraw.sx(centerX),
               PanelDraw.sy(centerY),
               PanelDraw.sl(49.0F),
               PanelDraw.tint(-1),
               PanelDraw.tint(-1379591),
               offlineCore ? PanelDraw.tint(coreOfflineColor) : PanelDraw.tint(PanelDraw.LINE_BLUE),
               1.0F
            );
            PanelDraw.textCenter(PanelText.mk(SurvivalClientState.displayMk()), centerX, centerY + 10.0F, 18.0F, PanelDraw.INK, 0.08F);
            PanelDraw.textCenter(PanelText.t("马赫核心", "MACH CORE"), centerX, centerY + 20.5F, 5.4F, PanelDraw.MUTED, 0.28F);
            PanelDraw.textCenter(
               SurvivalClientState.creative() ? PanelText.t("创造 · 自由", "CREATIVE · FREE") : PanelText.t("生存", "SURVIVAL"),
               centerX,
               centerY + 27.5F,
               5.2F,
               PanelDraw.BLUE,
               0.2F
            );
         }

         PanelDraw.popBlock();
      }

      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.18F, 0.18F), 8.0F)) {
         boolean offline = SurvivalClientState.offline();
         boolean heatWarn = heatPercent >= 85.0;
         float y = wrapTop + 132.0F + 2.0F;
         float bannerHeight = 19.0F;
         int bannerBackground = offline ? -266774 : (heatWarn ? -133910 : PanelDraw.PALE);
         int bannerAccent = offline ? PanelDraw.HEAT : (heatWarn ? PanelDraw.HEAT_SOFT : PanelDraw.BLUE);
         PanelDraw.fill(x, y, width, bannerHeight, bannerBackground);
         PanelDraw.fill(x, y, 2.0F, bannerHeight, bannerAccent);
         int stageIndex = Math.max(0, Math.min(5, SurvivalClientState.displayMk() - 1));
         String stageValue = offline ? "OFFLINE" : PanelText.stage(stageIndex);
         int stageColor = offline ? PanelDraw.HEAT : (heatWarn ? PanelDraw.WARN : PanelDraw.BLUE);
         PanelDraw.text(PanelText.t("当前档位", "ACTIVE STAGE"), x + 10.0F, y + 11.6F, 5.6F, PanelDraw.MUTED, 0.18F);
         float labelWidth = PanelDraw.textWidth(PanelText.t("当前档位", "ACTIVE STAGE"), 5.6F, 0.18F);
         PanelDraw.text(stageValue, x + 10.0F + labelWidth + 7.0F, y + 12.2F, 8.6F, stageColor, 0.1F);
         y += bannerHeight + 7.0F;
         double fuel = available ? SurvivalClientState.fuel() : 0.0;
         double tank = available ? SurvivalClientState.tank() : 0.0;
         y = this.meter(
               y,
               x,
               width,
               PanelText.t("燃油", "FUEL"),
               fuelPercent,
               PanelText.num(fuel) + " / " + PanelText.num(tank) + " " + PanelText.t("续航分", "END."),
               PanelText.num(fuel / 4.53125) + " " + PanelText.t("煤炭块当量", "COAL BLOCKS"),
               false,
               PanelDraw.BLUE,
               PanelDraw.BLUE_BRIGHT
            )
            + 6.0F;
         double heat = available ? SurvivalClientState.heat() : 0.0;
         double cap = available ? SurvivalClientState.cap() : 0.0;
         double cooling = SurvivalRules.coolingRate(SurvivalClientState.displayLevel(1));
         String heatDetail = PanelText.t("满热排空 ", "DRAIN IN ")
            + String.format("%.1f", cap / cooling / 60.0)
            + PanelText.t(" 分钟 · 散热 ", " MIN · COOLING ")
            + String.format("%.2f", cooling)
            + " "
            + PanelText.t("单位/秒", "U/S");
         y = this.meter(
               y,
               x,
               width,
               PanelText.t("热量", "HEAT"),
               heatPercent,
               PanelText.num(heat) + " / " + PanelText.num(cap) + " " + PanelText.t("续航分", "END."),
               heatDetail,
               heatWarn,
               PanelDraw.HEAT,
               PanelDraw.HEAT_SOFT
            )
            + 6.0F;
         boolean free = SurvivalClientState.creative() || !SurvivalClientState.survivalActive();
         String coreState = free
            ? PanelText.t("自由", "FREE")
            : (offline ? "OFFLINE" : (heatWarn ? PanelText.t("过热警告", "OVERHEAT WARN") : PanelText.t("在线", "ONLINE")));
         int coreStateColor = free ? PanelDraw.BLUE : (offline ? PanelDraw.HEAT : (heatWarn ? PanelDraw.WARN : PanelDraw.OK));
         y = this.statusRow(y, x, width, PanelText.t("核心状态", "CORE STATE"), coreState, coreStateColor);
         boolean full = available && fuel >= tank - 0.05;
         boolean flying = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isFallFlying();
         String chargeState = offline
            ? "OFFLINE"
            : (full ? PanelText.t("油箱已满", "TANK FULL") : (flying ? PanelText.t("飞行中", "IN FLIGHT") : PanelText.t("已落地", "LANDED")));
         int chargeStateColor = offline ? PanelDraw.HEAT : (full ? PanelDraw.MUTED : (flying ? PanelDraw.WARN : PanelDraw.INK2));
         y = this.statusRow(y, x, width, PanelText.t("充能条件", "CHARGE WHEN"), chargeState, chargeStateColor);
         boolean canCharge = SurvivalClientState.survivalActive() && !SurvivalClientState.creative() && SurvivalClientState.hasCore() && !full && !offline;
         this.primaryButton(x, y + 7.0F, width, 21.0F, PanelText.t("充能", "CHARGE"), 6.4F, 4, canCharge);
         PanelDraw.popBlock();
      }
   }

   private void vanillaCore(float centerX, float centerY, double fuelPercent, double heatPercent, boolean offline, int offlineColor) {
      float width = 144.0F;
      float height = 118.0F;
      float x = centerX - width * 0.5F;
      float top = centerY - height * 0.5F;
      PanelDraw.box(x, top, width, height, 0.0F, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
      PanelDraw.fill(x + 1.0F, top + 1.0F, width - 2.0F, 2.0F, -11908534);
      int mkColor = offline ? offlineColor : PanelDraw.INK;
      PanelDraw.textCenter(PanelText.mk(SurvivalClientState.displayMk()), centerX, top + 30.0F, 18.0F, mkColor, 0.06F);
      PanelDraw.textCenter(PanelText.t("马赫核心", "MACH CORE"), centerX, top + 43.0F, 5.8F, PanelDraw.MUTED, 0.18F);
      PanelDraw.textCenter(
         SurvivalClientState.creative() ? PanelText.t("创造 · 自由", "CREATIVE · FREE") : PanelText.t("生存", "SURVIVAL"),
         centerX,
         top + 53.0F,
         5.4F,
         offline ? offlineColor : PanelDraw.BLUE,
         0.12F
      );
      float barX = centerX - 58.0F;
      float barW = 116.0F;
      PanelDraw.text(PanelText.t("燃油", "FUEL"), barX, top + 68.0F, 5.6F, PanelDraw.MUTED, 0.1F);
      PanelDraw.textRight(PanelText.percent(fuelPercent), barX + barW, top + 68.0F, 5.6F, PanelDraw.INK2, 0.03F);
      PanelDraw.inset(barX - 1.0F, top + 71.0F, barW + 2.0F, 7.0F);
      PanelDraw.bar(barX, top + 72.0F, barW, 5.0F, (float)fuelPercent / 100.0F, PanelDraw.BAR_TRACK, PanelDraw.BLUE_BRIGHT, PanelDraw.BLUE);
      PanelDraw.text(PanelText.t("热量", "HEAT"), barX, top + 86.0F, 5.6F, PanelDraw.MUTED, 0.1F);
      PanelDraw.textRight(PanelText.percent(heatPercent), barX + barW, top + 86.0F, 5.6F, PanelDraw.INK2, 0.03F);
      PanelDraw.inset(barX - 1.0F, top + 89.0F, barW + 2.0F, 7.0F);
      PanelDraw.bar(barX, top + 90.0F, barW, 5.0F, (float)heatPercent / 100.0F, PanelDraw.BAR_TRACK, PanelDraw.HEAT, PanelDraw.HEAT_SOFT);
      if (offline) {
         PanelDraw.hline(barX - 1.0F, top + 99.0F, barW + 2.0F, -16777216);
         PanelDraw.textCenter("OFFLINE", centerX, top + 112.0F, 6.4F, offlineColor, 0.16F);
      }
   }

   private float meter(float top, float x, float width, String label, double percent, String value, String sub, boolean warn, int startColor, int endColor) {
      int valueColor = warn ? PanelDraw.HEAT : PanelDraw.INK2;
      PanelDraw.text(label, x, top + 5.2F, 6.0F, PanelDraw.MUTED, 0.16F);
      PanelDraw.textRight(PanelText.percent(percent), x + width, top + 5.8F, 6.8F, warn ? PanelDraw.HEAT : PanelDraw.INK2, 0.03F);
      PanelDraw.bar(x, top + 9.0F, width, 4.0F, (float)percent / 100.0F, PanelDraw.BAR_TRACK, startColor, endColor);
      float y = top + 15.0F;
      if (warn) {
         float pulse = 0.55F + 0.45F * (float)Math.sin(PanelDraw.time() / 300.0);
         PanelDraw.text(sub + "  " + value, x, y + 4.6F, 5.3F, PanelDraw.mix(PanelDraw.FAINT, PanelDraw.HEAT, pulse * 0.8F), 0.03F);
      } else {
         PanelDraw.text(sub + "  " + value, x, y + 4.6F, 5.3F, PanelDraw.FAINT, 0.03F);
      }

      return y + 7.0F;
   }

   private float statusRow(float top, float x, float width, String label, String value, int valueColor) {
      PanelDraw.text(label, x, top + 5.4F, 5.9F, PanelDraw.MUTED, 0.08F);
      PanelDraw.textRight(value, x + width, top + 5.8F, 6.4F, valueColor, 0.05F);
      this.dottedHline(x, top + 9.5F, width, PanelDraw.LINE);
      return top + 10.0F;
   }

   private void dottedHline(float x, float y, float width, int color) {
      float step = 3.0F;

      for (float cursor = 0.0F; cursor < width; cursor += step) {
         PanelDraw.fill(x + cursor, y, Math.min(1.5F, width - cursor), Math.max(1.0F, PanelDraw.scale()) / PanelDraw.scale(), color);
      }
   }

   private void systemsColumn() {
      float x = 454.0F;
      float width = 252.0F;
      if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.14F, 0.16F), 8.0F)) {
         this.sectionHeader(x, 57.0F, width, PanelText.t("系统升级", "SYSTEMS"), null);
         PanelDraw.popBlock();
      }

      float y = 73.0F;

      for (int track = 0; track < 3; track++) {
         y = this.trackCard(x, y, width, track, 0.16F + track * 0.035F);
      }
   }

   private float trackCard(float x, float top, float width, int track, float delay) {
      int level = trackLevel(track);
      boolean maxed = level >= 10;
      String name = trackName(track);
      String value;
      if (track == 0) {
         value = PanelText.num(SurvivalClientState.cap()) + " " + PanelText.t("续航分", "END.");
      } else if (track == 1) {
         value = String.format("%.2f", SurvivalRules.coolingRate(level)) + " " + PanelText.t("单位/秒", "U/S");
      } else {
         value = PanelText.num(SurvivalClientState.tank()) + " " + PanelText.t("续航分", "END.");
      }

      float left = x + 8.0F;
      float inner = width - 16.0F;
      List<ControlPanelScreen.Seg> bill = new ArrayList<>();
      if (!maxed) {
         for (MachCosts.ItemCost cost : MachCosts.trackBill(track, level)) {
            int have = count(cost.item());
            bill.add(
               new ControlPanelScreen.Seg(
                  new ItemStack(cost.item()).getHoverName().getString() + " ×" + cost.count() + "  ", have >= cost.count() ? PanelDraw.MUTED : PanelDraw.BAD
               )
            );
         }
      } else {
         bill.add(new ControlPanelScreen.Seg(PanelText.t("已达满级", "MAXED OUT"), PanelDraw.FAINT));
      }

      float costHeight = this.measureParagraph(inner, 5.5F, 0.02F, bill);
      float height = 31.0F + costHeight + 3.0F + 17.0F + 5.0F;
      if (PanelDraw.pushBlock(PanelDraw.block(delay, 0.18F), 8.0F)) {
         PanelDraw.box(x, top, width, height, 0.0F, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
         float cursor = top + 6.0F;
         PanelDraw.text(name, left, cursor + 6.2F, 7.0F, PanelDraw.INK2, 0.14F);
         PanelDraw.textRight(value, left + inner, cursor + 5.8F, 6.0F, PanelDraw.BLUE, 0.06F);
         cursor += 9.0F;
         PanelDraw.text("Lv " + level + " / 10", left, cursor + 5.0F, 5.8F, PanelDraw.FAINT, 0.12F);
         cursor += 7.0F;

         for (int i = 0; i < 10; i++) {
            float px = left + i * 13.0F;
            if (i < level) {
               PanelDraw.fill(px, cursor, 10.0F, 5.0F, PanelDraw.BLUE_BRIGHT);
            } else if (i == level && !maxed) {
               PanelDraw.fill(px, cursor + 1.0F, 10.0F, 3.0F, -1);
               PanelDraw.stroke(px, cursor + 1.0F, 10.0F, 3.0F, PanelDraw.BLUE);
            } else {
               PanelDraw.fill(px, cursor, 10.0F, 5.0F, PanelDraw.BAR_TRACK);
            }
         }

         cursor += 9.0F;
         this.paragraph(left, cursor, inner, 5.5F, 0.02F, bill);
         cursor += costHeight + 3.0F;
         boolean enabled = SurvivalClientState.survivalActive() && !SurvivalClientState.creative() && !maxed;
         this.primaryButton(left, cursor, inner, 17.0F, maxed ? PanelText.t("满级", "MAXED") : PanelText.t("升级", "UPGRADE"), 5.8F, track + 1, enabled);
         PanelDraw.popBlock();
      }

      return top + height;
   }

   private float note(float x, float top, float width, boolean measureOnly) {
      float inner = width - 18.0F;
      List<ControlPanelScreen.Seg> body = new ArrayList<>();
      body.add(
         new ControlPanelScreen.Seg(
            PanelText.t(
               "升级需落地、穿核心、材料取自背包；物理参数不可在面板调整。",
               "Upgrades need you landed and wearing the core; materials come from your inventory. Physics values are config only."
            ),
            PanelDraw.MUTED
         )
      );
      float bodyHeight = this.measureParagraph(inner, 5.8F, 0.02F, body);
      float height = 14.0F + bodyHeight + 5.0F;
      if (measureOnly) {
         return height;
      } else {
         PanelDraw.box(x, top, width, height, 0.0F, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
         PanelDraw.fill(x, top, 2.0F, height, PanelDraw.BLUE_BRIGHT);
         PanelDraw.text(PanelText.t("升级规则", "UPGRADE RULES"), x + 8.0F, top + 12.0F, 5.4F, PanelDraw.INK2, 0.2F);
         this.paragraph(x + 8.0F, top + 15.0F, inner, 5.8F, 0.02F, body);
         return height;
      }
   }

   private float paragraph(float x, float top, float width, float pixelSize, float tracking, List<ControlPanelScreen.Seg> segments) {
      float lineHeight = pixelSize * 1.5F;
      float pen = 0.0F;
      int line = 0;

      for (ControlPanelScreen.Seg segment : segments) {
         float segmentWidth = PanelDraw.textWidth(segment.text(), pixelSize, tracking);
         if (pen > 0.0F && pen + segmentWidth > width) {
            line++;
            pen = 0.0F;
         }

         PanelDraw.text(segment.text(), x + pen, top + line * lineHeight + pixelSize * 0.92F, pixelSize, segment.color(), tracking);
         pen += segmentWidth;
      }

      return (line + 1) * lineHeight;
   }

   private float measureParagraph(float width, float pixelSize, float tracking, List<ControlPanelScreen.Seg> segments) {
      float lineHeight = pixelSize * 1.5F;
      float pen = 0.0F;
      int line = 0;

      for (ControlPanelScreen.Seg segment : segments) {
         float segmentWidth = PanelDraw.textWidth(segment.text(), pixelSize, tracking);
         if (pen > 0.0F && pen + segmentWidth > width) {
            line++;
            pen = 0.0F;
         }

         pen += segmentWidth;
      }

      return (line + 1) * lineHeight;
   }

   private void primaryButton(float x, float y, float width, float height, String label, float pixelSize, int action, boolean enabled) {
      boolean hover = enabled && PanelDraw.inside(x, y, width, height);
      if (PanelDraw.vanilla()) {
         PanelDraw.vanillaButton(x, y, width, height, hover, enabled);
      } else {
         PanelDraw.box(
            x,
            y,
            width,
            height,
            0.0F,
            enabled ? (hover ? PanelDraw.PALE : -1) : PanelDraw.PALE2,
            enabled ? (hover ? PanelDraw.BLUE : PanelDraw.LINE_BLUE) : PanelDraw.LINE,
            1.0F
         );
      }

      PanelDraw.textCenter(
         label,
         x + width * 0.5F,
         y + height * 0.5F + pixelSize * 0.35F,
         pixelSize,
         enabled ? (PanelDraw.vanilla() ? PanelDraw.INK : PanelDraw.BLUE) : PanelDraw.FAINT,
         0.2F
      );
      if (enabled) {
         this.hits.add(new PanelHit(x, y, width, height, () -> SurvivalNetwork.sendAction(action)));
      }
   }

   private static int trackLevel(int track) {
      return SurvivalClientState.displayLevel(track);
   }

   private static String trackName(int track) {
      return switch (track) {
         case 0 -> PanelText.t("热上限", "HEAT CAP");
         case 1 -> PanelText.t("散热", "COOLING");
         default -> PanelText.t("油箱", "FUEL TANK");
      };
   }

   private static int count(Item item) {
      if (Minecraft.getInstance().player == null) {
         return 0;
      } else {
         int total = 0;

         for (ItemStack stack : Minecraft.getInstance().player.getInventory().items) {
            if (stack.is(item)) {
               total += stack.getCount();
            }
         }

         ItemStack offhand = Minecraft.getInstance().player.getOffhandItem();
         if (offhand.is(item)) {
            total += offhand.getCount();
         }

         return total;
      }
   }

   private static int fade(int color, float amount) {
      return PanelDraw.mix(color, -1, amount);
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (button == 0) {
         float logicalX = PanelDraw.logicalX(mouseX);
         float logicalY = PanelDraw.logicalY(mouseY);

         for (PanelHit hit : this.hits) {
            if (hit.contains(logicalX, logicalY)) {
               PanelSounds.click();
               hit.action().run();
               return true;
            }
         }

         if (logicalX < -8.0F || logicalY < -8.0F || logicalX > 728.0F || logicalY > 401.0F) {
            this.onClose();
            return true;
         }
      }

      return super.mouseClicked(mouseX, mouseY, button);
   }

   public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
      if (this.page == 2 && ControlPanelPageTwo.isDraggingSlider()) {
         ControlPanelPageTwo.drag(PanelDraw.logicalX(mouseX));
         return true;
      } else if (this.page == 3 && ControlPanelPageThree.isDragging()) {
         ControlPanelPageThree.dragOnPage(PanelDraw.logicalX(mouseX));
         return true;
      } else {
         return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
      }
   }

   public boolean mouseReleased(double mouseX, double mouseY, int button) {
      ControlPanelPageTwo.release();
      ControlPanelPageThree.release();
      return super.mouseReleased(mouseX, mouseY, button);
   }

   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      if (keyCode != 82 && keyCode != 256) {
         return super.keyPressed(keyCode, scanCode, modifiers);
      } else {
         ControlPanelKey.suppressReopen();
         this.onClose();
         return true;
      }
   }

   private record Seg(String text, int color) {
   }
}
