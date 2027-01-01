package net.vexor.client.gui;

import com.vexor.compat.Compat;
import net.vexor.client.imgui.ImGuiManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

@Environment(EnvType.CLIENT)
public final class HudEditorScreen extends Screen {
   public HudEditorScreen() {
      super(Component.literal("VEXOR HUD Layout"));
   }

   public void removed() {
      super.removed();
      HudLayoutStore.getInstance().save();
   }

   public void onClose() {
      HudLayoutStore.getInstance().save();
      Compat.setScreen(Minecraft.getInstance(), null);
   }

   public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
   }

   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
      ImGuiManager.getInstance().requestCursor(graphics);
   }

   public boolean isPauseScreen() {
      return false;
   }
}
