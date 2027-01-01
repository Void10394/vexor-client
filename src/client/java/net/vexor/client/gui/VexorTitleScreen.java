package net.vexor.client.gui;

import com.vexor.compat.Keys;
import com.vexor.vk.VkImGui;
import net.vexor.client.imgui.ImGuiManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

@Environment(EnvType.CLIENT)
public final class VexorTitleScreen extends TitleScreen {
   private final MainMenuRenderer menu = new MainMenuRenderer(this);

   public static boolean enabled() {
      return VkImGui.usable() && com.vexor.access.Access.vip();
   }

   protected void init() {
      ImGuiManager.getInstance().activate(this.menu::render);
   }

   public void tick() {
      if (!enabled()) {
         com.vexor.compat.Compat.setScreen(net.minecraft.client.Minecraft.getInstance(), new TitleScreen());
      }
   }

   public boolean keyPressed(KeyEvent event) {
      return this.menu.keyPressed(Keys.key(event)) || super.keyPressed(event);
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      return false;
   }

   public void removed() {
      super.removed();
      ImGuiManager.getInstance().deactivate();
   }

   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
   }

   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      ImGuiManager.getInstance().requestCursor(graphics);
   }

   public boolean shouldCloseOnEsc() {
      return false;
   }

   public boolean isPauseScreen() {
      return false;
   }
}
