package com.vexor.access;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/**
 * Kleiner VEXOR-Knopf fuer das normale Haupt- und Pausenmenue. Er oeffnet das Setup. Der Kristall daneben (nur im Hauptmenue) ist das
 * Easter Egg: fuenfmal anklicken.
 */
public final class VexorTag extends AbstractButton {
   private final boolean crystal;
   private int taps;
   private long lastTap;

   public VexorTag(int x, int y, boolean crystal) {
      super(x, y, crystal ? 14 : 76, 18, Component.literal(crystal ? "Crystal" : "VEXOR"));
      this.crystal = crystal;
   }

   @Override
   public void onPress(InputWithModifiers input) {
      if (!this.crystal) {
         Gate.openSetup();
         return;
      }

      long now = System.currentTimeMillis();
      this.taps = now - this.lastTap > 1500L ? 1 : this.taps + 1;
      this.lastTap = now;
      if (this.taps >= 5) {
         this.taps = 0;
         Gate.openCrystal(false);
      }
   }

   @Override
   protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
      int x = this.getX();
      int y = this.getY();
      boolean hot = this.isHoveredOrFocused();
      if (this.crystal) {
         int cx = x + this.getWidth() / 2;
         int cy = y + this.getHeight() / 2 + (this.taps > 0 && System.currentTimeMillis() - this.lastTap < 200L ? 1 : 0);
         boolean awake = System.currentTimeMillis() - this.lastTap < 1500L;
         for (int i = -5; i <= 5; i++) {
            int half = 3 - Math.abs(i) * 3 / 5;
            int left = awake || hot ? 0xFFB79CFF : 0xFF6A5AA8;
            g.fill(cx - half, cy + i, cx, cy + i + 1, left);
            g.fill(cx, cy + i, cx + half, cy + i + 1, awake || hot ? 0xFF8B5CF6 : 0xFF4A3F86);
         }

         return;
      }

      g.fill(x, y, x + this.getWidth(), y + this.getHeight(), hot ? 0xE0182040 : 0xC0101525);
      g.outline(x, y, this.getWidth(), this.getHeight(), hot ? 0xFF8B5CF6 : 0xFF3A4270);
      g.fill(x, y, x + 2, y + this.getHeight(), 0xFF5865F2);
      Font font = Minecraft.getInstance().font;
      g.text(font, "VEXOR", x + 8, y + 5, 0xFFFFFFFF, false);
      g.text(font, Access.vip() ? "VIP+" : "FREE", x + 8 + font.width("VEXOR") + 5, y + 5, Access.vip() ? 0xFFE3C27A : 0xFF9296A5, false);
   }

   @Override
   protected void updateWidgetNarration(NarrationElementOutput output) {
      this.defaultButtonNarrationText(output);
   }
}
