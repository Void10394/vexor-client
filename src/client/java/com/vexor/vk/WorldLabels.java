package com.vexor.vk;

import com.vexor.compat.Backend;
import com.vexor.compat.Compat;
import com.vexor.compat.Diag;
import com.vexor.fpsoverview.FpsOverviewModule;
import imgui.ImDrawData;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImGuiIO;
import imgui.internal.ImGuiContext;
import net.vexor.client.module.HudOverlayProvider;
import net.vexor.client.module.ModuleRegistry;
import net.vexor.client.module.impl.client.PerformanceModule;
import net.vexor.client.module.impl.render.CustomCrosshairModule;
import net.vexor.client.module.impl.render.LowHealthWarningModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;

/**
 * Beschriftungen, die an Punkten der Welt haengen (zum Beispiel Wegpunkte).
 *
 * Die uebrige Oberflaeche wird nur rund 120-mal pro Sekunde neu aufgebaut. Diese Beschriftungen wuerden dabei der Kamera
 * hinterherlaufen, deshalb entstehen sie in einem eigenen kleinen ImGui-Kontext in jedem Bild neu, aber nur, wenn es
 * wirklich etwas zu beschriften gibt. Schriften und Schrifttextur teilen sich beide Kontexte.
 */
public final class WorldLabels {
   private static final int RENDERER_HAS_VTX_OFFSET = 8;
   private static ImGuiContext main;
   private static ImGuiContext own;
   private static long lastFrame;

   private WorldLabels() {
   }

   /** Ersetzt in HudRenderer den Aufruf der Anzeigen: hier entstehen nur die, die fest am Bildschirm sitzen. */
   public static void fixed(HudOverlayProvider provider, ImDrawList dl, float width, float height) {
      if (!Backend.device() || pinned(provider)) {
         provider.renderHudOverlay(dl, width, height);
      }
   }

   private static boolean pinned(HudOverlayProvider provider) {
      return provider instanceof CustomCrosshairModule
         || provider instanceof LowHealthWarningModule
         || provider instanceof PerformanceModule
         || provider instanceof FpsOverviewModule;
   }

   private static boolean wants(HudOverlayProvider provider) {
      return !pinned(provider) && provider.isHudOverlayEnabled();
   }

   /** Zeichnet die Beschriftungen dieses Bildes. Null, wenn es keine gibt; sonst gueltig bis zum naechsten Aufruf. */
   public static ImDrawData build() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return null;
      }

      Screen screen = Compat.screen(mc);
      if (screen != null && !(screen instanceof ChatScreen) || Compat.hideGui(mc.options)) {
         return null;
      }

      float width = mc.getWindow().getWidth();
      float height = mc.getWindow().getHeight();
      boolean open = false;

      try {
         for (HudOverlayProvider provider : ModuleRegistry.instancesOf(HudOverlayProvider.class)) {
            if (wants(provider)) {
               if (!open) {
                  begin(width, height);
                  open = true;
               }

               try {
                  provider.renderHudOverlay(ImGui.getBackgroundDrawList(), width, height);
               } catch (Throwable e) {
                  Diag.report(e, "Beschriftung " + provider.getClass().getName());
               }
            }
         }

         if (!open) {
            return null;
         }

         ImGui.render();
         return ImGui.getDrawData();
      } finally {
         if (open) {
            ImGui.setCurrentContext(main);
         }
      }
   }

   private static void begin(float width, float height) {
      if (own == null) {
         main = ImGui.getCurrentContext();
         own = ImGui.createContext(ImGui.getIO().getFonts());
         ImGui.setCurrentContext(own);
         // Hier nie setIniFilename aufrufen: ab dem zweiten Aufruf zerstoert ImGui-Java 1.90 den Speicher des Spiels.
         ImGui.getIO().setIniSavingRate(1.0E9F);
         ImGui.getIO().addBackendFlags(RENDERER_HAS_VTX_OFFSET);
      } else {
         ImGui.setCurrentContext(own);
      }

      long now = System.nanoTime();
      ImGuiIO io = ImGui.getIO();
      io.setDisplaySize(Math.max(1.0F, width), Math.max(1.0F, height));
      io.setDeltaTime(Math.max(1.0E-4F, Math.min((now - lastFrame) / 1.0E9F, 0.1F)));
      lastFrame = now;
      ImGui.newFrame();
   }

   /** Muss vor dem Hauptkontext weg, dem die gemeinsamen Schriften gehoeren. */
   public static void dispose() {
      if (own != null) {
         ImGui.destroyContext(own);
         own = null;
         main = null;
      }
   }
}
