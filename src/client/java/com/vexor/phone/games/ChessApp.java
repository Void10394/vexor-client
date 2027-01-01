package com.vexor.phone.games;

import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.audio.Music;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Sheet;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Duel;
import com.vexor.phone.net.Lichess;
import com.vexor.phone.ui.Note;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Schach: gegen den Computer, zu zweit an einem Handy oder mit dem eigenen Lichess-Konto gegen echte Spieler. */
public final class ChessApp extends GameApp {
   private enum Page {
      HOME, LEVEL, ONLINE, FRIEND, BOARD
   }

   private static final int BOT = 0;
   private static final int TWO = 1;
   private static final int NET = 2;
   private static final int PAL = 3;
   private static final float CELL = 46.0F;
   private static final float LEFT = (Canvas.W - CELL * 8.0F) * 0.5F;
   private static final float TOP = 212.0F;
   private static final int LIGHT = 0xFFE6CFA8;
   private static final int DARK = 0xFF8C5C3C;
   private static final int BROWN = 0xFF2A1F1A;
   private static final Sheet SHEET = new Sheet("Schach", 640, 2.6F, ChessApp::paint);
   private final ChessStage stage = new ChessStage("chess", Canvas.W, Canvas.H);
   /** 0 = raeumlich, 1 = flach von oben. */
   private float turn;
   private float lean = 1.0F;
   private float taken;
   private float shock;
   private final Rivals rivals = new Rivals("chess");
   private Duel duel;
   /** Die wievielte Partie gegen diesen Freund; danach wechseln die Farben. */
   private int match;
   /** 0 laeuft, 1 ich habe aufgegeben, 2 der andere, 3 Remis vereinbart, 4 der andere ist weg. */
   private int palEnd;
   private boolean palOffer;
   private boolean againMine;
   private boolean againTheirs;

   private static final Chess START = new Chess();
   private final Random random = new Random();
   private Page page = Page.HOME;
   private int mode = BOT;
   private int level = 3;
   private int side;
   private boolean white = true;
   private Chess chess = new Chess();
   private final List<Integer> moves = new ArrayList<>();
   private final List<String> said = new ArrayList<>();
   private List<Integer> legal = new ArrayList<>();
   private int state;
   private int from = -1;
   private int promo;
   private int slideFrom = -1;
   private int slideTo = -1;
   private float slide = 1.0F;
   private int ghost;
   private volatile Chess brain;
   private int thinking;
   private boolean busy;
   private float wait;
   private boolean gaveUp;
   private String netMoves = "";
   private String netId = "";
   private String sent = "";
   private boolean loaded;
   private boolean counted;
   private float overFor;
   private boolean surrender;

   public ChessApp() {
      super("chess", Music.NIGHT);
   }

   @Override
   public String name() {
      return Tx.t("Chess", "Schach");
   }

   @Override
   public String category() {
      return Tx.t("Game · Board", "Spiel · Brett");
   }

   @Override
   public String about() {
      return Tx.t(
         "Real chess with all the rules. Play against a computer with eight levels, with a friend on one phone, or connect your own Lichess account and play real people. You sign in on Lichess's own page, Vexor never sees your password. This app is not made by Lichess.",
         "Richtiges Schach mit allen Regeln. Spiel gegen einen Computer mit acht Stufen, zu zweit an einem Handy, oder verbinde dein eigenes Lichess-Konto und spiel gegen echte Leute. Du meldest dich auf der Seite von Lichess an, Vexor sieht dein Passwort nie. Diese App ist nicht von Lichess."
      );
   }

   @Override
   float loud() {
      return 0.14F;
   }

   @Override
   void pause() {
      // Ohne Uhr gibt es nichts anzuhalten; bei Lichess laeuft die Zeit ohnehin weiter.
   }

   @Override
   void forget() {
      this.halt();
      this.loaded = false;
      this.page = Page.HOME;
   }

   @Override
   public void opened() {
      super.opened();
      Lichess.wake();
      Lichess.here(true);
   }

   @Override
   public void closed() {
      super.closed();
      this.stage.close();
      this.halt();
      Lichess.stopSeek();
      Lichess.here(false);
   }

   @Override
   public void tick() {
      super.tick();
      Lichess.tick();
      this.pal();
   }

   // ------------------------------------------------------------ Partie

   private void load() {
      this.loaded = true;
      this.level = (int)Math.max(1L, Math.min(8L, Data.number(this.save(), "level", 3L)));
      this.side = (int)Data.number(this.save(), "side", 0L);
      String old = Data.text(this.save(), "game", "");
      this.fresh(old.startsWith("2") ? TWO : BOT, !old.startsWith("b"));
      if (old.length() > 2) {
         for (String m : old.substring(2).split(" ")) {
            int move = this.chess.parse(m);
            if (move == 0) {
               break;
            }

            this.apply(move);
         }
      }

      this.slide = 1.0F;
      this.look();
   }

   private void keep() {
      if (this.mode == NET || this.mode == PAL) {
         return;
      }

      StringBuilder b = new StringBuilder(this.mode == TWO ? "2:" : this.white ? "w:" : "b:");
      if (this.state == Chess.GOING && !this.gaveUp) {
         for (int m : this.moves) {
            b.append(Chess.uci(m)).append(' ');
         }
      }

      this.store("game", b.toString().trim());
   }

   private void fresh(int mode, boolean white) {
      this.halt();
      this.mode = mode;
      this.white = white;
      this.chess = new Chess();
      this.moves.clear();
      this.said.clear();
      this.from = -1;
      this.promo = 0;
      this.slide = 1.0F;
      this.slideTo = -1;
      this.gaveUp = false;
      this.counted = false;
      this.surrender = false;
      this.overFor = 0.0F;
      this.look();
   }

   private void look() {
      this.legal = this.chess.legal();
      this.state = this.chess.state();
   }

   private void halt() {
      this.thinking++;
      this.busy = false;
      if (this.brain != null) {
         this.brain.halt();
         this.brain = null;
      }
   }

   private void apply(int move) {
      this.said.add(this.chess.said(move));
      int to = move >> 6 & 63;
      this.ghost = this.chess.at[to];
      this.chess.make(move);
      this.moves.add(move);
      this.slideFrom = move & 63;
      this.slideTo = to;
      this.slide = 0.0F;
      this.from = -1;
      this.promo = 0;
   }

   private void play(int move) {
      boolean takes = this.chess.at[move >> 6 & 63] != 0;
      this.apply(move);
      this.look();
      Sounds.effect(Sounds.PIECE, takes ? 0.9F : 0.7F, takes ? 0.8F : 1.0F);
      if (this.state == Chess.GOING && this.chess.check()) {
         Sounds.effect(Sounds.BEEP, 0.16F, 0.8F);
      }

      this.wait = 0.35F;
      this.keep();
   }

   private boolean mine() {
      return this.mode == TWO || this.chess.white == this.white;
   }

   private boolean over() {
      if (this.mode == NET) {
         Lichess.Game g = Lichess.game();
         return g != null && g.over();
      }

      if (this.mode == PAL && this.palEnd != 0) {
         return true;
      }

      return this.state != Chess.GOING || this.gaveUp;
   }

   private void bot(float dt) {
      if (this.mode != BOT || this.over() || this.mine() || this.page != Page.BOARD) {
         return;
      }

      this.wait -= dt;
      if (this.busy || this.wait > 0.0F) {
         return;
      }

      this.busy = true;
      int mine = ++this.thinking;
      Chess copy = new Chess(this.chess);
      this.brain = copy;
      int level = this.level;
      Thread t = new Thread(() -> {
         int move = copy.think(level, new Random());
         net.minecraft.client.Minecraft.getInstance().execute(() -> {
            if (mine == this.thinking) {
               this.busy = false;
               this.brain = null;
               if (move != 0) {
                  this.play(move);
               }
            }
         });
      }, "Vexor-Schach");
      t.setDaemon(true);
      t.setPriority(Thread.MIN_PRIORITY);
      t.start();
   }

   /** Uebernimmt, was Lichess ueber die Partie meldet. */
   private void net() {
      Lichess.Game g = Lichess.game();
      if (g == null || !g.known) {
         return;
      }

      boolean other = !g.id.equals(this.netId);
      if (!other && g.moves.equals(this.netMoves)) {
         return;
      }

      if (other || !g.moves.startsWith(this.netMoves)) {
         this.netId = g.id;
         this.fresh(NET, g.mine);
         this.sent = "";
         this.page = Page.BOARD;
         if (other && !g.over()) {
            Sounds.effect(Sounds.HORN, 0.4F, 1.2F);
         }

         if (!g.start.equals("startpos")) {
            this.chess = new Chess(g.start);
            this.look();
         }

         this.netMoves = "";
      }

      String[] all = g.moves.isBlank() ? new String[0] : g.moves.trim().split(" ");
      for (int i = this.moves.size(); i < all.length; i++) {
         int move = this.chess.parse(all[i]);
         if (move == 0) {
            break;
         }

         if (i == all.length - 1) {
            this.play(move);
         } else {
            this.apply(move);
         }
      }

      this.netMoves = g.moves;
      this.look();
   }

   // ------------------------------------------------------------ Gegen einen Freund

   private void tell(String key, Object value) {
      JsonObject o = new JsonObject();
      if (value instanceof String s) {
         o.addProperty(key, s);
      } else {
         o.addProperty(key, (Number)value);
      }

      this.duel.say(o);
   }

   private void tell2(String uci) {
      JsonObject o = new JsonObject();
      o.addProperty("m", uci);
      o.addProperty("n", this.moves.size());
      this.duel.say(o);
      this.palOffer = false;
   }

   /** Beginnt die Partie, sobald beide da sind, und spielt, was der andere zieht. Laeuft auch, wenn das Handy steckt. */
   private void pal() {
      Duel d = Duel.of("chess");
      if (d != null && d != this.duel && d.state() == Duel.State.PLAY) {
         if (!this.loaded) {
            this.load();
         }

         this.duel = d;
         this.match = 0;
         this.deal();
      }

      if (this.duel == null || this.mode != PAL) {
         return;
      }

      for (JsonObject m = this.duel.next(); m != null; m = this.duel.next()) {
         this.heard(m);
      }

      if (this.duel.state() == Duel.State.OVER && !this.over()) {
         this.palEnd = 4;
         this.halt();
      }
   }

   private void deal() {
      this.fresh(PAL, this.duel.seat == this.match % 2);
      this.palEnd = 0;
      this.palOffer = false;
      this.againMine = false;
      this.againTheirs = false;
      this.page = Page.BOARD;
   }

   private void heard(JsonObject m) {
      if (m.has("m")) {
         int move = this.over() || this.mine() || Data.number(m, "n", -1L) != this.moves.size() ? 0 : this.chess.parse(Data.text(m, "m", ""));
         if (move == 0 || !this.legal.contains(move)) {
            return;
         }

         this.play(move);
         this.palOffer = false;
         if (!Phone.open() || !Phone.os.showing(this.id)) {
            Phone.os.notify(new Note("chess", "duel", this.duel.who.name, Tx.t("has moved: ", "hat gezogen: ") + this.said.get(this.said.size() - 1), this.duel.who::face, () -> {
               this.page = Page.BOARD;
               Phone.os.open("chess");
            }));
         }
      } else if (m.has("giveup") && !this.over()) {
         this.palEnd = 2;
      } else if (m.has("offer") && !this.over()) {
         this.palOffer = true;
         Sounds.effect(Sounds.BEEP, 0.2F, 1.0F);
      } else if (m.has("draw") && !this.over()) {
         if (Data.number(m, "draw", 0L) == 1L) {
            this.palEnd = 3;
         } else {
            Phone.os.ui.toast(Tx.t("No draw, play on", "Kein Remis, es geht weiter"));
         }
      } else if (m.has("again")) {
         this.againTheirs = true;
         this.rematch();
      }
   }

   /** Verlaesst das Spiel gegen den Freund und holt die eigene Partie zurueck. */
   private void quit() {
      if (this.duel != null) {
         this.duel.leave();
         this.duel = null;
      }

      this.mode = BOT;
      this.palEnd = 0;
      this.loaded = false;
   }

   private void rematch() {
      if (this.againMine && this.againTheirs) {
         this.match++;
         this.deal();
         Sounds.effect(Sounds.HORN, 0.4F, 1.2F);
      }
   }

   private void choose(int move) {
      if (this.mode == PAL) {
         this.tell2(Chess.uci(move));
         this.play(move);
         return;
      }

      if (this.mode == NET) {
         // Der eigene Zug steht sofort auf dem Brett; lehnt Lichess ihn ab, gilt wieder der Stand von dort.
         this.play(move);
         this.netMoves = (this.netMoves + " " + Chess.uci(move)).trim();
         Lichess.move(Chess.uci(move), () -> {
            this.netId = "";
         });
      } else {
         this.play(move);
      }
   }

   private void tapped(int square) {
      if (this.over() || !this.mine() || this.promo != 0) {
         return;
      }

      if (this.from >= 0) {
         for (int m : this.legal) {
            if ((m & 63) == this.from && (m >> 6 & 63) == square) {
               if (m >> 12 != 0) {
                  this.promo = m & 0xFFF;
                  return;
               }

               this.choose(m);
               return;
            }
         }
      }

      int p = this.chess.at[square];
      this.from = p != 0 && p > 0 == this.chess.white && square != this.from ? square : -1;
      if (this.from >= 0) {
         Sounds.effect(Sounds.TICK, 0.5F, 1.0F);
      }
   }

   // ------------------------------------------------------------ Seiten

   @Override
   public boolean back() {
      if (this.promo != 0) {
         this.promo = 0;
         return true;
      }

      if (this.surrender) {
         this.surrender = false;
         return true;
      }

      if (this.page == Page.HOME) {
         return false;
      }

      if (this.page == Page.ONLINE && Lichess.state() == Lichess.State.ASKING) {
         Lichess.cancel();
         return true;
      }

      if (this.page == Page.FRIEND) {
         Duel d = Duel.of("chess");
         if (d != null && d.state() != Duel.State.PLAY) {
            d.leave();
         }

         this.page = Page.HOME;
         return true;
      }

      Lichess.stopSeek();
      this.halt();
      Lichess.Game g = Lichess.game();
      this.page = this.page == Page.BOARD && this.mode == NET && (g == null || g.over()) ? Page.ONLINE : Page.HOME;
      return true;
   }

   @Override
   public void draw(Ui ui) {
      if (!this.loaded) {
         this.load();
      }

      this.music();
      Canvas c = ui.c;
      c.vertical(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0xFF2B211C, 0xFF0D0A09);
      if (!SHEET.ready()) {
         ui.spinner(195.0F, 420.0F, 16.0F, Look.WHITE);
         return;
      }

      this.net();
      this.bot(ui.dt);
      switch (this.page) {
         case HOME -> this.homePage(ui);
         case LEVEL -> this.levelPage(ui);
         case ONLINE -> this.onlinePage(ui);
         case FRIEND -> this.friendPage(ui);
         case BOARD -> this.boardPage(ui);
      }
   }

   private void head(Ui ui, String title) {
      if (ui.iconButton(Ui.id("chess-back"), Icon.BACK, 34.0F, 78.0F, 36.0F, Look.WHITE, 0x33FFFFFF)) {
         this.back();
      }

      ui.c.centered(Face.BOLD, 20.0F, title, 195.0F, 78.0F, Look.WHITE);
   }

   private boolean card(Ui ui, String key, int piece, String title, String text, float y) {
      Canvas c = ui.c;
      int id = Ui.id("chess-card-" + key);
      boolean hit = ui.tap(id, 20.0F, y, 350.0F, 74.0F);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.03F, 195.0F, y + 37.0F);
      c.rect(20.0F, y, 350.0F, 74.0F, 20.0F, 0xB31A1411);
      c.stroke(20.0F, y, 350.0F, 74.0F, 20.0F, 1.0F, 0x24FFE9CC);
      SHEET.draw(c, piece, 54.0F, y + 36.0F, 1.06F);
      c.bold(17.0F, title, 92.0F, y + 32.0F, Look.WHITE);
      c.text(13.5F, Type.fit(Face.TEXT, 13.5F, text, 236.0F), 92.0F, y + 52.0F, 0xA6FFFFFF);
      c.icon(Icon.FORWARD, 350.0F, y + 37.0F, 16.0F, 0x66FFFFFF);
      c.pop();
      return hit;
   }

   private static boolean open0(ChessApp a) {
      return !a.over() && (a.mode == PAL || !a.moves.isEmpty() && a.mode != NET);
   }

   private void homePage(Ui ui) {
      Canvas c = ui.c;
      ChessStage s = this.stage;
      s.camera(-28.0F + (float)Math.sin(ui.time * 0.12F) * 16.0F, 21.0F, 8.6F, 58.0F, 0.0F, 0.35F, -132.0F);
      s.board();
      for (int i = 0; i < 64; i++) {
         int p = START.at[i];
         if (p != 0) {
            s.piece(Math.abs(p), p > 0, ChessStage.fieldX(i), 0.0F, ChessStage.fieldZ(i), 0.0F, 1.0F);
         }
      }

      c.layer(s.finish(), 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, -1);
      c.vertical(0.0F, 0.0F, Canvas.W, 190.0F, 0.0F, 0xB30D0A09, 0x000D0A09);
      c.vertical(0.0F, 300.0F, Canvas.W, 220.0F, 0.0F, 0x000D0A09, 0xE60D0A09);
      c.rect(0.0F, 519.5F, Canvas.W, Canvas.H - 519.5F, 0.0F, 0xE60D0A09);
      title(c, Tx.t("CHESS", "SCHACH"), 44.0F, 4.0F, 136.0F, Look.WHITE, 0xFF0D0A09);
      this.musicButton(ui);
      long won = this.stored("won");
      if (won > 0L) {
         best(c, Tx.t("Games won: ", "Gewonnene Partien: ") + Tx.number(won), 176.0F);
      }

      float y = open0(this) ? 372.0F : 290.0F;
      boolean open = open0(this);
      if (open) {
         String what = this.mode == PAL ? Tx.t("Against ", "Gegen ") + this.duel.who.name : this.mode == TWO ? Tx.t("Two players", "Zu zweit") : Tx.t("Computer, level ", "Computer, Stufe ") + this.level;
         if (this.card(ui, "on", id(Chess.KNIGHT, true), Tx.t("Continue", "Weiterspielen"), what + " · " + Tx.t("move ", "Zug ") + (this.moves.size() / 2 + 1), y)) {
            this.page = Page.BOARD;
            this.wait = 0.4F;
         }

      }

      y += 84.0F;
      Duel d = Duel.of("chess");
      String pal = d != null && d.state() == Duel.State.ASKED ? d.who.name + Tx.t(" challenges you!", " fordert dich heraus!") : Tx.t("From phone to phone, on any server", "Von Handy zu Handy, auf jedem Server");
      if (this.card(ui, "pal", id(Chess.BISHOP, true), Tx.t("Against a friend", "Gegen einen Freund"), pal, y)) {
         this.page = Page.FRIEND;
      }

      y += 84.0F;

      if (this.card(ui, "bot", id(Chess.ROOK, true), Tx.t("Against the computer", "Gegen den Computer"), Tx.t("Eight levels, from beginner to strong", "Acht Stufen, vom Anfänger bis stark"), y)) {
         this.page = Page.LEVEL;
      }

      if (this.card(ui, "two", id(Chess.KING, true), Tx.t("Two on one phone", "Zu zweit an einem Handy"), Tx.t("Take turns, the board stays in place", "Abwechselnd ziehen, das Brett bleibt stehen"), y + 84.0F)) {
         this.leavePal();
         this.fresh(TWO, true);
         this.keep();
         this.page = Page.BOARD;
      }

      Lichess.Game live = Lichess.game();
      String who = live != null && !live.over() ? Tx.t("Your game is still running", "Deine Partie läuft noch") : Lichess.state() == Lichess.State.IN ? Tx.t("Connected as ", "Verbunden als ") + Lichess.name() : Tx.t("Real opponents with your Lichess account", "Echte Gegner mit deinem Lichess-Konto");
      if (this.card(ui, "net", id(Chess.QUEEN, true), Tx.t("Play online", "Online spielen"), who, y + 168.0F)) {
         Lichess.forgive();
         this.page = Page.ONLINE;
         if (Lichess.game() != null && this.mode == NET) {
            this.page = Page.BOARD;
         }
      }
   }

   private void friendPage(Ui ui) {
      this.head(ui, Tx.t("Against a friend", "Gegen einen Freund"));
      if (this.rivals.draw(ui, 0xFF8C5C3C)) {
         this.pal();
         this.page = Page.BOARD;
      }
   }

   private void levelPage(Ui ui) {
      Canvas c = ui.c;
      this.head(ui, Tx.t("Against the computer", "Gegen den Computer"));
      c.bold(16.0F, Tx.t("Level", "Stufe"), 28.0F, 150.0F, Look.WHITE);
      for (int i = 1; i <= 8; i++) {
         float x = 24.0F + (i - 1) % 4 * 87.0F;
         float y = 168.0F + (i - 1) / 4 * 80.0F;
         int id = Ui.id("chess-level", i);
         if (ui.tap(id, x, y, 81.0F, 72.0F)) {
            this.level = i;
            this.store("level", i);
            Sounds.play(Sounds.TICK);
         }

         boolean on = i == this.level;
         if (on) {
            c.rect(x, y, 81.0F, 72.0F, 20.0F, 0xFFF3EBDD);
         } else {
            c.rect(x, y, 81.0F, 72.0F, 20.0F, 0x24FFFFFF);
         }

         c.centered(Face.BOLD, 28.0F, Integer.toString(i), x + 40.5F, y + 36.0F, on ? BROWN : Look.WHITE);
      }

      String[] en = {"Just learning", "Makes many mistakes", "Easy", "Casual player", "Solid", "Good club player", "Strong", "Everything it has"};
      String[] de = {"Lernt noch", "Macht viele Fehler", "Leicht", "Gelegenheitsspieler", "Ordentlich", "Guter Vereinsspieler", "Stark", "Alles, was es kann"};
      c.centered(Face.TEXT, 15.0F, Tx.t(en[this.level - 1], de[this.level - 1]), 195.0F, 348.0F, 0xCCFFFFFF);
      c.bold(16.0F, Tx.t("You play", "Du spielst"), 28.0F, 402.0F, Look.WHITE);
      String[] names = {Tx.t("White", "Weiß"), Tx.t("Random", "Zufall"), Tx.t("Black", "Schwarz")};
      for (int i = 0; i < 3; i++) {
         float x = 24.0F + i * 116.0F;
         int id = Ui.id("chess-side", i);
         if (ui.tap(id, x, 418.0F, 110.0F, 112.0F)) {
            this.side = i;
            this.store("side", i);
            Sounds.play(Sounds.TICK);
         }

         if (i == this.side) {
            c.rect(x, 418.0F, 110.0F, 112.0F, 22.0F, 0x40FFE9CC);
            c.stroke(x, 418.0F, 110.0F, 112.0F, 22.0F, 2.0F, 0xFFF3EBDD);
         } else {
            c.rect(x, 418.0F, 110.0F, 112.0F, 22.0F, 0x24FFFFFF);
         }

         if (i != 2) {
            SHEET.draw(c, id(Chess.KING, true), x + (i == 1 ? 38.0F : 55.0F), 464.0F, 1.2F);
         }

         if (i != 0) {
            SHEET.draw(c, id(Chess.KING, false), x + (i == 1 ? 72.0F : 55.0F), 464.0F, 1.2F);
         }

         c.centered(Face.BOLD, 14.0F, names[i], x + 55.0F, 512.0F, Look.WHITE);
      }

      if (this.wide(ui, "-play", Icon.PLAY, Tx.t("Start", "Los"), 580.0F, true)) {
         this.leavePal();
         this.fresh(BOT, this.side == 1 ? this.random.nextBoolean() : this.side == 0);
         this.keep();
         this.wait = 0.8F;
         this.page = Page.BOARD;
      }
   }

   private void onlinePage(Ui ui) {
      Canvas c = ui.c;
      this.head(ui, Tx.t("Play online", "Online spielen"));
      float y = 132.0F;
      if (!Lichess.trouble().isEmpty()) {
         c.rect(24.0F, y, 342.0F, 50.0F, 18.0F, 0x40FFB13D);
         c.centered(Face.TEXT, 13.5F, Type.fit(Face.TEXT, 13.5F, Lichess.say(Lichess.trouble()), 320.0F), 195.0F, y + 25.0F, 0xFFFFE2B0);
      }

      y = 200.0F;
      switch (Lichess.state()) {
         case OUT -> {
            SHEET.draw(c, id(Chess.QUEEN, true), 195.0F, y + 40.0F, 2.2F);
            c.centered(Face.BOLD, 22.0F, Tx.t("Connect your account", "Verbinde dein Konto"), 195.0F, y + 128.0F, Look.WHITE);
            c.paragraph(
               Face.TEXT,
               14.5F,
               Tx.t(
                  "Lichess is a free chess site. Its sign-in page opens in the browser of your PC. Allow it there, then come back. Vexor never sees your password, and your access stays encrypted on this PC. This app is not made by Lichess.",
                  "Lichess ist eine kostenlose Schachseite. Ihre Anmeldung öffnet sich im Browser deines PCs. Stimm dort zu und komm dann zurück. Vexor sieht dein Passwort nie, und dein Zugang bleibt verschlüsselt auf diesem PC. Diese App ist nicht von Lichess."
               ),
               36.0F, y + 164.0F, Canvas.W - 72.0F, 20.0F, 0xB3FFFFFF, true
            );
            if (this.wide(ui, "-connect", Icon.LINK, Tx.t("Sign in at Lichess", "Bei Lichess anmelden"), y + 310.0F, true)) {
               Lichess.connect();
            }
         }
         case ASKING -> {
            ui.spinner(195.0F, y + 60.0F, 18.0F, Look.WHITE);
            c.centered(Face.BOLD, 21.0F, Tx.t("Waiting for your browser", "Warte auf deinen Browser"), 195.0F, y + 128.0F, Look.WHITE);
            c.paragraph(Face.TEXT, 14.5F, Tx.t("Say yes on the page of Lichess and come back to Minecraft.", "Stimm auf der Seite von Lichess zu und komm zurück zu Minecraft."), 50.0F, y + 162.0F, 290.0F, 20.0F, 0xB3FFFFFF, true);
            if (this.wide(ui, "-again", Icon.GLOBE, Tx.t("Open page again", "Seite noch einmal öffnen"), y + 230.0F, false)) {
               Lichess.again();
            }

            if (this.wide(ui, "-cancel", Icon.CLOSE, Tx.t("Cancel", "Abbrechen"), y + 298.0F, false)) {
               Lichess.cancel();
            }
         }
         case IN -> this.lobby(ui);
      }
   }

   private void lobby(Ui ui) {
      Canvas c = ui.c;
      c.rect(24.0F, 196.0F, 342.0F, 62.0F, 20.0F, 0x24FFFFFF);
      c.icon(Icon.USER, 54.0F, 227.0F, 24.0F, 0xFFF3EBDD);
      c.bold(17.0F, Type.fit(Face.BOLD, 17.0F, Lichess.name(), 180.0F), 78.0F, 233.0F, Look.WHITE);
      if (ui.button(Ui.id("chess-out"), Tx.t("Disconnect", "Trennen"), 256.0F, 209.0F, 98.0F, 36.0F, Ui.GHOST)) {
         Lichess.disconnect();
         this.netId = "";
         this.netMoves = "";
         if (this.mode == NET) {
            this.loaded = false;
         }

         return;
      }

      if (Lichess.seeking()) {
         ui.spinner(195.0F, 350.0F, 18.0F, Look.WHITE);
         c.centered(Face.BOLD, 21.0F, Tx.t("Looking for an opponent", "Suche einen Gegner"), 195.0F, 408.0F, Look.WHITE);
         c.centered(Face.TEXT, 14.5F, Tx.t("Keep this page open", "Lass diese Seite offen"), 195.0F, 436.0F, 0xB3FFFFFF);
         if (this.wide(ui, "-stop", Icon.CLOSE, Tx.t("Stop looking", "Suche beenden"), 480.0F, false)) {
            Lichess.stopSeek();
         }

         return;
      }

      c.bold(16.0F, Tx.t("Against a real player", "Gegen einen echten Spieler"), 28.0F, 296.0F, Look.WHITE);
      int[][] clocks = {{10, 0}, {15, 10}, {30, 0}};
      boolean rated = Data.flag(this.save(), "rated", false);
      for (int i = 0; i < 3; i++) {
         float x = 24.0F + i * 116.0F;
         int id = Ui.id("chess-clock", i);
         boolean hit = ui.tap(id, x, 312.0F, 110.0F, 84.0F);
         c.push();
         c.scale(1.0F - ui.press(id) * 0.04F, x + 55.0F, 354.0F);
         c.rect(x, 312.0F, 110.0F, 84.0F, 22.0F, 0x24FFFFFF);
         c.stroke(x, 312.0F, 110.0F, 84.0F, 22.0F, 1.0F, 0x33FFE9CC);
         c.centered(Face.BOLD, 25.0F, clocks[i][0] + "+" + clocks[i][1], x + 55.0F, 346.0F, Look.WHITE);
         c.centered(Face.TEXT, 12.0F, Tx.t("minutes", "Minuten"), x + 55.0F, 374.0F, 0xCCFFFFFF);
         c.pop();
         if (hit) {
            Lichess.seek(clocks[i][0], clocks[i][1], rated);
         }
      }

      c.text(15.0F, Tx.t("Rated games", "Mit Wertung"), 28.0F, 430.0F, 0xE6FFFFFF);
      if (ui.toggle(Ui.id("chess-rated"), rated, 306.0F, 410.0F)) {
         this.store("rated", !rated);
      }

      c.bold(16.0F, Tx.t("Against the computer of Lichess", "Gegen den Computer von Lichess"), 28.0F, 486.0F, Look.WHITE);
      for (int i = 1; i <= 8; i++) {
         float x = 24.0F + (i - 1) * 43.0F;
         if (ui.tap(Ui.id("chess-ai", i), x, 502.0F, 40.0F, 46.0F)) {
            Lichess.computer(i);
            ui.toast(Tx.t("Starting…", "Es geht los…"));
         }

         c.rect(x, 502.0F, 40.0F, 46.0F, 14.0F, 0x33FFFFFF);
         c.centered(Face.BOLD, 18.0F, Integer.toString(i), x + 20.0F, 525.0F, Look.WHITE);
      }

      c.paragraph(
         Face.TEXT,
         13.0F,
         Tx.t(
            "In online games the phone gives no hints. Lichess allows other apps games with ten minutes or more.",
            "In Online-Partien gibt das Handy keine Tipps. Lichess erlaubt anderen Apps Partien ab zehn Minuten."
         ),
         36.0F, 590.0F, Canvas.W - 72.0F, 18.0F, 0x99FFFFFF, true
      );
   }

   // ------------------------------------------------------------ Brett

   private float squareX(int s) {
      return LEFT + (this.white ? s % 8 : 7 - s % 8) * CELL;
   }

   private float squareY(int s) {
      return TOP + (this.white ? s / 8 : 7 - s / 8) * CELL;
   }

   private static int id(int piece, boolean white) {
      return piece + (white ? 0 : 10);
   }

   private void boardPage(Ui ui) {
      Canvas c = ui.c;
      Lichess.Game g = this.mode == NET ? Lichess.game() : null;
      if (this.mode == NET && !Lichess.trouble().isEmpty()) {
         ui.toast(Lichess.say(Lichess.trouble()));
         Lichess.forgive();
      }

      if (this.mode == NET && g == null) {
         // Getrennt oder von Lichess vergessen
         this.netId = "";
         this.netMoves = "";
         this.loaded = false;
         this.page = Page.ONLINE;
         return;
      }

      this.slide = Math.min(1.0F, this.slide + ui.dt / (this.flat() ? 0.16F : 0.34F));
      this.shock = Math.max(0.0F, this.shock - ui.dt * 2.2F);
      if (this.flat()) {
         this.flatBoard(ui);
      } else {
         this.deepBoard(ui);
      }

      this.head(ui, this.mode == NET ? "Lichess" : this.mode == PAL ? Tx.t("Against a friend", "Gegen einen Freund") : this.mode == TWO ? Tx.t("Two players", "Zu zweit") : Tx.t("Level ", "Stufe ") + this.level);
      if (ui.tap(Ui.id("chess-view"), 334.0F, 58.0F, 44.0F, 40.0F)) {
         this.store("flat", !this.flat());
         Sounds.play(Sounds.TICK);
      }

      c.circle(356.0F, 78.0F, 18.0F, 0x33FFFFFF);
      c.centered(Face.BOLD, 13.0F, this.flat() ? "3D" : "2D", 356.0F, 78.0F, Look.WHITE);
      this.player(ui, !this.white, 152.0F, g);
      this.player(ui, this.white, TOP + CELL * 8.0F + 14.0F, g);
      this.list(c);
      this.tools(ui, g);
      if (this.promo != 0) {
         this.promote(ui);
      }

      if (this.over()) {
         this.end(ui, g);
      } else {
         this.overFor = 0.0F;
      }
   }

   private boolean flat() {
      return Data.flag(this.save(), "flat", false);
   }

   private void deepBoard(Ui ui) {
      Canvas c = ui.c;
      ChessStage s = this.stage;
      // Die Kamera schwenkt auf die eigene Seite und sinkt beim Matt zum Koenig.
      float goal = this.white ? 0.0F : 180.0F;
      this.turn += (goal - this.turn) * (1.0F - (float)Math.exp(-ui.dt * 4.5F));
      this.lean += ((this.over() ? 0.0F : 1.0F) - this.lean) * (1.0F - (float)Math.exp(-ui.dt * 1.6F));
      float shake = this.shock * this.shock * 0.05F;
      s.camera(this.turn + (float)Math.sin(ui.time * 0.35F) * 1.2F + (1.0F - this.lean) * (float)Math.sin(ui.time * 0.25F) * 24.0F, 36.0F + this.lean * 17.0F, 20.7F, 53.0F,
         (float)Math.sin(ui.time * 61.0F) * shake, (float)Math.cos(ui.time * 53.0F) * shake, -18.0F);
      s.board();
      int king = this.chess.check() ? this.chess.king(this.chess.white) : -1;
      if (this.slideTo >= 0) {
         s.tint(this.slideFrom, 0x40FFC23D);
         s.tint(this.slideTo, 0x59FFC23D);
      }

      if (this.from >= 0) {
         s.tint(this.from, 0x8C3FA66B);
         for (int m : this.legal) {
            if ((m & 63) == this.from && (m >> 12 == 0 || m >> 12 == Chess.QUEEN)) {
               int to = m >> 6 & 63;
               s.target(to, this.chess.at[to] != 0, 0xD93FA66B);
            }
         }
      }

      if (king >= 0) {
         s.pool(ChessStage.fieldX(king), 0.011F, ChessStage.fieldZ(king), 0.95F, 0.95F, 0xFFFF2F3A, false);
         s.tint(king, 0x66E0303C);
      }

      int loser = !this.over() || this.fallen() == 0 ? -1 : this.chess.king(this.fallen() > 0);
      for (int i = 0; i < 64; i++) {
         int p = this.chess.at[i];
         if (p == 0 || i == this.slideTo && this.slide < 1.0F) {
            continue;
         }

         float up = ui.anim(Ui.id("chess-up", i), i == this.from ? 1.0F : 0.0F, 14.0F) * 0.16F;
         float fall = 0.0F;
         if (i == loser) {
            float t = Math.max(0.0F, Math.min(1.0F, (this.overFor - 0.25F) / 0.55F));
            fall = t * t;
         }

         s.piece(Math.abs(p), p > 0, ChessStage.fieldX(i), up, ChessStage.fieldZ(i), fall, 1.0F);
      }

      if (this.slideTo >= 0 && this.slide < 1.0F) {
         float k = Ui.ease(this.slide);
         float x = ChessStage.fieldX(this.slideTo);
         float z = ChessStage.fieldZ(this.slideTo);
         if (this.ghost != 0 && this.slide < 0.7F) {
            s.piece(Math.abs(this.ghost), this.ghost > 0, x, 0.0F, z, 0.0F, 1.0F);
         }

         int p = this.chess.at[this.slideTo];
         float x0 = ChessStage.fieldX(this.slideFrom);
         float z0 = ChessStage.fieldZ(this.slideFrom);
         float far = (float)Math.hypot(x - x0, z - z0);
         float hop = (float)Math.sin(Math.PI * k) * (0.28F + far * 0.07F + (Math.abs(p) == Chess.KNIGHT || this.ghost != 0 ? 0.55F : 0.0F));
         s.piece(Math.abs(p), p > 0, x0 + (x - x0) * k, hop, z0 + (z - z0) * k, 0.0F, 1.0F);
         if (this.ghost != 0 && this.slide >= 0.7F && this.taken <= 0.0F) {
            // Die geschlagene Figur zerspringt.
            this.taken = 1.0F;
            this.shock = 1.0F;
            int one = this.ghost > 0 ? ChessStage.IVORY : 0xFF6B4F42;
            s.burst(x, 0.45F, z, 46, 3.4F, 0.75F, 0.055F, 9.0F, one, Canvas.mix(one, 0xFF000000, 0.35F));
         }
      } else {
         this.taken = 0.0F;
      }

      s.sparks(ui.dt, 0.0F, 0.0F);
      c.layer(s.finish(), 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, -1);
      c.vertical(0.0F, 0.0F, Canvas.W, 150.0F, 0.0F, 0xCC0D0A09, 0x000D0A09);
      c.vertical(0.0F, 590.0F, Canvas.W, 110.0F, 0.0F, 0x000D0A09, 0xCC0D0A09);
      c.rect(0.0F, 699.5F, Canvas.W, Canvas.H - 699.5F, 0.0F, 0xCC0D0A09);
      for (int i = 0; i < 8; i++) {
         float[] a = s.spot(i - 3.5F, 0.0F, this.white ? 4.22F : -4.22F);
         float[] b = s.spot(this.white ? -4.22F : 4.22F, 0.0F, i - 3.5F);
         if (this.lean > 0.95F) {
            c.centered(Face.BOLD, 10.0F, "" + (char)('a' + i), a[0], a[1], 0xB3F3DFC0);
            c.centered(Face.BOLD, 10.0F, Integer.toString(8 - i), b[0], b[1], 0xB3F3DFC0);
         }
      }

      if (ui.tap(Ui.id("chess-deep"), 0.0F, 200.0F, Canvas.W, 390.0F)) {
         int floor = s.ground(ui.startX(), ui.startY());
         int body = s.touched(ui.startX(), ui.startY(), this.chess.at);
         // Steht eine Figur vor dem gemeinten Feld, zaehlt das Feld, wenn nur dorthin gezogen werden darf.
         // Und verdeckt eine Figur, die gar nicht ziehen kann, eine dahinter, die es kann, ist die hintere gemeint.
         boolean behind = floor >= 0 && (this.reaches(floor) && !this.reaches(body) || this.moves(floor) && !this.moves(body) && !this.reaches(body));
         int hit = body >= 0 && !behind ? body : floor;
         if (hit >= 0) {
            this.tapped(hit);
         }
      }
   }

   /** Ob die Figur auf diesem Feld gerade ziehen darf. */
   private boolean moves(int square) {
      for (int m : this.legal) {
         if ((m & 63) == square) {
            return true;
         }
      }

      return false;
   }

   private boolean reaches(int square) {
      if (this.from >= 0) {
         for (int m : this.legal) {
            if ((m & 63) == this.from && (m >> 6 & 63) == square) {
               return true;
            }
         }
      }

      return false;
   }

   /** Wessen Koenig umfaellt: 1 Weiss, -1 Schwarz, 0 keiner. */
   private int fallen() {
      if (this.mode == NET) {
         Lichess.Game g = Lichess.game();
         return g == null ? 0 : g.winner.equals("white") ? -1 : g.winner.equals("black") ? 1 : 0;
      }

      if (this.mode == PAL && this.palEnd != 0) {
         return this.palEnd == 3 ? 0 : this.palEnd == 1 == this.white ? 1 : -1;
      }

      if (this.gaveUp) {
         return this.mode == BOT ? this.white ? 1 : -1 : this.chess.white ? 1 : -1;
      }

      return this.state == Chess.MATE ? this.chess.white ? 1 : -1 : 0;
   }

   private void flatBoard(Ui ui) {
      Canvas c = ui.c;
      c.shadow(LEFT, TOP + 8.0F, CELL * 8.0F, CELL * 8.0F, 10.0F, 26.0F, 0x99000000);
      c.rect(LEFT - 5.0F, TOP - 5.0F, CELL * 8.0F + 10.0F, CELL * 8.0F + 10.0F, 9.0F, 0xFF4A3226);
      int king = this.chess.check() ? this.chess.king(this.chess.white) : -1;
      for (int s = 0; s < 64; s++) {
         float x = this.squareX(s);
         float y = this.squareY(s);
         boolean dark = (s % 8 + s / 8) % 2 == 1;
         c.rect(x, y, CELL + 0.2F, CELL + 0.2F, 0.0F, dark ? DARK : LIGHT);
         if (this.slideTo >= 0 && (s == this.slideTo || s == this.slideFrom)) {
            c.rect(x, y, CELL, CELL, 0.0F, 0x66FFD84A);
         }

         if (s == this.from) {
            c.rect(x, y, CELL, CELL, 0.0F, 0x804FBF7F);
         }

         if (s == king) {
            c.shadow(x + 8.0F, y + 8.0F, CELL - 16.0F, CELL - 16.0F, 15.0F, 16.0F, 0xE6FF3B4E);
         }

         if (ui.tap(Ui.id("chess-square", s), x, y, CELL, CELL)) {
            this.tapped(s);
         }

         if (this.white ? s % 8 == 0 : s % 8 == 7) {
            c.bold(9.5F, Integer.toString(8 - s / 8), x + 3.0F, y + 11.0F, dark ? LIGHT : DARK);
         }

         if (this.white ? s / 8 == 7 : s / 8 == 0) {
            c.right(Face.BOLD, 9.5F, "" + (char)('a' + s % 8), x + CELL - 3.0F, y + CELL - 3.5F, dark ? LIGHT : DARK);
         }
      }

      for (int s = 0; s < 64; s++) {
         int p = this.chess.at[s];
         if (p == 0 || s == this.slideTo && this.slide < 1.0F) {
            continue;
         }

         SHEET.draw(c, id(Math.abs(p), p > 0), this.squareX(s) + CELL * 0.5F, this.squareY(s) + CELL * 0.5F - (s == this.from ? 3.0F : 0.0F), 0.82F);
      }

      if (this.slideTo >= 0 && this.slide < 1.0F) {
         float k = Ui.ease(this.slide);
         if (this.ghost != 0) {
            SHEET.draw(c, id(Math.abs(this.ghost), this.ghost > 0), this.squareX(this.slideTo) + CELL * 0.5F, this.squareY(this.slideTo) + CELL * 0.5F, 0.82F, Look.alpha(Look.WHITE, 1.0F - k));
         }

         int p = this.chess.at[this.slideTo];
         float x0 = this.squareX(this.slideFrom);
         float y0 = this.squareY(this.slideFrom);
         SHEET.draw(c, id(Math.abs(p), p > 0), x0 + (this.squareX(this.slideTo) - x0) * k + CELL * 0.5F, y0 + (this.squareY(this.slideTo) - y0) * k + CELL * 0.5F, 0.86F);
      }

      if (this.from >= 0) {
         for (int m : this.legal) {
            if ((m & 63) == this.from && (m >> 12 == 0 || m >> 12 == Chess.QUEEN)) {
               int to = m >> 6 & 63;
               float x = this.squareX(to) + CELL * 0.5F;
               float y = this.squareY(to) + CELL * 0.5F;
               if (this.chess.at[to] != 0) {
                  c.ring(x, y, CELL * 0.43F, 4.0F, 0.0F, 1.0F, 0xCC3FA66B);
               } else {
                  c.circle(x, y, 7.0F, 0xCC3FA66B);
               }
            }
         }
      }
   }

   private void player(Ui ui, boolean white, float y, Lichess.Game g) {
      Canvas c = ui.c;
      String name = this.mode == NET && g != null ? white ? g.white : g.black
         : this.mode == TWO ? white ? Tx.t("White", "Weiß") : Tx.t("Black", "Schwarz")
         : white == this.white ? com.vexor.phone.Me.name() : this.mode == PAL ? this.duel.who.name : Tx.t("Computer", "Computer");
      boolean turn = this.chess.white == white && !this.over();
      c.rect(LEFT, y, CELL * 8.0F, 44.0F, 14.0F, turn ? 0xD93A2D26 : 0xB31A1411);
      if (turn) {
         c.stroke(LEFT, y, CELL * 8.0F, 44.0F, 14.0F, 1.2F, 0x80F3DFC0);
      }

      SHEET.draw(c, id(Chess.PAWN, white), LEFT + 22.0F, y + 21.0F, 0.7F);
      int lead = 0;
      int[] left = new int[7];
      for (int p : this.chess.at) {
         lead += Integer.signum(p) * new int[]{0, 1, 3, 3, 5, 9, 0}[Math.abs(p)];
         if (p != 0 && p > 0 != white) {
            left[Math.abs(p)]++;
         }
      }

      // Geschlagene Figuren
      float x = LEFT + 48.0F;
      int[] full = {0, 8, 2, 2, 2, 1, 0};
      for (int k = Chess.QUEEN; k >= Chess.PAWN; k--) {
         for (int i = left[k]; i < full[k]; i++) {
            SHEET.draw(c, id(k, !white), x, y + 32.0F, 0.33F);
            x += 9.0F;
         }
      }

      int own = white ? lead : -lead;
      if (own > 0) {
         c.bold(11.0F, "+" + own, x, y + 36.0F, 0xB3FFFFFF);
      }

      c.bold(15.0F, Type.fit(Face.BOLD, 15.0F, name, 170.0F), LEFT + 42.0F, y + (x > LEFT + 48.0F || own > 0 ? 20.0F : 27.0F), Look.WHITE);
      if (g != null && g.whiteTime >= 0L) {
         long time = white ? g.whiteTime : g.blackTime;
         int moves = g.moves.isBlank() ? 0 : g.moves.trim().split(" ").length;
         if (turn && !g.over() && moves >= 2) {
            time -= System.currentTimeMillis() - g.at;
         }

         time = Math.max(0L, time) / 1000L;
         String s = time / 60L + ":" + (time % 60L < 10L ? "0" : "") + time % 60L;
         c.rect(LEFT + CELL * 8.0F - 78.0F, y + 7.0F, 70.0F, 30.0F, 10.0F, time < 30L && turn ? 0xCCE0344A : turn ? 0xCC3FA66B : 0x40000000);
         c.centered(Face.BOLD, 17.0F, s, LEFT + CELL * 8.0F - 43.0F, y + 22.0F, Look.WHITE);
      } else if (this.mode == PAL && white != this.white && !this.over() && !this.duel.there()) {
         c.right(Face.TEXT, 12.0F, Tx.t("reconnecting …", "verbindet neu …"), LEFT + CELL * 8.0F - 12.0F, y + 26.0F, 0xFFFFC46B);
      } else if (this.busy && white != this.white) {
         ui.spinner(LEFT + CELL * 8.0F - 24.0F, y + 22.0F, 8.0F, 0xCCFFFFFF);
      }
   }

   private void list(Canvas c) {
      float y = TOP + CELL * 8.0F + 70.0F;
      c.rect(LEFT, y, CELL * 8.0F, 30.0F, 12.0F, 0x33000000);
      StringBuilder b = new StringBuilder();
      int from = Math.max(0, (this.said.size() - 5) / 2 * 2);
      for (int i = from; i < this.said.size(); i++) {
         b.append(i % 2 == 0 ? (i / 2 + 1) + ". " : "").append(this.said.get(i)).append("  ");
      }

      String s = this.said.isEmpty() ? Tx.t("White begins", "Weiß beginnt") : b.toString().trim();
      c.centered(Face.TEXT, 13.5F, Type.fit(Face.TEXT, 13.5F, s, 350.0F), 195.0F, y + 15.0F, 0xCCFFFFFF);
   }

   private void tools(Ui ui, Lichess.Game g) {
      if (this.over()) {
         return;
      }

      Canvas c = ui.c;
      float y = 712.0F;
      if (this.surrender) {
         c.centered(Face.BOLD, 15.0F, Tx.t("Really give up?", "Wirklich aufgeben?"), 195.0F, y - 4.0F, Look.WHITE);
         if (ui.button(Ui.id("chess-yes"), Tx.t("Give up", "Aufgeben"), 40.0F, y + 12.0F, 150.0F, 46.0F, Ui.DANGER)) {
            this.surrender = false;
            if (this.mode == NET) {
               Lichess.resign();
            } else if (this.mode == PAL) {
               this.tell("giveup", 1);
               this.palEnd = 1;
            } else {
               this.halt();
               this.gaveUp = true;
               this.keep();
            }
         }

         if (ui.button(Ui.id("chess-no"), Tx.t("Play on", "Weiterspielen"), 200.0F, y + 12.0F, 150.0F, 46.0F, Ui.SECONDARY)) {
            this.surrender = false;
         }

         return;
      }

      if (g != null && g.offered || this.mode == PAL && this.palOffer) {
         c.centered(Face.BOLD, 15.0F, Tx.t("Your opponent offers a draw", "Dein Gegner bietet Remis an"), 195.0F, y - 4.0F, Look.WHITE);
         if (ui.button(Ui.id("chess-draw-yes"), Tx.t("Accept", "Annehmen"), 40.0F, y + 12.0F, 150.0F, 46.0F, Ui.PRIMARY)) {
            this.answer(true);
         }

         if (ui.button(Ui.id("chess-draw-no"), Tx.t("Decline", "Ablehnen"), 200.0F, y + 12.0F, 150.0F, 46.0F, Ui.SECONDARY)) {
            this.answer(false);
         }

         return;
      }

      if (ui.button(Ui.id("chess-resign"), Tx.t("Give up", "Aufgeben"), Icon.FLAG, 24.0F, y + 6.0F, 166.0F, 48.0F, Ui.SECONDARY, !this.moves.isEmpty())) {
         this.surrender = true;
      }

      if (this.mode == NET || this.mode == PAL) {
         if (ui.button(Ui.id("chess-offer"), Tx.t("Offer draw", "Remis anbieten"), 200.0F, y + 6.0F, 166.0F, 48.0F, Ui.SECONDARY)) {
            if (this.mode == PAL) {
               this.tell("offer", 1);
            } else {
               Lichess.draw(true);
            }

            ui.toast(Tx.t("Draw offered", "Remis angeboten"));
         }
      } else if (ui.button(Ui.id("chess-undo"), Tx.t("Take back", "Zurücknehmen"), Icon.REPEAT, 200.0F, y + 6.0F, 166.0F, 48.0F, Ui.SECONDARY, this.moves.size() > (this.mode == BOT && !this.white ? 1 : 0))) {
         this.undo();
      }
   }

   private void leavePal() {
      if (this.duel != null) {
         this.duel.leave();
         this.duel = null;
      }

      this.palEnd = 0;
   }

   private void answer(boolean yes) {
      if (this.mode == PAL) {
         this.palOffer = false;
         this.tell("draw", yes ? 1 : 0);
         if (yes) {
            this.palEnd = 3;
         }
      } else {
         Lichess.draw(yes);
      }
   }

   private void undo() {
      this.halt();
      int n = this.mode == TWO ? 1 : this.chess.white == this.white ? 2 : 1;
      for (int i = 0; i < n && !this.moves.isEmpty(); i++) {
         this.chess.unmake();
         this.moves.remove(this.moves.size() - 1);
         this.said.remove(this.said.size() - 1);
      }

      this.from = -1;
      this.slide = 1.0F;
      this.slideTo = -1;
      this.look();
      this.keep();
      Sounds.effect(Sounds.PIECE, 0.6F, 1.3F);
   }

   private void promote(Ui ui) {
      Canvas c = ui.c;
      if (ui.block(Ui.id("chess-veil"), 0.0F, 0.0F, Canvas.W, Canvas.H - 26.0F)) {
         this.promo = 0;
         return;
      }

      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0x99060410);
      c.rect(35.0F, 340.0F, 320.0F, 126.0F, 28.0F, 0xFF241B17);
      c.centered(Face.BOLD, 16.0F, Tx.t("Turn the pawn into", "Der Bauer wird zu"), 195.0F, 364.0F, Look.WHITE);
      int[] kinds = {Chess.QUEEN, Chess.ROOK, Chess.BISHOP, Chess.KNIGHT};
      for (int i = 0; i < 4; i++) {
         float x = 49.0F + i * 74.0F;
         boolean hit = ui.tap(Ui.id("chess-promo", i), x, 384.0F, 68.0F, 68.0F);
         c.rect(x, 384.0F, 68.0F, 68.0F, 18.0F, 0xFF6B4A36);
         SHEET.draw(c, id(kinds[i], this.chess.white), x + 34.0F, 418.0F, 1.1F);
         if (hit) {
            this.choose(this.promo | kinds[i] << 12);
            return;
         }
      }
   }

   private void end(Ui ui, Lichess.Game g) {
      Canvas c = ui.c;
      this.overFor += ui.dt;
      String head;
      String why = "";
      int winner;
      if (g != null) {
         winner = g.winner.equals("white") ? 1 : g.winner.equals("black") ? -1 : 0;
         why = switch (g.status) {
            case "mate" -> Tx.t("Checkmate", "Schachmatt");
            case "resign" -> Tx.t("Given up", "Aufgegeben");
            case "outoftime" -> Tx.t("Time is up", "Zeit abgelaufen");
            case "aborted" -> Tx.t("Game was called off", "Partie abgebrochen");
            case "stalemate" -> Tx.t("Stalemate", "Patt");
            case "timeout" -> Tx.t("Opponent left", "Gegner ist weg");
            default -> "";
         };
      } else {
         winner = this.gaveUp || this.state == Chess.MATE ? this.chess.white ? -1 : 1 : 0;
         why = this.gaveUp ? Tx.t("Given up", "Aufgegeben") : switch (this.state) {
            case Chess.MATE -> Tx.t("Checkmate", "Schachmatt");
            case Chess.STALE -> Tx.t("Stalemate: no move left", "Patt: kein Zug mehr möglich");
            case Chess.THREE -> Tx.t("Same position three times", "Dreimal die gleiche Stellung");
            case Chess.FIFTY -> Tx.t("Fifty moves without progress", "Fünfzig Züge ohne Fortschritt");
            default -> Tx.t("Not enough pieces to win", "Zu wenig Figuren für ein Matt");
         };
      }

      if (this.gaveUp && this.mode == BOT) {
         winner = this.white ? -1 : 1;
      }

      if (this.mode == PAL && this.palEnd != 0) {
         winner = this.palEnd == 3 ? 0 : this.palEnd == 1 == this.white ? -1 : 1;
         why = switch (this.palEnd) {
            case 3 -> Tx.t("You agreed on a draw", "Ihr habt euch auf Remis geeinigt");
            case 4 -> this.duel.text();
            default -> Tx.t("Given up", "Aufgegeben");
         };
      }

      boolean won = this.mode != TWO && winner == (this.white ? 1 : -1);
      if (winner == 0) {
         head = Tx.t("Draw", "Remis");
      } else if (this.mode == TWO) {
         head = winner > 0 ? Tx.t("White wins", "Weiß gewinnt") : Tx.t("Black wins", "Schwarz gewinnt");
      } else {
         head = won ? Tx.t("You win!", "Du gewinnst!") : Tx.t("You lost", "Verloren");
      }

      if (!this.counted) {
         this.counted = true;
         if (won) {
            this.store("won", this.stored("won") + 1L);
            earn(this.mode == BOT ? 4L + this.level * 3L : this.mode == PAL ? this.moves.size() < 12 ? 0L : 12L : 15L);
         }

         Sounds.effect(won ? Sounds.RECORD_BEST : Sounds.CLOSE, 0.6F, 1.0F);
      }

      float in = Ui.ease((this.overFor - 0.5F) / 0.35F);
      if (in <= 0.0F) {
         return;
      }

      c.push();
      c.alpha(in);
      c.translate(0.0F, (1.0F - in) * 60.0F);
      ui.block(Ui.id("chess-end"), 16.0F, 650.0F, 358.0F, 160.0F);
      c.shadow(20.0F, 660.0F, 350.0F, 148.0F, 28.0F, 26.0F, 0xB3000000);
      c.rect(20.0F, 656.0F, 350.0F, 150.0F, 28.0F, 0xF2241B17);
      c.centered(Face.BOLD, 24.0F, head, 195.0F, 684.0F, won ? 0xFFFFD84A : Look.WHITE);
      c.centered(Face.TEXT, 14.0F, why, 195.0F, 710.0F, 0xB3FFFFFF);
      boolean gone = this.mode == PAL && this.duel.state() == Duel.State.OVER;
      String next = this.mode != PAL || gone ? Tx.t("New game", "Neues Spiel") : this.againMine ? Tx.t("Waiting …", "Warte …") : this.againTheirs ? Tx.t("Accept rematch", "Revanche annehmen") : Tx.t("Rematch", "Revanche");
      if (ui.button(Ui.id("chess-new"), next, null, 36.0F, 736.0F, 154.0F, 48.0F, Ui.PRIMARY, this.mode != PAL || gone || !this.againMine)) {
         if (gone) {
            this.quit();
            this.page = Page.FRIEND;
         } else if (this.mode == PAL) {
            this.againMine = true;
            this.tell("again", 1);
            this.rematch();
         } else if (this.mode == NET) {
            Lichess.leave();
            this.netId = "";
            this.netMoves = "";
            this.loaded = false;
            this.page = Page.ONLINE;
         } else {
            this.fresh(this.mode, this.mode == TWO || this.side == 1 ? this.mode == TWO || this.random.nextBoolean() : this.side == 0);
            this.keep();
            this.wait = 0.8F;
         }
      } else if (ui.button(Ui.id("chess-home"), Tx.t("Home", "Startseite"), 200.0F, 736.0F, 154.0F, 48.0F, Ui.SECONDARY)) {
         if (this.mode == NET) {
            Lichess.leave();
            this.netId = "";
            this.netMoves = "";
            this.loaded = false;
         } else if (this.mode == PAL) {
            this.quit();
         }

         this.page = Page.HOME;
      }

      c.pop();
   }

   // ------------------------------------------------------------ Figuren flach gezeichnet

   private static void paint(Sheet s) {
      for (int side = 0; side < 2; side++) {
         boolean white = side == 0;
         for (int k = Chess.PAWN; k <= Chess.KING; k++) {
            int kind = k;
            s.put(id(k, white), 50.0F, 50.0F, p -> ChessStage.flat(p, kind, white));
         }
      }
   }
}
