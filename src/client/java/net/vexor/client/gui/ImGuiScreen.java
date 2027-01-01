package net.vexor.client.gui;

import com.vexor.compat.Keys;
import java.nio.file.Path;
import java.util.List;
import net.vexor.client.config.HudTheme;
import net.vexor.client.config.ModuleConfigStore;
import net.vexor.client.config.ThemeStore;
import net.vexor.client.imgui.ImGuiManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

@Environment(EnvType.CLIENT)
public final class ImGuiScreen extends Screen {
   private final ClickGuiRenderer clickGui = new ClickGuiRenderer();

   public ImGuiScreen() {
      super(Component.literal("VEXOR"));
   }

   protected void init() {
      super.init();
      ImGuiManager.getInstance().activate(this.clickGui::render);
   }

   public void removed() {
      super.removed();
      this.clickGui.handleEscape();
      ImGuiManager.getInstance().deactivate();
      ModuleConfigStore.getInstance().saveIfChanged();
      ThemeStore.get().save();
      HudTheme.get().save();
   }

   public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
      if (ThemeStore.get().menuBlur.get()) {
         super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
      }
   }

   public void onFilesDrop(List<Path> paths) {
      this.clickGui.onFilesDropped(paths);
   }

   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
      ImGuiManager.getInstance().requestCursor(graphics);
   }

   public boolean keyPressed(KeyEvent event) {
      return Keys.key(event) == 256 && this.clickGui.handleEscape() ? true : super.keyPressed(event);
   }

   public boolean capturesKeys() {
      return this.clickGui.capturesKeys();
   }

   public boolean isPauseScreen() {
      return false;
   }

   public boolean charTyped(CharacterEvent var1) {
      Keys.charTyped(var1);
      return true;
   }
}
