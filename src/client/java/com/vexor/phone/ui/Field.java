package com.vexor.phone.ui;

import com.vexor.phone.gfx.Type;
import java.util.function.IntPredicate;

/** Eingabefeld: Text, Schreibmarke und Regeln. Gezeichnet wird es von {@link Ui#field}. */
public final class Field {
   public String hint;
   public final int max;
   public boolean secret;
   /** Was die Eingabetaste ausloest; null = Tastatur schliessen. */
   public Runnable enter;
   /** Wohin die Tabulatortaste springt. */
   public Field next;
   IntPredicate allowed = cp -> cp >= 32;
   private String text = "";
   private int caret;
   private boolean all;
   float shift;
   boolean many;
   /** Zeilen, wie sie zuletzt gezeichnet wurden: je Anfang und Ende. */
   int[] rows = {0, 0};
   float size = 16.0F;

   public Field(String hint, int max) {
      this.hint = hint;
      this.max = max;
   }

   public Field secret() {
      this.secret = true;
      return this;
   }

   /** Mehrere Zeilen; gezeichnet wird es dann von {@link Ui#area}. */
   public Field many() {
      this.many = true;
      this.allowed = cp -> cp >= 32 || cp == '\n';
      return this;
   }

   public Field only(IntPredicate allowed) {
      this.allowed = allowed;
      return this;
   }

   public Field onEnter(Runnable run) {
      this.enter = run;
      return this;
   }

   public String text() {
      return this.text;
   }

   public int caret() {
      return this.caret;
   }

   public boolean all() {
      return this.all && !this.text.isEmpty();
   }

   public void set(String s) {
      this.text = s == null ? "" : s;
      this.caret = this.text.length();
      this.all = false;
   }

   public String take() {
      String s = this.text;
      this.set("");
      return s;
   }

   public void caret(int at) {
      this.caret = Math.max(0, Math.min(this.text.length(), at));
      this.all = false;
   }

   public void selectAll() {
      this.all = true;
      this.caret = this.text.length();
   }

   public void insert(String s) {
      if (this.all()) {
         this.set("");
      }

      StringBuilder add = new StringBuilder();
      s.codePoints().forEach(cp -> {
         if (this.allowed.test(cp) && this.text.length() + add.length() + Character.charCount(cp) <= this.max) {
            add.appendCodePoint(cp);
         }
      });
      this.text = this.text.substring(0, this.caret) + add + this.text.substring(this.caret);
      this.caret += add.length();
      this.all = false;
   }

   public void backspace(boolean word) {
      if (this.all()) {
         this.set("");
         return;
      }

      if (this.caret == 0) {
         return;
      }

      int from = word ? this.wordStart() : this.text.offsetByCodePoints(this.caret, -1);
      this.text = this.text.substring(0, from) + this.text.substring(this.caret);
      this.caret = from;
   }

   public void delete() {
      if (this.all()) {
         this.set("");
      } else if (this.caret < this.text.length()) {
         this.text = this.text.substring(0, this.caret) + this.text.substring(this.text.offsetByCodePoints(this.caret, 1));
      }
   }

   public void move(int dir, boolean word) {
      this.all = false;
      if (dir < 0 && this.caret > 0) {
         this.caret = word ? this.wordStart() : this.text.offsetByCodePoints(this.caret, -1);
      } else if (dir > 0 && this.caret < this.text.length()) {
         if (word) {
            int at = this.text.indexOf(' ', this.caret + 1);
            this.caret = at < 0 ? this.text.length() : at;
         } else {
            this.caret = this.text.offsetByCodePoints(this.caret, 1);
         }
      }
   }

   /** Zeile, in der die Schreibmarke steht. */
   int row() {
      int row = 0;

      for (int i = 0; i < this.rows.length / 2; i++) {
         if (this.caret >= this.rows[i * 2]) {
            row = i;
         }
      }

      return row;
   }

   /** Stelle in dieser Zeile, die am naechsten bei {@code x} liegt. */
   int at(int row, float x) {
      int from = this.rows[row * 2];
      int to = Math.min(this.text.length(), this.rows[row * 2 + 1]);
      float w = 0.0F;

      while (from < to) {
         int next = this.text.offsetByCodePoints(from, 1);
         float a = Type.width(Type.Face.TEXT, this.size, this.text.substring(from, next));
         if (w + a * 0.5F > x) {
            break;
         }

         w += a;
         from = next;
      }

      return from;
   }

   /** Pfeil hoch und runter in einem mehrzeiligen Feld. */
   public void line(int dir) {
      int row = this.row();
      int to = row + dir;
      if (!this.many || to < 0 || to >= this.rows.length / 2) {
         this.caret(dir < 0 ? 0 : this.text.length());
         return;
      }

      float x = Type.width(Type.Face.TEXT, this.size, this.text.substring(this.rows[row * 2], this.caret));
      this.caret(this.at(to, x));
   }

   private int wordStart() {
      int at = this.caret;

      while (at > 0 && this.text.charAt(at - 1) == ' ') {
         at--;
      }

      while (at > 0 && this.text.charAt(at - 1) != ' ') {
         at--;
      }

      return at;
   }
}
