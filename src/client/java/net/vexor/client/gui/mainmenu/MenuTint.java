package net.vexor.client.gui.mainmenu;

import imgui.ImDrawData;
import imgui.ImDrawList;
import net.vexor.client.config.ThemeStore;
import net.vexor.client.gui.ThemeTint;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.lwjgl.system.MemoryUtil;

/**
 * Recolours the main menu to the client accent (Theme -> Accent). Every saturated colour gets the accent hue, greys and
 * white stay as they are, so the whole start screen follows the colour picked in the click GUI.
 *
 * Vertex colours are recoloured in place in the ImGui draw lists after the menu has drawn (one pass, no change to the
 * menu drawing code); textures are recoloured once when they are loaded (see MenuTextures).
 */
@Environment(EnvType.CLIENT)
public final class MenuTint {
   // ImDrawList (imgui 1.90): ImVector CmdBuffer @0, IdxBuffer @16, VtxBuffer @32 {int Size; int Capacity; T* Data}
   private static final long VTX_SIZE = 32L;
   private static final long VTX_CAP = 36L;
   private static final long VTX_DATA = 40L;
   private static final int VERT_BYTES = 20;
   private static final int VERT_COL = 16;
   private static final int PROBE = 0x01ABCDEF;
   private static int state; // 0 = unchecked, 1 = layout verified, -1 = disabled
   private static int accentArgb = 0xFFF2C14E;
   private static float accentHue = 43.0F;
   private static float accentSat = 0.68F;

   private MenuTint() {
   }

   /** Called once per menu frame, before drawing. */
   public static void refresh() {
      int argb;
      try {
         argb = ThemeTint.accent(ThemeStore.get().accent.argbWithAlpha(255));
      } catch (Throwable t) {
         argb = 0xFFF2C14E;
      }

      if (argb != accentArgb) {
         accentArgb = argb;
         float[] hsv = hsv(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF);
         accentHue = hsv[0];
         accentSat = hsv[1];
      }
   }

   public static int accentArgb() {
      return accentArgb;
   }

   /** ARGB in, ARGB out. */
   public static int argb(int c) {
      int a = c >>> 24;
      int[] rgb = shift(c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF);
      return a << 24 | rgb[0] << 16 | rgb[1] << 8 | rgb[2];
   }

   /** Remembers where the menu starts writing in a draw list; returns -1 if tinting is unavailable. */
   public static int mark(ImDrawList dl) {
      if (state < 0 || dl == null || dl.ptr == 0L) {
         return -1;
      }

      if (state == 0) {
         state = verify(dl) ? 1 : -1;
         if (state < 0) {
            return -1;
         }
      }

      return MemoryUtil.memGetInt(dl.ptr + VTX_SIZE);
   }

   /** Recolours every vertex the menu wrote since {@link #mark}. */
   public static void apply(ImDrawList dl, int from) {
      if (state <= 0 || from < 0 || dl == null || dl.ptr == 0L) {
         return;
      }

      int size = MemoryUtil.memGetInt(dl.ptr + VTX_SIZE);
      int cap = MemoryUtil.memGetInt(dl.ptr + VTX_CAP);
      long data = MemoryUtil.memGetAddress(dl.ptr + VTX_DATA);
      if (data == 0L || size < from || size > cap) {
         return;
      }

      for (int i = from; i < size; i++) {
         long at = data + (long)i * VERT_BYTES + VERT_COL;
         int abgr = MemoryUtil.memGetInt(at);
         int r = abgr & 0xFF;
         int g = abgr >> 8 & 0xFF;
         int b = abgr >> 16 & 0xFF;
         int[] rgb = shift(r, g, b);
         if (rgb[0] != r || rgb[1] != g || rgb[2] != b) {
            MemoryUtil.memPutInt(at, abgr & 0xFF000000 | rgb[2] << 16 | rgb[1] << 8 | rgb[0]);
         }
      }
   }

   /** Texture pixels (ARGB), recoloured in place. */
   static int[] pixels(int[] argb) {
      for (int i = 0; i < argb.length; i++) {
         int c = argb[i];
         if (c >>> 24 != 0) {
            argb[i] = argb(c);
         }
      }

      return argb;
   }

   static String key() {
      return Integer.toHexString(accentArgb);
   }

   private static boolean verify(ImDrawList dl) {
      try {
         if (ImDrawData.sizeOfImDrawVert() != VERT_BYTES) {
            return false;
         }

         // Off-screen, nearly invisible probe quad; its last vertex must carry the probe colour where we expect it.
         dl.addRectFilled(-20.0F, -20.0F, -19.0F, -19.0F, PROBE);
         int size = MemoryUtil.memGetInt(dl.ptr + VTX_SIZE);
         int cap = MemoryUtil.memGetInt(dl.ptr + VTX_CAP);
         long data = MemoryUtil.memGetAddress(dl.ptr + VTX_DATA);
         if (size <= 0 || size > cap || cap > 1 << 26 || data == 0L) {
            return false;
         }

         return MemoryUtil.memGetInt(data + (long)(size - 1) * VERT_BYTES + VERT_COL) == PROBE;
      } catch (Throwable t) {
         return false;
      }
   }

   private static int[] shift(int r, int g, int b) {
      int max = Math.max(r, Math.max(g, b));
      int min = Math.min(r, Math.min(g, b));
      if (max == 0 || max - min < 0.12F * max) {
         return new int[]{r, g, b};
      }

      float s = (max - min) / (float)max;
      float v = max / 255.0F;
      float ns = accentSat < 0.08F ? 0.0F : Math.min(1.0F, s * Math.min(1.25F, 0.35F + accentSat));
      return rgb(accentHue, ns, v);
   }

   private static float[] hsv(int r, int g, int b) {
      int max = Math.max(r, Math.max(g, b));
      int min = Math.min(r, Math.min(g, b));
      float d = max - min;
      float h = 0.0F;
      if (d > 0.0F) {
         if (max == r) {
            h = 60.0F * ((g - b) / d);
         } else if (max == g) {
            h = 60.0F * ((b - r) / d + 2.0F);
         } else {
            h = 60.0F * ((r - g) / d + 4.0F);
         }
      }

      if (h < 0.0F) {
         h += 360.0F;
      }

      return new float[]{h, max == 0 ? 0.0F : d / max, max / 255.0F};
   }

   private static int[] rgb(float h, float s, float v) {
      float c = v * s;
      float x = c * (1.0F - Math.abs(h / 60.0F % 2.0F - 1.0F));
      float m = v - c;
      float r;
      float g;
      float b;
      if (h < 60.0F) {
         r = c; g = x; b = 0.0F;
      } else if (h < 120.0F) {
         r = x; g = c; b = 0.0F;
      } else if (h < 180.0F) {
         r = 0.0F; g = c; b = x;
      } else if (h < 240.0F) {
         r = 0.0F; g = x; b = c;
      } else if (h < 300.0F) {
         r = x; g = 0.0F; b = c;
      } else {
         r = c; g = 0.0F; b = x;
      }

      return new int[]{clamp((r + m) * 255.0F), clamp((g + m) * 255.0F), clamp((b + m) * 255.0F)};
   }

   private static int clamp(float f) {
      return Math.max(0, Math.min(255, Math.round(f)));
   }
}
