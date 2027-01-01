package com.vexor.access;

import com.vexor.compat.Compat;
import java.util.ArrayList;
import net.vexor.client.event.impl.ModuleToggleEvent;
import net.vexor.client.gui.VexorTitleScreen;
import net.vexor.client.gui.HudEditorScreen;
import net.vexor.client.gui.ImGuiScreen;
import net.vexor.client.module.ClientModule;
import net.vexor.client.module.ModuleRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

/** Setzt Status und Auswahl im laufenden Spiel um: Module an und aus, passendes Hauptmenue, Setup beim ersten Start. */
public final class Gate {
   private static long seen = -1L;
   private static boolean vip;
   private static boolean everVip;
   private static int titleTicks;

   private Gate() {
   }

   public static void tick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc == null) {
         return;
      }

      boolean now = Access.vip();
      if (now != vip) {
         vip = now;
         Access.changed();
         if (now) {
            everVip = true;
         } else if (everVip) {
            closeVipScreens(mc);
            toast(mc, "VIP+ is no longer active", Access.status() == Access.Status.OFFLINE ? "The verification server cannot be reached" : "You are using VEXOR FREE now");
         }
      }

      if (Access.revision() != seen) {
         seen = Access.revision();
         apply();
      }

      Screen screen = Compat.screen(mc);
      if (!(screen instanceof TitleScreen) || Compat.getOverlay(mc) != null) {
         titleTicks = 0;
         return;
      }

      // Das VIP+-Hauptmenue loest das normale ab, sobald Discord bestaetigt hat.
      if (screen.getClass() == TitleScreen.class && VexorTitleScreen.enabled()) {
         Compat.setScreen(mc, new TitleScreen());
         return;
      }

      titleTicks++;
      boolean waiting = Access.signedIn() && Access.status() == Access.Status.STARTING && titleTicks < 160;
      Setup s = Setup.get();
      if (titleTicks > 5 && !waiting && (vip ? !s.doneVip : !s.doneFree && !s.doneVip)) {
         Compat.setScreen(mc, new SetupScreen(screen));
      }
   }

   /** Schaltet alles aus, was nicht (mehr) erlaubt oder gewuenscht ist, und holt es zurueck, sobald es wieder darf. */
   private static void apply() {
      ModuleToggleEvent.silently(() -> {
         for (ClientModule module : new ArrayList<>(ModuleRegistry.all())) {
            module.vexorGate(Access.allows(module) && !BoostMode.pauses(module));
         }
      });
      Setup s = Setup.get();
      if (!s.fps) {
         BoostMode.stop();
      }

      Boost.set(s.fps && (s.doneFree || s.doneVip));
   }

   private static void closeVipScreens(Minecraft mc) {
      Screen screen = Compat.screen(mc);
      if (screen instanceof ImGuiScreen || screen instanceof HudEditorScreen) {
         Compat.setScreen(mc, null);
      }
   }

   static void toast(Minecraft mc, String title, String text) {
      try {
         SystemToast.addOrUpdate(mc.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION, Component.literal(title), Component.literal(text));
      } catch (Throwable optional) {
         // nur eine Anzeige
      }
   }

   /** Setup aus dem Menue, dem Pausenbildschirm oder dem Mod-Menue oeffnen. */
   public static void openSetup() {
      Minecraft mc = Minecraft.getInstance();
      Screen screen = Compat.screen(mc);
      if (!(screen instanceof SetupScreen)) {
         mc.schedule(() -> Compat.setScreen(mc, new SetupScreen(screen instanceof ImGuiScreen ? null : screen)));
      }
   }

   public static void openCrystal(boolean chest) {
      Minecraft mc = Minecraft.getInstance();
      Screen screen = Compat.screen(mc);
      mc.schedule(() -> Compat.setScreen(mc, new CrystalScreen(screen, chest)));
   }
}
