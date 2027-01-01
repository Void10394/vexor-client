package com.vexor.phone.games;

import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.ui.Tx;

/** Leuchtspur hinter dem Laeufer. Reine Zierde, bezahlt mit gesammelten Splittern. */
enum Trail {
   WORLD("World glow", "Weltenlicht", 0, 0, 0),
   ICE("Ice", "Eis", 250, 0xFF9AF0FF, 0xFF3D7BFF),
   FIRE("Fire", "Feuer", 250, 0xFFFFD25A, 0xFFFF3B3B),
   BLOOM("Bloom", "Blüte", 600, 0xFFFFA9DB, 0xFFA87BFF),
   GOLD("Gold", "Gold", 1200, 0xFFFFF0A6, 0xFFFFA02E),
   PRISM("Prism", "Prisma", 2500, 0, 0);

   private final String en;
   private final String de;
   final int price;
   private final int one;
   private final int two;

   Trail(String en, String de, int price, int one, int two) {
      this.en = en;
      this.de = de;
      this.price = price;
      this.one = one;
      this.two = two;
   }

   String title() {
      return Tx.t(this.en, this.de);
   }

   int color(World w, float along, float time) {
      return switch (this) {
         case WORLD -> Canvas.mix(w.accent, w.accent2, along);
         case PRISM -> java.awt.Color.HSBtoRGB(along * 0.7F - time * 0.35F, 0.62F, 1.0F);
         default -> Canvas.mix(this.one, this.two, along);
      };
   }
}