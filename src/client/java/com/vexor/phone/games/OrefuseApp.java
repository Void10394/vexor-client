package com.vexor.phone.games;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.vexor.phone.audio.Music;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** OREFUSE: Erze fallen in fuenf Schaechte. Gleiche Nachbarn verschmelzen zum naechsthoeheren Erz. Der Stand bleibt gespeichert. */
public final class OrefuseApp extends GameApp {
   private static final int COLUMNS = 5;
   private static final int ROWS = 7;
   private static final float CELL = 68.0F;
   private static final float LEFT = (Canvas.W - COLUMNS * CELL) * 0.5F;
   private static final float TOP = 250.0F;
   private static final int[] BLOCKS = {
      Blocks.of("coal_ore"), Blocks.of("copper_ore"), Blocks.of("iron_ore"), Blocks.of("lapis_ore"), Blocks.of("redstone_ore"), Blocks.of("gold_ore"), Blocks.of("emerald_ore"),
      Blocks.of("diamond_ore"), Blocks.of("ancient_debris_side"), Blocks.of("netherite_block")
   };
   private static final int[] GLOWS = {0xFF6B7280, 0xFFE58A5B, 0xFFE8C9A8, 0xFF3F6BFF, 0xFFFF3B3B, 0xFFFFD43B, 0xFF2EE06B, 0xFF5AF2EE, 0xFFB57F5C, 0xFFB79BFF};

   private static final class Ore {
      int kind;
      int column;
      int row;
      float x;
      float y;
      float speed;
      float pop;
      /** Verschwindet in diesen Stein hinein. */
      Ore into;
      float gone;
   }

   private record Spark(float x, float y, float vx, float vy, float born, int color) {
   }

   private final Random random = new Random();
   private final List<Ore> ores = new ArrayList<>();
   private final List<Spark> sparks = new ArrayList<>();
   private final Ore[][] board = new Ore[COLUMNS][ROWS];
   private int now;
   private int next;
   private long score;
   private float shown;
   private int chain;
   private boolean busy;
   private boolean over;
   private boolean record;
   private boolean loaded;
   private float overFor;
   private float time;
   private Ore last;
   private String cheer = "";
   private float cheerFor = 9.0F;

   public OrefuseApp() {
      super("orefuse", Music.SKYHOP);
   }

   @Override
   public String name() {
      return "Orefuse";
   }

   @Override
   public String category() {
      return Tx.t("Game · Puzzle", "Spiel · Knobeln");
   }

   @Override
   public String about() {
      return Tx.t(
         "Drop ores into five shafts. Equal neighbors fuse into the next better ore, from coal all the way to netherite. Your game waits for you when you put the phone away.",
         "Lass Erze in fünf Schächte fallen. Gleiche Nachbarn verschmelzen zum nächstbesseren Erz, von Kohle bis Netherit. Dein Spiel wartet auf dich, wenn du das Handy weglegst."
      );
   }

   // ------------------------------------------------------------ Spielstand

   private void load() {
      this.loaded = true;
      JsonElement e = this.save().get("board");
      this.clear();
      if (e == null || !e.isJsonArray() || e.getAsJsonArray().size() != COLUMNS * ROWS) {
         return;
      }

      JsonArray a = e.getAsJsonArray();
      for (int i = 0; i < a.size(); i++) {
         int kind = a.get(i).getAsInt();
         if (kind >= 0 && kind < BLOCKS.length) {
            this.put(kind, i / ROWS, i % ROWS);
         }
      }

      this.now = (int)Math.max(0L, Math.min(4L, this.stored("now")));
      this.next = (int)Math.max(0L, Math.min(4L, this.stored("next")));
      this.score = this.stored("score");
      this.shown = this.score;
   }

   private void keep() {
      JsonArray a = new JsonArray();
      if (!this.over) {
         for (int c = 0; c < COLUMNS; c++) {
            for (int r = 0; r < ROWS; r++) {
               a.add(this.board[c][r] == null ? -1 : this.board[c][r].kind);
            }
         }
      }

      this.store("board", a);
      this.store("now", this.now);
      this.store("next", this.next);
      this.store("score", this.over ? 0L : this.score);
   }

   private void clear() {
      this.ores.clear();
      for (Ore[] column : this.board) {
         java.util.Arrays.fill(column, null);
      }

      this.over = false;
      this.busy = false;
      this.record = false;
      this.score = 0L;
      this.shown = 0.0F;
      this.overFor = 0.0F;
      this.now = this.random.nextInt(3);
      this.next = this.random.nextInt(3);
   }

   private Ore put(int kind, int column, int row) {
      Ore o = new Ore();
      o.kind = kind;
      o.column = column;
      o.row = row;
      o.x = column;
      o.y = row;
      this.board[column][row] = o;
      this.ores.add(o);
      return o;
   }

   // ------------------------------------------------------------ Regeln; Reihe 0 ist unten

   private int height(int column) {
      int h = 0;
      while (h < ROWS && this.board[column][h] != null) {
         h++;
      }

      return h;
   }

   private void drop(int column) {
      if (this.busy || this.over) {
         return;
      }

      int h = this.height(column);
      if (h >= ROWS) {
         Sounds.effect(Sounds.CRASH, 0.25F, 1.8F);
         return;
      }

      Ore o = this.put(this.now, column, h);
      o.y = ROWS + 0.9F;
      this.last = o;
      this.now = this.next;
      int most = 2;
      for (Ore any : this.ores) {
         most = Math.max(most, Math.min(4, any.kind - 2));
      }

      this.next = this.random.nextInt(most + 1);
      this.chain = 0;
      this.busy = true;
      Sounds.effect(Sounds.LANE, 0.45F, 0.8F);
   }

   private boolean resting() {
      for (Ore o : this.ores) {
         if (o.into != null || Math.abs(o.y - o.row) > 0.001F) {
            return false;
         }
      }

      return true;
   }

   /** Alles liegt still: gibt es etwas zu verschmelzen? */
   private void settle() {
      List<Ore> look = new ArrayList<>();
      if (this.last != null) {
         look.add(this.last);
      }

      for (int r = 0; r < ROWS; r++) {
         for (int c = 0; c < COLUMNS; c++) {
            if (this.board[c][r] != null && this.board[c][r] != this.last) {
               look.add(this.board[c][r]);
            }
         }
      }

      for (Ore o : look) {
         if (o.kind >= BLOCKS.length - 1) {
            continue;
         }

         List<Ore> same = new ArrayList<>();
         int[][] ways = {{0, -1}, {-1, 0}, {1, 0}, {0, 1}};
         for (int[] w : ways) {
            int c = o.column + w[0];
            int r = o.row + w[1];
            if (c >= 0 && c < COLUMNS && r >= 0 && r < ROWS && this.board[c][r] != null && this.board[c][r].kind == o.kind) {
               same.add(this.board[c][r]);
            }
         }

         if (same.isEmpty()) {
            continue;
         }

         // Der Stein weiter unten bleibt, damit nichts in der Luft haengt.
         for (Ore s : same) {
            this.board[s.column][s.row] = null;
            s.into = o;
         }

         o.kind = Math.min(BLOCKS.length - 1, o.kind + same.size());
         o.pop = 1.0F;
         this.last = o;
         this.chain++;
         this.score += (2L << o.kind) * this.chain * 5L;
         if (o.kind >= 5) {
            earn(o.kind - 4);
         }

         if (this.chain >= 2) {
            this.cheer = "×" + this.chain;
            this.cheerFor = 0.0F;
         }

         this.burst(o);
         Sounds.effect(Sounds.SHARD, 0.42F, (float)Math.pow(2.0, (this.chain * 2 + o.kind) / 12.0));
         return;
      }

      // Nichts mehr zu tun
      this.busy = false;
      this.last = null;
      boolean full = true;
      for (int c = 0; c < COLUMNS; c++) {
         full &= this.height(c) >= ROWS;
      }

      if (full) {
         this.over = true;
         this.record = this.score > this.stored("best");
         if (this.record) {
            this.store("best", this.score);
            Sounds.effect(Sounds.RECORD_BEST, 0.7F, 1.0F);
         } else {
            Sounds.effect(Sounds.CRASH, 0.5F, 0.8F);
         }
      }

      this.keep();
   }

   private void burst(Ore o) {
      for (int i = 0; i < 14; i++) {
         double a = this.random.nextDouble() * Math.PI * 2.0;
         float f = 60.0F + this.random.nextFloat() * 150.0F;
         this.sparks.add(new Spark(LEFT + (o.column + 0.5F) * CELL, TOP + (ROWS - 0.5F - o.row) * CELL, (float)Math.cos(a) * f, (float)Math.sin(a) * f, this.time, GLOWS[o.kind]));
      }
   }

   private void move(float dt) {
      for (Ore o : new ArrayList<>(this.ores)) {
         o.pop = Math.max(0.0F, o.pop - dt * 4.0F);
         if (o.into != null) {
            o.gone += dt * 9.0F;
            if (o.gone >= 1.0F) {
               this.ores.remove(o);
            }

            continue;
         }

         if (o.y > o.row) {
            o.speed = Math.min(30.0F, o.speed + 95.0F * dt);
            o.y = Math.max(o.row, o.y - o.speed * dt);
            if (o.y <= o.row) {
               o.speed = 0.0F;
               Sounds.effect(Sounds.SLIDE, 0.12F, 1.6F);
            }
         }
      }

      // Was keinen Halt mehr hat, rutscht nach
      for (int c = 0; c < COLUMNS; c++) {
         int to = 0;
         for (int r = 0; r < ROWS; r++) {
            Ore o = this.board[c][r];
            if (o != null) {
               if (r != to) {
                  this.board[c][r] = null;
                  this.board[c][to] = o;
                  o.row = to;
               }

               to++;
            }
         }
      }

      if (this.busy && this.resting()) {
         this.settle();
      }
   }

   // ------------------------------------------------------------ Ablauf

   @Override
   public void opened() {
      super.opened();
      if (!this.busy) {
         // Der gespeicherte Stand kann inzwischen von einem anderen PC gekommen sein.
         this.loaded = false;
      }
   }

   @Override
   void pause() {
      // Es laeuft keine Zeit, also gibt es nichts anzuhalten.
   }

   @Override
   void forget() {
      this.busy = false;
      this.loaded = false;
   }

   @Override
   float loud() {
      return 0.24F;
   }

   @Override
   public boolean key(int scancode, boolean down) {
      if (scancode >= 30 && scancode <= 34) {
         if (down) {
            this.drop(scancode - 30);
         }

         return true;
      }

      return false;
   }

   @Override
   public void draw(Ui ui) {
      if (!this.loaded) {
         this.load();
      }

      this.music();
      float dt = Math.min(0.05F, ui.dt);
      this.time = this.sparks.isEmpty() ? 0.0F : this.time + dt;
      this.move(dt);
      Canvas c = ui.c;
      c.vertical(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0xFF0C2A38, 0xFF05080F);
      c.shadow(95.0F, 380.0F, 200.0F, 200.0F, 100.0F, 160.0F, 0x3322D3C5);
      this.musicButton(ui);
      purse(c, shards(), 374.0F, 62.0F, 0.0F);
      this.shown += (this.score - this.shown) * (1.0F - (float)Math.exp(-dt * 12.0F));
      if (Math.abs(this.score - this.shown) < 0.6F) {
         this.shown = this.score;
      }

      c.centered(Face.BOLD, 40.0F, Tx.number((long)this.shown), 195.0F, 126.0F, Look.WHITE);
      best(c, Tx.t("Best ", "Rekord ") + Tx.number(Math.max(this.score, this.stored("best"))), 158.0F);
      Tex tex = Blocks.texture();
      if (tex == null) {
         ui.spinner(195.0F, 420.0F, 16.0F, Look.WHITE);
         return;
      }

      int over = -1;
      for (int i = 0; i < COLUMNS; i++) {
         float x = LEFT + i * CELL;
         int id = Ui.id("orefuse-shaft", i);
         if (ui.tap(id, x, 176.0F, CELL, TOP + ROWS * CELL - 176.0F + 10.0F)) {
            this.drop(i);
         }

         boolean here = !ui.passive && ui.pointerX() >= x && ui.pointerX() < x + CELL && ui.pointerY() > 176.0F && ui.pointerY() < TOP + ROWS * CELL + 10.0F;
         if (here) {
            over = i;
         }

         float light = ui.anim(Ui.id("orefuse-light", i), here ? 1.0F : 0.0F, 18.0F);
         c.rect(x + 2.5F, TOP - 4.0F, CELL - 5.0F, ROWS * CELL + 8.0F, 15.0F, Canvas.mix(0x40000000, 0x3322D3C5, light));
         c.stroke(x + 2.5F, TOP - 4.0F, CELL - 5.0F, ROWS * CELL + 8.0F, 15.0F, 1.0F, 0x14FFFFFF);
      }

      if (over < 0) {
         over = 2;
      }

      // Vorschau: der Stein in der Hand und der danach
      float hand = ui.anim(Ui.id("orefuse-hand"), LEFT + over * CELL, 26.0F);
      if (!this.over) {
         this.ore(c, tex, this.now, hand + 4.0F, 180.0F, CELL - 8.0F, 1.0F);
         int h = this.height(over);
         if (!this.busy && h < ROWS) {
            c.stroke(LEFT + over * CELL + 5.0F, TOP + (ROWS - 1 - h) * CELL + 5.0F, CELL - 10.0F, CELL - 10.0F, 11.0F, 2.0F, Look.alpha(GLOWS[this.now], 0.65F));
         }
      }

      for (Ore o : this.ores) {
         float x = LEFT + o.column * CELL;
         float y = TOP + (ROWS - 1 - o.y) * CELL;
         float scale = 1.0F + 0.22F * (float)Math.sin(o.pop * Math.PI);
         float a = 1.0F;
         if (o.into != null) {
            float k = Ui.ease(o.gone);
            x += (LEFT + o.into.column * CELL - x) * k;
            y += (TOP + (ROWS - 1 - o.into.y) * CELL - y) * k;
            a = 1.0F - k * 0.6F;
         }

         c.push();
         c.scale(scale, x + CELL * 0.5F, y + CELL * 0.5F);
         if (o.pop > 0.0F) {
            c.shadow(x + 8.0F, y + 8.0F, CELL - 16.0F, CELL - 16.0F, 10.0F, 34.0F, Look.alpha(GLOWS[o.kind], o.pop * 0.9F));
         }

         this.ore(c, tex, o.kind, x + 4.0F, y + 4.0F, CELL - 8.0F, a);
         c.pop();
      }

      this.sparks.removeIf(s -> this.time - s.born > 0.55F);
      for (Spark s : this.sparks) {
         float t = this.time - s.born;
         float k = 1.0F - t / 0.55F;
         float size = 5.0F * k + 1.0F;
         c.rect(s.x + s.vx * t - size * 0.5F, s.y + s.vy * t + 190.0F * t * t - size * 0.5F, size, size, 1.0F, Look.alpha(s.color, k));
      }

      this.cheerFor += dt;
      if (this.cheerFor < 0.9F) {
         c.push();
         c.alpha(1.0F - Ui.ease((this.cheerFor - 0.5F) / 0.4F));
         c.scale(1.0F + 0.3F * (1.0F - Math.min(1.0F, this.cheerFor * 5.0F)), 195.0F, 420.0F);
         title(c, this.cheer, 64.0F, 0.0F, 420.0F - this.cheerFor * 30.0F, Look.WHITE, 0xFF22D3C5);
         c.pop();
      }

      this.bottom(ui, tex);
      if (this.over) {
         this.end(ui);
      }
   }

   /** Unten: die Leiter der Erze und was als Naechstes kommt. */
   private void bottom(Ui ui, Tex tex) {
      Canvas c = ui.c;
      float y = TOP + ROWS * CELL + 16.0F;
      c.text(13.0F, Tx.t("Next", "Danach"), 26.0F, y + 24.0F, 0x99FFFFFF);
      this.ore(c, tex, this.next, 76.0F, y + 2.0F, 34.0F, 1.0F);
      float x = 128.0F;

      for (int i = 0; i < BLOCKS.length; i++) {
         this.ore(c, tex, i, x + i * 23.6F, y + 9.0F, 20.0F, this.reached(i) ? 1.0F : 0.28F);
      }
   }

   private boolean reached(int kind) {
      for (Ore o : this.ores) {
         if (o.kind >= kind) {
            return true;
         }
      }

      return kind < 3;
   }

   private void ore(Canvas c, Tex tex, int kind, float x, float y, float s, float a) {
      float u = Blocks.u(BLOCKS[kind], 0);
      float v = Blocks.v(BLOCKS[kind], 0);
      float half = Blocks.span() * 0.5F;
      float r = s * 0.17F;
      c.image(tex, x, y, s, s, r, u, v, u + half, v + half, Look.alpha(0xFFFFFFFF, a));
      c.vertical(x, y, s, s * 0.5F, r, Look.alpha(0xFFFFFFFF, 0.16F * a), 0x00FFFFFF);
      c.stroke(x, y, s, s, r, Math.max(1.0F, s * 0.035F), Look.alpha(GLOWS[kind], 0.75F * a));
   }

   private void end(Ui ui) {
      Canvas c = ui.c;
      this.overFor += ui.dt;
      float in = Ui.ease(this.overFor / 0.4F);
      ui.block(Ui.id("orefuse-veil"), 0.0F, 0.0F, Canvas.W, Canvas.H - 26.0F);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.alpha(0xFF05080F, 0.72F * in));
      c.push();
      c.translate(0.0F, (1.0F - in) * 70.0F);
      c.alpha(in);
      title(c, this.record ? Tx.t("NEW BEST", "NEUER REKORD") : Tx.t("SHAFTS FULL", "ALLES VOLL"), 32.0F, 2.5F, 270.0F, Look.WHITE, this.record ? 0xFFFFD66B : 0xFF22D3C5);
      c.centered(Face.BOLD, 60.0F, Tx.number(this.score), 195.0F, 350.0F, Look.WHITE);
      c.centered(Face.TEXT, 15.0F, Tx.t("Best ", "Rekord ") + Tx.number(this.stored("best")), 195.0F, 398.0F, 0x99FFFFFF);
      if (this.wide(ui, "-again", Icon.REPEAT, Tx.t("New game", "Neues Spiel"), 440.0F, true)) {
         this.clear();
         this.keep();
         Sounds.effect(Sounds.START, 0.6F, 1.0F);
      }

      c.pop();
   }

   @Override
   public float toastBottom() {
      return 640.0F;
   }
}