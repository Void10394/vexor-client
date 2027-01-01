package com.vexor.vk;

import imgui.ImDrawList;
import java.util.Arrays;
import org.lwjgl.system.MemoryUtil;

/**
 * Viele duenne Linien fuer die ImGui-Oberflaeche.
 *
 * Die Muster im Hintergrund der HUD-Felder bestehen aus Hunderten kurzer Linien. Einzeln an ImGui gegeben kostet jede
 * davon einen Sprung in die native Bibliothek. Hier werden sie gesammelt; in der Zeichenliste steht an ihrer Stelle nur
 * eine einzige Platzhalter-Linie mit einer eigenen Texturnummer. {@link VkImGui} setzt beim Aufzeichnen dort die
 * gesammelten Linien ein, mit denselben Eckpunkten, die ImGui dafuer berechnet haette.
 *
 * Die Muster wandern nur wenige Pixel pro Sekunde. Bleibt ein Feld, wo es ist, gelten seine fertigen Eckpunkte deshalb
 * fuer {@link #HOLD_NANOS} weiter, statt bei jedem Aufbau der Oberflaeche neu gerechnet zu werden.
 */
public final class VkLines {
   /** Texturnummern ab hier sind Platzhalter, echte Nummern bleiben weit darunter. */
   private static final int MARK = 0x5EC70000;
   private static final int MAX_BATCHES = 0x4000;
   private static final long HOLD_NANOS = 33000000L;
   /** Ein Feld je Muster, in der Reihenfolge, in der die Oberflaeche sie zeichnet; bleibt ueber die Aufbauten hinweg bestehen. */
   private static Batch[] slots = new Batch[16];
   private static int batches;
   private static int lines;

   private VkLines() {
   }

   /** Vor jedem Neuaufbau der Oberflaeche. */
   public static void reset() {
      lines = 0;
      batches = 0;
   }

   /**
    * Beginnt ein Muster.
    *
    * @param moving false, wenn sich das Muster von selbst nicht aendert
    * @param key    alles, wovon die Linien ausser der Zeit abhaengen
    * @return true, wenn die Linien vom letzten Mal noch gelten; dann nur noch {@link #flush} aufrufen
    */
   public static boolean begin(String pattern, boolean moving, float... key) {
      Batch batch = open();
      long now = System.nanoTime();
      if (batch.pattern != null && batch.pattern.equals(pattern) && (!moving || now - batch.at < HOLD_NANOS) && Arrays.equals(batch.key, key)) {
         return true;
      }

      batch.pattern = pattern;
      batch.key = key;
      batch.at = now;
      batch.count = 0;
      batch.meshed = false;
      return false;
   }

   private static Batch open() {
      if (batches >= slots.length) {
         slots = Arrays.copyOf(slots, slots.length * 2);
      }

      Batch batch = slots[batches];
      if (batch == null) {
         batch = slots[batches] = new Batch();
      }

      return batch;
   }

   /** @param color Farbe im Format von ImGui, die Deckkraft des Stils ist schon eingerechnet */
   public static void add(float x0, float y0, float x1, float y1, int color) {
      Batch batch = slots[batches];
      int at = batch.count;
      if (at == batch.colors.length) {
         batch.colors = Arrays.copyOf(batch.colors, at * 2);
         batch.ends = Arrays.copyOf(batch.ends, at * 8);
      }

      float[] e = batch.ends;
      int p = at * 4;
      e[p] = x0;
      e[p + 1] = y0;
      e[p + 2] = x1;
      e[p + 3] = y1;
      batch.colors[at] = color;
      batch.count = at + 1;
   }

   /** Setzt die Linien des begonnenen Musters an dieser Stelle in die Zeichenliste. */
   public static void flush(ImDrawList dl) {
      int count = slots[batches].count;
      if (count > 0 && batches < MAX_BATCHES) {
         dl.pushTextureID(MARK + batches);
         dl.addLine(0.0F, 0.0F, 8.0F, 0.0F, -1, 1.0F);
         dl.popTextureID();
         lines += count;
      }

      batches++;
   }

   static int total() {
      return lines;
   }

   /** Nummer des Platzhalters oder -1, wenn es eine echte Textur ist. */
   static int batch(int texture) {
      int batch = texture - MARK;
      return batch >= 0 && batch < batches ? batch : -1;
   }

   static int count(int batch) {
      return slots[batch].count;
   }

   /**
    * Schreibt die Linien eines Platzhalters: 4 Eckpunkte und 6 Indizes je Linie, wie ImGui eine 1 Pixel breite,
    * geglaettete Linie ueber seine Linientextur zeichnet.
    *
    * @param sample   erster Eckpunkt der Platzhalter-Linie, liefert die Texturkoordinaten beider Raender
    * @param first    Nummer des ersten neuen Eckpunkts
    */
   static void write(int batch, long sample, boolean textured, long vertexTo, long indexTo, int first) {
      Batch b = slots[batch];
      b.mesh(sample, textured);
      MemoryUtil.memCopy(b.memory, vertexTo, (long)b.count * Batch.LINE_BYTES);
      long x = indexTo;
      int n = first;

      for (int i = 0; i < b.count; i++) {
         MemoryUtil.memPutInt(x, n);
         MemoryUtil.memPutInt(x + 4L, n + 1);
         MemoryUtil.memPutInt(x + 8L, n + 2);
         MemoryUtil.memPutInt(x + 12L, n + 2);
         MemoryUtil.memPutInt(x + 16L, n + 1);
         MemoryUtil.memPutInt(x + 20L, n + 3);
         x += 24L;
         n += 4;
      }
   }

   private static final class Batch {
      private static final int LINE_BYTES = 4 * VkImGui.VERTEX_BYTES;
      private String pattern;
      private float[] key;
      private long at;
      private float[] ends = new float[1024];
      private int[] colors = new int[256];
      private int count;
      /** Fertige Eckpunkte fuer die angegebenen Texturkoordinaten. */
      private long memory;
      private int capacity;
      private boolean meshed;
      private boolean meshTextured;
      private long meshEdge0;
      private long meshEdge1;

      private void mesh(long sample, boolean textured) {
         long edge0 = MemoryUtil.memGetLong(sample + 8L);
         long edge1 = textured ? MemoryUtil.memGetLong(sample + VkImGui.VERTEX_BYTES + 8L) : edge0;
         if (this.meshed && this.meshTextured == textured && this.meshEdge0 == edge0 && this.meshEdge1 == edge1) {
            return;
         }

         if (this.capacity < this.count) {
            this.capacity = this.colors.length;
            this.memory = MemoryUtil.nmemReallocChecked(this.memory, (long)this.capacity * LINE_BYTES);
         }

         float half = textured ? 1.5F : 0.5F;
         float[] e = this.ends;
         long v = this.memory;

         for (int i = 0; i < this.count; i++) {
            int p = i * 4;
            float x0 = e[p] + 0.5F;
            float y0 = e[p + 1] + 0.5F;
            float x1 = e[p + 2] + 0.5F;
            float y1 = e[p + 3] + 0.5F;
            float dx = x1 - x0;
            float dy = y1 - y0;
            float squared = dx * dx + dy * dy;
            float scale = squared > 0.0F ? half / (float)Math.sqrt(squared) : half;
            float nx = dy * scale;
            float ny = -dx * scale;
            int color = this.colors[i];
            v = corner(v, x0 + nx, y0 + ny, edge0, color);
            v = corner(v, x0 - nx, y0 - ny, edge1, color);
            v = corner(v, x1 + nx, y1 + ny, edge0, color);
            v = corner(v, x1 - nx, y1 - ny, edge1, color);
         }

         this.meshed = true;
         this.meshTextured = textured;
         this.meshEdge0 = edge0;
         this.meshEdge1 = edge1;
      }

      private static long corner(long to, float x, float y, long uv, int color) {
         MemoryUtil.memPutFloat(to, x);
         MemoryUtil.memPutFloat(to + 4L, y);
         MemoryUtil.memPutLong(to + 8L, uv);
         MemoryUtil.memPutInt(to + 16L, color);
         return to + VkImGui.VERTEX_BYTES;
      }
   }
}