package com.vexor.phone.gfx;

import com.vexor.phone.Data;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.lwjgl.system.MemoryUtil;

/**
 * Bogen mit allen selbst gemalten Figuren eines Spiels. Er entsteht einmal im Hintergrund und liegt danach als ein einziges Bild
 * auf der Grafikkarte: so braucht ein ganzes Spielfeld nur wenige Zeichenbefehle.
 */
public final class Sheet {
   private static final int PAD = 3;
   private final String label;
   private final int side;
   private final float scale;
   private final Consumer<Sheet> painter;
   private final AtomicReference<ByteBuffer> done = new AtomicReference<>();
   private final float[][] places = new float[320][];
   private boolean asked;
   private Tex tex;
   private BufferedImage image;
   private int nextX = PAD;
   private int nextY = PAD;
   private int rowHeight;

   /** @param scale Bildpunkte je Punkt */
   public Sheet(String label, int side, float scale, Consumer<Sheet> painter) {
      this.label = label;
      this.side = side;
      this.scale = scale;
      this.painter = painter;
   }

   /** Beim Malen: legt eine Figur der Groesse w x h Punkte unter dieser Nummer ab. */
   public void put(int id, float w, float h, Consumer<Pen> how) {
      int pw = (int)Math.ceil(w * this.scale);
      int ph = (int)Math.ceil(h * this.scale);
      if (this.nextX + pw + PAD > this.side) {
         this.nextX = PAD;
         this.nextY += this.rowHeight + PAD;
         this.rowHeight = 0;
      }

      if (this.nextY + ph + PAD > this.side) {
         throw new IllegalStateException("Bogen " + this.label + " ist voll bei " + id);
      }

      Graphics2D g = this.image.createGraphics();
      g.setClip(this.nextX, this.nextY, pw, ph);
      g.translate(this.nextX, this.nextY);
      g.scale(this.scale, this.scale);
      how.accept(new Pen(g, w, h));
      g.dispose();
      float s = this.side;
      this.places[id] = new float[]{this.nextX / s, this.nextY / s, (this.nextX + pw) / s, (this.nextY + ph) / s, w, h};
      this.nextX += pw + PAD;
      this.rowHeight = Math.max(this.rowHeight, ph);
   }

   /** Ist der Bogen da? Der erste Aufruf laesst ihn malen. */
   public boolean ready() {
      if (!this.asked) {
         this.asked = true;
         Pictures.background(() -> {
            try {
               long from = System.nanoTime();
               this.image = new BufferedImage(this.side, this.side, BufferedImage.TYPE_INT_ARGB_PRE);
               this.painter.accept(this);
               int[] argb = ((DataBufferInt)this.image.getRaster().getDataBuffer()).getData();
               ByteBuffer out = MemoryUtil.memAlloc(argb.length * 4);
               long at = MemoryUtil.memAddress(out);
               for (int p : argb) {
                  MemoryUtil.memPutInt(at, p & 0xFF00FF00 | p >> 16 & 255 | (p & 255) << 16);
                  at += 4L;
               }

               this.image = null;
               this.done.set(out);
               Data.LOG.info("[Vexor] Handy: Figuren {} in {} ms, {} von {} Zeilen", this.label, (System.nanoTime() - from) / 1_000_000L, this.nextY + this.rowHeight, this.side);
            } catch (Throwable e) {
               this.image = null;
               Data.LOG.warn("[Vexor] Handy: Figuren {} fehlen: {}", this.label, e.toString());
            }
         });
      }

      ByteBuffer now = this.done.getAndSet(null);
      if (now != null) {
         this.tex = Tex.pixels(this.label, this.side, this.side, now, true);
         MemoryUtil.memFree(now);
      }

      return this.tex != null;
   }

   /** Mittig um cx/cy, in der gemalten Groesse mal {@code by}. */
   public void draw(Canvas c, int id, float cx, float cy, float by, int color) {
      float[] p = this.places[id];
      if (this.tex != null && p != null) {
         float w = p[4] * by;
         float h = p[5] * by;
         c.layer(this.tex, cx - w * 0.5F, cy - h * 0.5F, w, h, 0.0F, p[0], p[1], p[2], p[3], color);
      }
   }

   public void draw(Canvas c, int id, float cx, float cy, float by) {
      this.draw(c, id, cx, cy, by, -1);
   }

   /** Wie {@link #draw}, um seine Mitte gedreht. */
   public void turned(Canvas c, int id, float cx, float cy, float by, float degrees, int color) {
      c.push();
      c.rotate(degrees, cx, cy);
      this.draw(c, id, cx, cy, by, color);
      c.pop();
   }

   /** Wie {@link #draw}; gemalt wird nach rechts schauend, auf Wunsch gespiegelt. */
   public void facing(Canvas c, int id, float cx, float cy, float by, boolean left, int color) {
      float[] p = this.places[id];
      if (!left || this.tex == null || p == null) {
         this.draw(c, id, cx, cy, by, color);
         return;
      }

      float w = p[4] * by;
      float h = p[5] * by;
      c.layer(this.tex, cx - w * 0.5F, cy - h * 0.5F, w, h, 0.0F, p[2], p[1], p[0], p[3], color);
   }

   public float width(int id) {
      return this.places[id] == null ? 0.0F : this.places[id][4];
   }

   public float height(int id) {
      return this.places[id] == null ? 0.0F : this.places[id][5];
   }

   /** Stift fuer eine Figur; 0/0 ist ihre linke obere Ecke. */
   public static final class Pen {
      public final Graphics2D g;
      public final float w;
      public final float h;

      Pen(Graphics2D g, float w, float h) {
         this.g = g;
         this.w = w;
         this.h = h;
         g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
         g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
         g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      }

      public Shape circle(double cx, double cy, double r) {
         return new Ellipse2D.Double(cx - r, cy - r, r * 2.0, r * 2.0);
      }

      public Shape oval(double cx, double cy, double rx, double ry) {
         return new Ellipse2D.Double(cx - rx, cy - ry, rx * 2.0, ry * 2.0);
      }

      public Shape box(double x, double y, double w, double h) {
         return new Rectangle2D.Double(x, y, w, h);
      }

      public Shape round(double x, double y, double w, double h, double r) {
         return new RoundRectangle2D.Double(x, y, w, h, r * 2.0, r * 2.0);
      }

      /** Vieleck aus x, y, x, y ... */
      public Shape poly(double... p) {
         Path2D.Double path = new Path2D.Double();
         path.moveTo(p[0], p[1]);
         for (int i = 2; i < p.length; i += 2) {
            path.lineTo(p[i], p[i + 1]);
         }

         path.closePath();
         return path;
      }

      /** Weiche geschlossene Form durch alle Punkte. */
      public Shape blob(double... p) {
         int n = p.length / 2;
         Path2D.Double path = new Path2D.Double();
         path.moveTo(p[0], p[1]);
         for (int i = 0; i < n; i++) {
            int a = (i + n - 1) % n;
            int b = (i + 1) % n;
            int d = (i + 2) % n;
            path.curveTo(
               p[i * 2] + (p[b * 2] - p[a * 2]) / 6.0, p[i * 2 + 1] + (p[b * 2 + 1] - p[a * 2 + 1]) / 6.0,
               p[b * 2] - (p[d * 2] - p[i * 2]) / 6.0, p[b * 2 + 1] - (p[d * 2 + 1] - p[i * 2 + 1]) / 6.0,
               p[b * 2], p[b * 2 + 1]
            );
         }

         path.closePath();
         return path;
      }

      /** Linie durch alle Punkte, gerundet. */
      public Shape line(double width, double... p) {
         Path2D.Double path = new Path2D.Double();
         path.moveTo(p[0], p[1]);
         if (p.length == 6) {
            path.quadTo(p[2], p[3], p[4], p[5]);
         } else {
            for (int i = 2; i < p.length; i += 2) {
               path.lineTo(p[i], p[i + 1]);
            }
         }

         return new BasicStroke((float)width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(path);
      }

      public Shape turn(Shape s, double degrees, double cx, double cy) {
         return AffineTransform.getRotateInstance(Math.toRadians(degrees), cx, cy).createTransformedShape(s);
      }

      /** An der senkrechten Achse x gespiegelt. */
      public Shape mirror(Shape s, double x) {
         return new AffineTransform(-1.0, 0.0, 0.0, 1.0, 2.0 * x, 0.0).createTransformedShape(s);
      }

      public Area join(Shape... all) {
         Area a = new Area();
         for (Shape s : all) {
            a.add(new Area(s));
         }

         return a;
      }

      public Area cut(Shape from, Shape what) {
         Area a = new Area(from);
         a.subtract(new Area(what));
         return a;
      }

      public Area both(Shape a, Shape b) {
         Area out = new Area(a);
         out.intersect(new Area(b));
         return out;
      }

      public void fill(Shape s, int color) {
         this.g.setColor(new Color(color, true));
         this.g.fill(s);
      }

      public void fill(Shape s, int top, int bottom) {
         Rectangle2D r = s.getBounds2D();
         this.g.setPaint(new GradientPaint(0.0F, (float)r.getMinY(), new Color(top, true), 0.0F, (float)r.getMaxY() + 0.01F, new Color(bottom, true)));
         this.g.fill(s);
      }

      /** Rundlich beleuchtet: hell links oben, dunkel rechts unten. */
      public void ball(Shape s, int light, int dark) {
         Rectangle2D r = s.getBounds2D();
         float reach = (float)Math.max(r.getWidth(), r.getHeight()) * 0.85F;
         this.g.setPaint(new RadialGradientPaint((float)(r.getMinX() + r.getWidth() * 0.36), (float)(r.getMinY() + r.getHeight() * 0.28), Math.max(0.1F, reach),
            new float[]{0.0F, 1.0F}, new Color[]{new Color(light, true), new Color(dark, true)}));
         this.g.fill(s);
      }

      public void glow(double cx, double cy, double r, int color) {
         this.g.setPaint(new RadialGradientPaint((float)cx, (float)cy, (float)r, new float[]{0.0F, 1.0F}, new Color[]{new Color(color, true), new Color(color & 0xFFFFFF, true)}));
         this.g.fill(this.circle(cx, cy, r));
      }

      public void edge(Shape s, double width, int color) {
         this.g.setColor(new Color(color, true));
         this.g.setStroke(new BasicStroke((float)width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
         this.g.draw(s);
      }

      /** Leuchtendes Auge: so schauen alle Wesen in den Spielen des Handys. */
      public void eye(double cx, double cy, double r, int color) {
         this.glow(cx, cy, r * 2.4, color & 0xFFFFFF | 0x66000000);
         this.fill(this.oval(cx, cy, r * 0.8, r), color);
         this.fill(this.circle(cx - r * 0.2, cy - r * 0.35, r * 0.32), 0xE6FFFFFF);
      }
   }
}
