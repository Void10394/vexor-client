package com.vexor.phone.gfx;

import com.mojang.renderpearl.api.GpuFormat;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.lwjgl.system.MemoryUtil;

/**
 * Schrift und Symbole. Jedes Zeichen wird in genau der gebrauchten Groesse gerastert und in einem gemeinsamen Bild abgelegt.
 * Fehlt ein Zeichen in unserer Schrift (Kyrillisch, Chinesisch, Smileys), springt eine Schrift des Systems ein.
 */
public final class Type {
   public enum Face {
      TEXT("geist-medium"), BOLD("geist-semibold"), CLOCK("manrope-bold"), PIXEL("jersey10-regular");

      final String file;
      Font font;

      Face(String file) {
         this.file = file;
      }
   }

   /** Ausschnitt im gemeinsamen Bild, Masse in gerasterten Punkten. */
   static final class Cell {
      float u0;
      float v0;
      float u1;
      float v1;
      float x;
      float y;
      float w;
      float h;
   }

   static final int SIZE = 2048;
   private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);
   private static final String[] SYSTEM = {"Segoe UI", "Segoe UI Symbol", "Segoe UI Emoji", "Malgun Gothic", "Yu Gothic UI", "Microsoft YaHei UI", "Dialog"};
   private static final Long2ObjectOpenHashMap<Cell> CELLS = new Long2ObjectOpenHashMap<>();
   private static final Long2FloatOpenHashMap ADVANCE = new Long2FloatOpenHashMap();
   private static final Map<String, List<String>> WRAPPED = new LinkedHashMap<>(64, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<String, List<String>> eldest) {
         return this.size() > 400;
      }
   };
   private static final Font[] FALLBACK = new Font[SYSTEM.length];
   private static Tex atlas;
   private static int penX;
   private static int penY;
   private static int row;
   private static boolean full;

   static {
      ADVANCE.defaultReturnValue(-1.0F);
   }

   private Type() {
   }

   /** Liest die Schriften; darf auf einem Hintergrundfaden laufen. */
   public static synchronized void load() {
      for (Face face : Face.values()) {
         if (face.font == null) {
            try (InputStream in = Type.class.getResourceAsStream("/assets/vexor/fonts/" + face.file + ".ttf")) {
               face.font = Font.createFont(Font.TRUETYPE_FONT, in);
            } catch (Exception e) {
               face.font = new Font("SansSerif", face == Face.TEXT ? Font.PLAIN : Font.BOLD, 1);
            }
         }
      }

      if (FALLBACK[0] == null) {
         for (int i = 0; i < SYSTEM.length; i++) {
            FALLBACK[i] = new Font(SYSTEM[i], Font.PLAIN, 1);
         }
      }
   }

   private static Font fontFor(Face face, int codepoint) {
      if (face.font == null) {
         load();
      }

      if (face.font.canDisplay(codepoint)) {
         return face.font;
      }

      for (Font f : FALLBACK) {
         if (f.canDisplay(codepoint)) {
            return f;
         }
      }

      return face.font;
   }

   private static GlyphVector outline(Face face, int codepoint, float size) {
      return fontFor(face, codepoint).deriveFont(size).createGlyphVector(CONTEXT, Character.toChars(codepoint));
   }

   /** Vorschub bei Schriftgroesse 1. */
   private static float advance(Face face, int codepoint) {
      long key = (long)face.ordinal() << 32 | codepoint;
      float a = ADVANCE.get(key);
      if (a < 0.0F) {
         a = codepoint == 0xFE0F || codepoint == 0x200D ? 0.0F : outline(face, codepoint, 100.0F).getGlyphMetrics(0).getAdvanceX() / 100.0F;
         ADVANCE.put(key, a);
      }

      return a;
   }

   static float advance(Face face, int codepoint, float size) {
      return advance(face, codepoint) * size;
   }

   public static float width(Face face, float size, String s) {
      float w = 0.0F;

      for (int i = 0; i < s.length(); ) {
         int cp = s.codePointAt(i);
         w += advance(face, cp);
         i += Character.charCount(cp);
      }

      return w * size;
   }

   /** Kuerzt mit Auslassungspunkten auf die Breite. */
   public static String fit(Face face, float size, String s, float max) {
      if (width(face, size, s) <= max) {
         return s;
      }

      float dots = advance(face, '…') * size;
      float w = 0.0F;
      int i = 0;

      while (i < s.length()) {
         int cp = s.codePointAt(i);
         float a = advance(face, cp) * size;
         if (w + a + dots > max) {
            break;
         }

         w += a;
         i += Character.charCount(cp);
      }

      return s.substring(0, i).stripTrailing() + "…";
   }

   /** Bricht an Leerzeichen um, lange Woerter notfalls mittendrin. */
   public static List<String> wrap(Face face, float size, String s, float max) {
      String key = face.ordinal() + "|" + size + "|" + (int)(max * 4.0F) + "|" + s;
      List<String> cached = WRAPPED.get(key);
      if (cached != null) {
         return cached;
      }

      List<String> lines = new ArrayList<>();

      for (String part : s.split("\n", -1)) {
         StringBuilder line = new StringBuilder();
         float w = 0.0F;
         int lastSpace = -1;

         for (int i = 0; i < part.length(); ) {
            int cp = part.codePointAt(i);
            float a = advance(face, cp) * size;
            if (w + a > max && !line.isEmpty()) {
               if (cp == ' ') {
                  lines.add(line.toString());
                  line.setLength(0);
                  w = 0.0F;
                  lastSpace = -1;
                  i += 1;
                  continue;
               }

               String rest = "";
               if (lastSpace > 0) {
                  rest = line.substring(lastSpace + 1);
                  line.setLength(lastSpace);
               }

               lines.add(line.toString());
               line.setLength(0);
               line.append(rest);
               w = width(face, size, rest);
               lastSpace = -1;
            }

            if (cp == ' ') {
               lastSpace = line.length();
            }

            line.appendCodePoint(cp);
            w += a;
            i += Character.charCount(cp);
         }

         lines.add(line.toString());
      }

      WRAPPED.put(key, lines);
      return lines;
   }

   // ------------------------------------------------------------ Gemeinsames Bild

   static Tex atlas() {
      if (atlas == null) {
         atlas = Tex.image("glyphs", SIZE, SIZE, true, GpuFormat.R8_UNORM);
         wipe();
      }

      return atlas;
   }

   private static void wipe() {
      ByteBuffer zero = MemoryUtil.memCalloc(SIZE * SIZE);
      atlas.write(zero, 0, 0, SIZE, SIZE);
      MemoryUtil.memFree(zero);
   }

   /** Vor jedem Bild: ist kein Platz mehr, beginnt das Sammelbild von vorn. */
   static void beginFrame() {
      if (full) {
         full = false;
         CELLS.clear();
         penX = 0;
         penY = 0;
         row = 0;
         if (atlas != null) {
            wipe();
         }
      }
   }

   static Cell glyph(Face face, int codepoint, int px) {
      long key = (long)face.ordinal() << 48 | (long)px << 32 | codepoint;
      Cell cell = CELLS.get(key);
      if (cell == null) {
         cell = rasterize(outline(face, codepoint, px).getOutline());
         CELLS.put(key, cell);
      }

      return cell;
   }

   /** Symbol aus {@link Icon}, gezeichnet in ein Feld von 24 x 24 Einheiten. */
   static Cell icon(Icon icon, int px) {
      long key = 1L << 62 | (long)px << 32 | icon.ordinal();
      Cell cell = CELLS.get(key);
      if (cell == null) {
         float s = px / 24.0F;
         cell = rasterize(AffineTransform.getScaleInstance(s, s).createTransformedShape(icon.shape()));
         CELLS.put(key, cell);
      }

      return cell;
   }

   private static Cell rasterize(Shape shape) {
      Rectangle2D b = shape.getBounds2D();
      Cell cell = new Cell();
      if (b.isEmpty()) {
         return cell;
      }

      int x0 = (int)Math.floor(b.getMinX()) - 1;
      int y0 = (int)Math.floor(b.getMinY()) - 1;
      // Breite durch vier teilbar: so passen die Zeilen auf jeder Grafikkarte ohne Luecken aneinander.
      int w = (int)Math.ceil(b.getMaxX()) + 1 - x0 + 3 & ~3;
      int h = (int)Math.ceil(b.getMaxY()) + 1 - y0;
      if (w > SIZE || h > SIZE) {
         return cell;
      }

      if (penX + w > SIZE) {
         penX = 0;
         penY += row;
         row = 0;
      }

      if (penY + h > SIZE) {
         full = true;
         return cell;
      }

      BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
      Graphics2D g = image.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      g.setColor(Color.WHITE);
      g.translate(-x0, -y0);
      g.fill(shape);
      g.dispose();
      byte[] data = ((DataBufferByte)image.getRaster().getDataBuffer()).getData();
      ByteBuffer buffer = MemoryUtil.memAlloc(data.length);
      buffer.put(data).flip();
      atlas().write(buffer, penX, penY, w, h);
      MemoryUtil.memFree(buffer);
      cell.x = x0;
      cell.y = y0;
      cell.w = w;
      cell.h = h;
      cell.u0 = penX / (float)SIZE;
      cell.v0 = penY / (float)SIZE;
      cell.u1 = (penX + w) / (float)SIZE;
      cell.v1 = (penY + h) / (float)SIZE;
      penX += w;
      row = Math.max(row, h);
      return cell;
   }
}
