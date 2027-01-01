package com.vexor.phone.ui;

import com.vexor.phone.gfx.Canvas;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Seiten einer App als Stapel: eine neue schiebt sich von rechts herein, Zurueck schiebt sie wieder hinaus. */
public final class Nav<P> {
   private final List<P> stack = new ArrayList<>();
   private P old;
   private boolean backwards;
   private final Spring way = new Spring(1.0F);

   public Nav(P first) {
      this.stack.add(first);
   }

   public P top() {
      return this.stack.get(this.stack.size() - 1);
   }

   public int depth() {
      return this.stack.size();
   }

   public void push(P page) {
      this.old = this.top();
      this.stack.add(page);
      this.backwards = false;
      this.way.jump(0.0F);
   }

   /** Legt eine Seite ohne Bewegung oben auf. */
   public void lay(P page) {
      this.stack.add(page);
      this.old = null;
      this.way.jump(1.0F);
   }

   /** @return false, wenn schon die erste Seite offen ist */
   public boolean pop() {
      if (this.stack.size() < 2) {
         return false;
      }

      this.old = this.stack.remove(this.stack.size() - 1);
      this.backwards = true;
      this.way.jump(0.0F);
      return true;
   }

   /** Springt ohne Bewegung auf eine einzelne Seite. */
   public void reset(P page) {
      this.stack.clear();
      this.stack.add(page);
      this.old = null;
      this.way.jump(1.0F);
   }

   public void draw(Ui ui, Consumer<P> painter) {
      this.way.step(1.0F, 17.0F, ui.dt);
      if (this.old == null || this.way.pos > 0.998F) {
         this.old = null;
         painter.accept(this.top());
         return;
      }

      Canvas c = ui.c;
      float w = ui.width();
      float h = ui.height();
      boolean was = ui.passive;
      P top = this.top();
      P under = this.backwards ? top : this.old;
      P over = this.backwards ? this.old : top;
      // 0 = die obere Seite deckt alles, 1 = sie ist ganz draussen
      float k = this.backwards ? this.way.pos : 1.0F - this.way.pos;
      c.push();
      c.translate(-w * 0.28F * (1.0F - k), 0.0F);
      ui.passive = was || under != top;
      painter.accept(under);
      c.pop();
      c.rect(0.0F, 0.0F, w, h, 0.0F, Look.alpha(0xFF000000, 0.34F * (1.0F - k)));
      c.push();
      c.translate(w * k, 0.0F);
      c.shadow(0.0F, 0.0F, w, h, 0.0F, 26.0F, 0x80000000);
      ui.passive = was || over != top;
      painter.accept(over);
      c.pop();
      ui.passive = was;
   }
}
