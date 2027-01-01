package com.vexor.phone.apps;

import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayDeque;

/** Rechner mit Punkt vor Strich. Ganze Ergebnisse zeigt er zusaetzlich in Stapeln und Kisten. */
public final class CalcApp extends App {
   private static final String[] KEYS = {"C", "±", "%", "÷", "7", "8", "9", "×", "4", "5", "6", "−", "1", "2", "3", "+", "0", ",", "<", "="};
   private static final MathContext EXACT = new MathContext(16, RoundingMode.HALF_UP);
   private String line = "";
   private String before = "";
   private boolean done;

   public CalcApp() {
      super("calc");
   }

   @Override
   public String name() {
      return Tx.t("Calculator", "Rechner");
   }

   @Override
   public String category() {
      return Tx.t("Useful", "Nützlich");
   }

   @Override
   public String about() {
      return Tx.t("A calculator that also tells you how many stacks and chests your blocks fill.", "Ein Rechner, der dir auch sagt, wie viele Stapel und Kisten deine Blöcke füllen.");
   }

   @Override
   public boolean fullscreen() {
      return false;
   }

   // ------------------------------------------------------------ Rechnen

   private static boolean sign(char c) {
      return c == '+' || c == '−' || c == '×' || c == '÷';
   }

   private static int rank(char c) {
      return c == '×' || c == '÷' ? 2 : 1;
   }

   private static void apply(ArrayDeque<BigDecimal> n, char o) {
      BigDecimal b = n.pop();
      BigDecimal a = n.pop();
      n.push(switch (o) {
         case '+' -> a.add(b, EXACT);
         case '−' -> a.subtract(b, EXACT);
         case '×' -> a.multiply(b, EXACT);
         default -> a.divide(b, EXACT);
      });
   }

   /** @return null, wenn noch nichts zu rechnen ist; wirft bei Teilung durch null */
   static BigDecimal value(String s) {
      ArrayDeque<BigDecimal> n = new ArrayDeque<>();
      ArrayDeque<Character> o = new ArrayDeque<>();
      int i = 0;
      boolean number = true;

      while (i < s.length()) {
         if (number) {
            int from = i;
            if (s.charAt(i) == '-') {
               i++;
            }

            while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.' || s.charAt(i) == 'E' || i > from && s.charAt(i) == '-' && s.charAt(i - 1) == 'E')) {
               i++;
            }

            String t = s.substring(from, i);
            if (t.isEmpty() || t.equals("-") || t.equals(".")) {
               return null;
            }

            n.push(new BigDecimal(t));
            number = false;
         } else {
            char c = s.charAt(i++);
            if (i >= s.length()) {
               break;
            }

            while (!o.isEmpty() && rank(o.peek()) >= rank(c)) {
               apply(n, o.pop());
            }

            o.push(c);
            number = true;
         }
      }

      while (!o.isEmpty() && n.size() > 1) {
         apply(n, o.pop());
      }

      return n.isEmpty() ? null : n.peek();
   }

   static String plain(BigDecimal v) {
      BigDecimal r = v.round(new MathContext(12, RoundingMode.HALF_UP)).stripTrailingZeros();
      return r.signum() == 0 ? "0" : r.precision() - r.scale() > 15 || r.scale() > 12 ? r.toString().replace("+", "") : r.toPlainString();
   }

   /** Mit Tausenderpunkten und Komma, wie man es liest. */
   private static String shown(String s) {
      StringBuilder out = new StringBuilder();
      int i = 0;

      while (i < s.length()) {
         int from = i;
         while (i < s.length() && Character.isDigit(s.charAt(i))) {
            i++;
         }

         String whole = s.substring(from, i);
         for (int k = 0; k < whole.length(); k++) {
            if (k > 0 && (whole.length() - k) % 3 == 0) {
               out.append(Tx.german ? '.' : ',');
            }

            out.append(whole.charAt(k));
         }

         if (i < s.length() && s.charAt(i) == '.') {
            out.append(Tx.german ? ',' : '.');
            i++;
            while (i < s.length() && Character.isDigit(s.charAt(i))) {
               out.append(s.charAt(i++));
            }
         }

         if (i < s.length() && !Character.isDigit(s.charAt(i))) {
            char c = s.charAt(i++);
            out.append(sign(c) ? " " + c + " " : c == '-' ? "−" : String.valueOf(c));
         }
      }

      return out.toString();
   }

   /** Anfang der Zahl, die gerade getippt wird. */
   private int start() {
      int i = this.line.length();
      while (i > 0 && !sign(this.line.charAt(i - 1))) {
         i--;
      }

      return i;
   }

   private void press(String k) {
      char c = k.charAt(0);
      if (Character.isDigit(c)) {
         if (this.done) {
            this.line = "";
         }

         String now = this.line.substring(this.start());
         if (now.replaceAll("\\D", "").length() < 12 && this.line.length() < 60) {
            this.line = now.equals("0") ? this.line.substring(0, this.line.length() - 1) + c : this.line + c;
         }
      } else if (c == ',') {
         if (this.done) {
            this.line = "";
         }

         String now = this.line.substring(this.start());
         if (!now.contains(".")) {
            this.line += now.isEmpty() || now.equals("-") ? "0." : ".";
         }
      } else if (sign(c)) {
         if (this.line.isEmpty()) {
            return;
         }

         if (sign(this.line.charAt(this.line.length() - 1))) {
            this.line = this.line.substring(0, this.line.length() - 1);
         }

         this.line += c;
      } else if (c == 'C') {
         this.line = "";
         this.before = "";
      } else if (c == '<') {
         this.line = this.line.isEmpty() || this.done ? "" : this.line.substring(0, this.line.length() - 1);
      } else if (c == '±') {
         int at = this.start();
         if (at < this.line.length()) {
            this.line = this.line.charAt(at) == '-' ? this.line.substring(0, at) + this.line.substring(at + 1) : this.line.substring(0, at) + "-" + this.line.substring(at);
         }
      } else if (c == '%') {
         int at = this.start();
         BigDecimal v = value(this.line.substring(at));
         if (v != null) {
            this.line = this.line.substring(0, at) + v.divide(BigDecimal.valueOf(100L), EXACT).stripTrailingZeros().toPlainString();
         }
      } else if (c == '=') {
         try {
            BigDecimal v = value(this.line);
            if (v != null) {
               this.before = this.line;
               this.line = plain(v);
               this.done = true;
               return;
            }
         } catch (ArithmeticException e) {
            this.before = this.line;
            this.line = "";
            this.done = true;
            this.wrong = true;
            return;
         }
      }

      this.done = false;
      this.wrong = false;
   }

   private boolean wrong;

   @Override
   public boolean key(int scancode, boolean down) {
      String k = scancode >= 30 && scancode <= 39 ? String.valueOf((scancode - 29) % 10) : scancode >= 89 && scancode <= 98 ? String.valueOf((scancode - 88) % 10) : switch (scancode) {
         case 87 -> "+";
         case 86 -> "−";
         case 85 -> "×";
         case 84 -> "÷";
         case 99, 54, 55 -> ",";
         case 88, 40 -> "=";
         case 42 -> "<";
         case 76 -> "C";
         default -> null;
      };
      if (k == null) {
         return false;
      }

      if (down) {
         this.press(k);
      }

      return true;
   }

   // ------------------------------------------------------------ Bild

   @Override
   public void draw(Ui ui) {
      Canvas c = ui.c;
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
      if (!this.before.isEmpty()) {
         c.right(Face.TEXT, 19.0F, Type.fit(Face.TEXT, 19.0F, shown(this.before), 340.0F), Canvas.W - 26.0F, 168.0F, Look.faint());
      }

      String big = this.wrong ? Tx.t("Not possible", "Geht nicht") : this.line.isEmpty() ? "0" : shown(this.line);
      float size = 66.0F;
      while (size > 26.0F && Type.width(Face.BOLD, size, big) > Canvas.W - 52.0F) {
         size -= 2.0F;
      }

      c.right(Face.BOLD, size, Type.fit(Face.BOLD, size, big, Canvas.W - 52.0F), Canvas.W - 26.0F, 248.0F, Look.text());
      this.stacks(c);
      float d = 80.0F;
      float gap = 10.0F;
      float left = (Canvas.W - 4.0F * d - 3.0F * gap) * 0.5F;
      float top = Canvas.H - 40.0F - 5.0F * d - 4.0F * gap;

      for (int i = 0; i < KEYS.length; i++) {
         String k = KEYS[i];
         float x = left + i % 4 * (d + gap);
         float y = top + i / 4 * (d + gap);
         int id = Ui.id("calc", i);
         if (ui.tap(id, x, y, d, d)) {
            this.press(k);
         }

         boolean strong = i % 4 == 3;
         boolean soft = i < 3;
         int base = strong ? Look.accent : soft ? Look.dark ? 0xFF55555A : 0xFFCDCDD3 : Look.raised();
         c.push();
         c.scale(1.0F - ui.press(id) * 0.06F, x + d * 0.5F, y + d * 0.5F);
         c.circle(x + d * 0.5F, y + d * 0.5F, d * 0.5F, Canvas.mix(base, Look.WHITE, ui.press(id) * 0.25F));
         int ink = strong ? Look.onAccent() : Look.text();
         if (k.equals("<")) {
            c.icon(Icon.BACKSPACE, x + d * 0.5F, y + d * 0.5F, 27.0F, ink);
         } else {
            c.centered(Face.BOLD, strong ? 34.0F : soft ? 25.0F : 31.0F, k.equals(",") && !Tx.german ? "." : k.equals("C") ? this.line.isEmpty() ? "AC" : "C" : k, x + d * 0.5F, y + d * 0.5F, ink);
         }

         c.pop();
      }
   }

   /** 200 Bloecke sind 3 Stapel und 8. */
   private void stacks(Canvas c) {
      try {
         BigDecimal v = value(this.line);
         if (v == null || v.signum() <= 0 || v.stripTrailingZeros().scale() > 0 || v.compareTo(BigDecimal.valueOf(64L)) < 0 || v.compareTo(BigDecimal.valueOf(1_000_000_000L)) > 0) {
            return;
         }

         long n = v.longValueExact();
         long chests = (n + 64L * 27L - 1L) / (64L * 27L);
         long stacks = n / 64L;
         String s = Tx.number(stacks) + Tx.t(stacks == 1L ? " stack" : " stacks", " Stapel") + (n % 64L == 0L ? "" : " + " + n % 64L);
         if (n >= 64L * 27L) {
            s += "  ·  " + Tx.number(chests) + Tx.t(chests == 1L ? " chest" : " chests", chests == 1L ? " Kiste" : " Kisten");
         }

         float w = Type.width(Face.BOLD, 14.0F, s) + 26.0F;
         c.rect(Canvas.W - 24.0F - w, 268.0F, w, 32.0F, 16.0F, Look.alpha(Look.accent, 0.18F));
         c.right(Face.BOLD, 14.0F, s, Canvas.W - 37.0F, 289.0F, Look.accent);
      } catch (ArithmeticException ignored) {
         // Teilung durch null: dann gibt es auch keine Stapel.
      }
   }
}