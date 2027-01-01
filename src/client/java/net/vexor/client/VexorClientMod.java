package net.vexor.client;

import com.mojang.blaze3d.platform.InputConstants.Type;
import com.vexor.compat.Compat;
import com.vexor.compat.Diag;
import com.vexor.compat.Keys;
import net.vexor.client.addon.AddonManager;
import net.vexor.client.config.HudTheme;
import net.vexor.client.config.ModuleConfigStore;
import net.vexor.client.config.ProfileAutoLoad;
import net.vexor.client.config.ThemeStore;
import net.vexor.client.event.impl.TickEvent;
import net.vexor.client.gui.BorderlessFullscreen;
import net.vexor.client.gui.HudLayoutStore;
import net.vexor.client.gui.HudRenderer;
import net.vexor.client.gui.ImGuiScreen;
import net.vexor.client.gui.LoadingScreens;
import net.vexor.client.gui.ToggleToasts;
import net.vexor.client.imgui.ImGuiManager;
import net.vexor.client.input.ModuleKeybinds;
import net.vexor.client.module.ModuleRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Start des Clients: Menue, HUD, Einstellungen und Tasten. */
@Environment(EnvType.CLIENT)
public final class VexorClientMod implements ClientModInitializer {
   public static final Logger LOGGER = LoggerFactory.getLogger("Vexor");
   public static final Category KEY_CATEGORY = Category.register(Identifier.fromNamespaceAndPath("vexor", "controls"));
   /** Rechte Umschalttaste. 26.3 zaehlt die Tasten wie SDL, nicht mehr wie GLFW. */
   private static final int RIGHT_SHIFT = 229;
   private static KeyMapping openGuiKey;
   private final ModuleKeybinds keybinds = new ModuleKeybinds();

   @Override
   public void onInitializeClient() {
      OldFolder.take();
      step("addons", AddonManager::init);
      step("screens", () -> {
         ImGuiManager gui = ImGuiManager.getInstance();
         gui.setHudRenderer(HudRenderer.getInstance()::render, HudRenderer.getInstance()::hasWork);
         gui.setToastRenderer(ToggleToasts::render, ToggleToasts::hasWork);
         gui.setOverlayRenderer(LoadingScreens::render, LoadingScreens::hasWork);
      });
      TickEvent.TYPE.listen(BorderlessFullscreen.class, event -> BorderlessFullscreen.tick());
      step("toasts", ToggleToasts::install);
      step("profiles", ProfileAutoLoad::install);
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
         step("hud layout", HudLayoutStore.getInstance()::save);
         step("settings", ModuleConfigStore.getInstance()::saveAndWait);
         step("colours", ThemeStore.get()::save);
         step("hud theme", HudTheme.get()::save);
      });
      openGuiKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.vexor.open_gui", Type.KEYBOARD, RIGHT_SHIFT, KEY_CATEGORY));
      step("old settings", OldFolder::tidy);
      step("load settings", ModuleConfigStore.getInstance()::load);
      step("addons ready", AddonManager::configLoaded);
      ClientTickEvents.END_CLIENT_TICK.register(mc -> step("tick", () -> this.tick(mc)));
   }

   private void tick(Minecraft mc) {
      ModuleConfigStore.getInstance().applyPendingEnabled();

      while (openGuiKey.consumeClick()) {
         if (Compat.screen(mc) instanceof ImGuiScreen) {
            Compat.setScreen(mc, null);
         } else {
            Compat.setScreen(mc, new ImGuiScreen());
         }
      }

      this.keybinds.update(ModuleRegistry.all(), Keys::isDown, Compat.screen(mc) == null && mc.isWindowActive() && mc.player != null);
      ModuleConfigStore.getInstance().tickAutosave();
   }

   private static void step(String name, Runnable task) {
      try {
         task.run();
      } catch (Throwable broken) {
         Diag.report(broken, "VexorClientMod " + name);
      }
   }

   public static boolean isGuiKey(long window, KeyEvent event) {
      return openGuiKey != null && window == Minecraft.getInstance().getWindow().handle() && openGuiKey.matches(event);
   }

   public static boolean toggleGuiFromKey() {
      Minecraft client = Minecraft.getInstance();
      if (Compat.screen(client) == null) {
         Compat.setScreen(client, new ImGuiScreen());
         return true;
      }

      if (Compat.screen(client) instanceof ImGuiScreen gui && !gui.capturesKeys()) {
         Compat.setScreen(client, null);
      }

      return false;
   }

   public static void dropGuiClicks() {
      while (openGuiKey.consumeClick()) {
      }
   }
}
