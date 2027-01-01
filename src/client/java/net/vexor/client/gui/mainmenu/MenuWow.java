package net.vexor.client.gui.mainmenu;

import imgui.ImDrawList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * 2.0 main-menu atmosphere: slow sweeping light beams, rising embers and a breathing glow along the bottom edge.
 *
 * Purely visual. It only adds draw calls on top of the menu, reads no menu state and changes no behaviour. Every
 * element is low-alpha so the buttons and text stay readable. Colours follow the client accent (Theme -> Accent).
 */
@Environment(EnvType.CLIENT)
public final class MenuWow {
   private static final int BEAMS = 5;
   private static final int EMBERS = 44;
   private static final int HOT = 0xFFE6B8;
   private static final long START = System.nanoTime();

   private MenuWow() {
   }

   /** Draws the effect over the finished menu. Call after DuskMenu, before popups. */
   public static void draw(ImDrawList dl, float w, float h, float scale) {
      if (dl == null || w <= 0.0F || h <= 0.0F) {
         return;
      }

      try {
         float t = (float)((System.nanoTime() - START) / 1.0E9);
         int accent = MenuTint.accentArgb();
         beams(dl, w, h, t, accent);
         glow(dl, w, h, t, accent);
         embers(dl, w, h, scale, t, accent);
      } catch (RuntimeException ignored) {
         // Decoration only: a failure here must never break the menu.
      }
   }

   private static void beams(ImDrawList dl, float w, float h, float t, int accent) {
      float slant = h * 0.32F;

      for (int i = 0; i < BEAMS; i++) {
         float p = frac(t * 0.035F + i / (float)BEAMS);
         float x = -0.25F * w + 1.5F * w * p;
         float bw = w * (0.022F + 0.018F * rnd(i, 1.0F));
         float a = 0.07F * (float)Math.sin(p * Math.PI);
         int c = MenuFrame.col(accent, a);
         dl.addQuadFilled(x - bw, 0.0F, x + bw, 0.0F, x + bw + slant, h, x - bw + slant, h, c);
      }
   }

   private static void glow(ImDrawList dl, float w, float h, float t, int accent) {
      float top = h * 0.72F;
      float breath = 0.15F + 0.05F * (float)Math.sin(t * 1.2F);
      int clear = MenuFrame.col(accent, 0.0F);
      int lit = MenuFrame.col(accent, breath);
      dl.addRectFilledMultiColor(0.0F, top, w, h, clear, clear, lit, lit);
   }

   private static void embers(ImDrawList dl, float w, float h, float scale, float t, int accent) {
      for (int i = 0; i < EMBERS; i++) {
         float speed = 0.03F + 0.05F * rnd(i, 2.0F);
         float phase = frac(rnd(i, 3.0F) + t * speed);
         float y = h * (1.05F - 1.1F * phase);
         float x = w * rnd(i, 4.0F) + (float)Math.sin(t * (0.5F + rnd(i, 5.0F)) + i) * w * 0.012F;
         float r = scale * (1.0F + 1.8F * rnd(i, 6.0F));
         float flicker = 0.6F + 0.4F * (float)Math.sin(t * 6.0F + i * 1.7F);
         float fade = (float)Math.sin(phase * Math.PI);
         int base = i % 3 == 0 ? HOT | 0xFF000000 : accent;
         int c = MenuFrame.col(base, 0.5F * flicker * fade);
         dl.addCircleFilled(x, y, r, c, 10);
      }
   }

   private static float frac(float v) {
      return v - (float)Math.floor(v);
   }

   /** Stable pseudo-random value in [0,1) for particle i, channel k. */
   private static float rnd(int i, float k) {
      double v = Math.sin(i * 12.9898 + k * 78.233) * 43758.5453;
      return (float)(v - Math.floor(v));
   }
}
