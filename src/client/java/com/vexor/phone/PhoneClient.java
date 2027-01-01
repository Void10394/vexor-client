package com.vexor.phone;

import com.mojang.blaze3d.platform.InputConstants;
import com.vexor.phone.maps.Line;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** Meldet das Handy beim Start an: Tasten, Takt und Aufraeumen beim Beenden. Es ist immer dabei und braucht kein Modul. */
public final class PhoneClient implements ClientModInitializer {
   /** Position der Taste Y auf einer US-Tastatur; auf Schweizer und deutschen Tastaturen steht dort Z. */
   private static final int DEFAULT_KEY = 28;
   private static final int PAGE_UP = 75;
   private static final int PAGE_DOWN = 78;

   @Override
   public void onInitializeClient() {
      KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("vexor", "phone"));
      KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.vexor.phone", InputConstants.Type.KEYBOARD, DEFAULT_KEY, category));
      KeyMapping hold = KeyMappingHelper.registerKeyMapping(
         new KeyMapping("key.vexor.phone_hold", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category)
      );
      KeyMapping next = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.vexor.phone_next", InputConstants.Type.KEYBOARD, PAGE_DOWN, category));
      KeyMapping previous = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.vexor.phone_previous", InputConstants.Type.KEYBOARD, PAGE_UP, category));
      Phone.start(open, hold, next, previous);
      ClientTickEvents.END_CLIENT_TICK.register(Phone::tick);
      Line.install();
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Phone.stop());
   }
}
