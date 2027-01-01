package com.vexor.chinesehat;

import net.vexor.client.module.ClientModule;
import net.vexor.client.module.ModuleCategory;
import net.vexor.client.module.setting.ModeSetting;

/** Visuals: a straw hat on the player's head. The shape is fixed; the colour is a setting. */
public final class ChineseHatModule extends ClientModule {
   private static volatile boolean on;
   private static volatile ModeSetting colorSetting;
   private final ModeSetting color = this.addSetting("color", new ModeSetting("Color", "Rot", "Rot", "Schwarz", "Gruen", "Blau", "Weiss", "Natur"));

   public ChineseHatModule() {
      super("chinese-hat", "Chinese Hat", "A straw hat on your head. Pick the colour in the settings; the shape stays the same.", ModuleCategory.VISUALS);
      colorSetting = this.color;
   }

   public static boolean isOn() {
      return on;
   }

   /** Base straw colour (RGB) for the chosen setting. */
   public static int[] strawRgb() {
      ModeSetting setting = colorSetting;
      String mode = setting == null ? "Rot" : setting.get();
      if ("Schwarz".equals(mode)) {
         return new int[]{40, 40, 44};
      } else if ("Gruen".equals(mode)) {
         return new int[]{46, 140, 70};
      } else if ("Blau".equals(mode)) {
         return new int[]{40, 90, 200};
      } else if ("Weiss".equals(mode)) {
         return new int[]{235, 235, 235};
      } else if ("Natur".equals(mode)) {
         return new int[]{200, 160, 90};
      } else {
         return new int[]{214, 38, 40};
      }
   }

   @Override
   protected void onEnable() {
      on = true;
   }

   @Override
   protected void onDisable() {
      on = false;
   }
}
