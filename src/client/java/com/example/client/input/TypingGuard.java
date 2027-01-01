package com.example.client.input;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;

/**
 * Erkennt, ob gerade in den Chat oder in ein Textfeld getippt wird.
 * Liegt bewusst ausserhalb des Mixin-Pakets, damit es aus Mixins und aus Vexor-Code aufrufbar ist.
 */
public final class TypingGuard {
   private TypingGuard() {
   }

   /**
    * Verbraucht alle gespeicherten Tastendruecke, die beim Tippen entstanden sind.
    * Sonst wuerden sie nach dem Schliessen des Chats doch noch ausgeloest.
    */
   public static void drainKeyClicks() {
      try {
         for (KeyMapping key : Minecraft.getInstance().options.keyMappings) {
            while (key.consumeClick()) {
            }
         }
      } catch (Throwable ignored) {
      }
   }

   public static boolean isTyping() {
      try {
         Screen screen = Minecraft.getInstance().gui.screen();
         if (screen == null) {
            return false;
         }
         return screen instanceof ChatScreen || screen.getFocused() instanceof EditBox;
      } catch (Throwable ignored) {
         return false;
      }
   }
}
