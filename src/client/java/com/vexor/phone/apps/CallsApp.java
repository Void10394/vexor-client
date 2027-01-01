package com.vexor.phone.apps;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.PhoneApps;
import com.vexor.phone.Prefs;
import com.vexor.phone.audio.Speaker;
import com.vexor.phone.cam.Lens;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Call;
import com.vexor.phone.net.Call.State;
import com.vexor.phone.net.Cloud;
import com.vexor.phone.net.Mailbox;
import com.vexor.phone.net.Near;
import com.vexor.phone.net.Person;
import com.vexor.phone.net.Social;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Nav;
import com.vexor.phone.ui.Note;
import com.vexor.phone.ui.Os;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Spring;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.ArrayList;
import java.util.List;

/**
 * Anrufe mit Freunden, egal auf welchem Minecraft-Server sie spielen. Es gibt sie zweimal: einmal fuer Videoanrufe und als
 * Telefon fuer reine Sprachanrufe. Beide teilen sich die Anrufliste des Servers, jede zeigt davon ihren Teil. Im Telefon liegt
 * ausserdem die Mailbox.
 */
public final class CallsApp extends App {
   private static final class Page {
      final Scroll scroll = new Scroll();
      final Contact contact;
      float content = 600.0F;

      Page(Contact contact) {
         this.contact = contact;
      }
   }

   private record Entry(long id, Person who, boolean out, long at, boolean video, long seconds, String how) {
      boolean missed() {
         return !this.out && this.how.equals("missed");
      }
   }

   private static final int RECENT = 1;
   private static final int MAIL = 2;
   private static final int OWN = Ui.id("call-own");
   private static final int SCREEN = Ui.id("call-screen");
   private static final int CALM = 0x33FFFFFF;
   /** Die letzten Anrufe beider Arten, der neueste zuerst. */
   private static List<Entry> all = List.of();
   private static boolean loaded;
   private static boolean loading;
   private static long retryAt;
   private static long owner;

   private final boolean video;
   private final Nav<Page> nav = new Nav<>(new Page(null));
   private final Finder finder;
   private int tab;
   private List<Entry> recent = List.of();
   /** Verpasste Anrufe, die der Spieler noch nicht in der Liste gesehen hat. */
   private int missed;
   private long revision = -1L;

   /** Der Anruf fuellt den Bildschirm; sonst laeuft er im Hintergrund weiter. */
   private boolean big;
   private String from;
   private Call last;
   private final Spring rise = new Spring(0.0F);
   private final MailboxPage mailbox = new MailboxPage();
   /** Jemand spricht gerade etwas auf; die Seite liegt ueber der Liste und unter einem Anruf. */
   private LeaveMail leave;
   /** Dieselbe Seite, bis sie ganz hinausgeglitten ist. */
   private LeaveMail sheet;
   private final Spring slide = new Spring(0.0F);
   private boolean tools = true;
   private float toolsLeft;
   /** Der Knopf fuer die Lautstaerke ist zum Regler aufgezogen. */
   private boolean louder;
   private final Spring ownX = new Spring(Canvas.W);
   private final Spring ownY = new Spring(100.0F);
   private boolean ownLeft;
   private boolean ownLow;
   private boolean ownHeld;
   private float grabX;
   private float grabY;

   public CallsApp(boolean video) {
      super(video ? "calls" : "phone");
      this.video = video;
      this.finder = new Finder(this.id, video);
   }

   private static CallsApp of(boolean video) {
      return video ? PhoneApps.CALLS : PhoneApps.PHONE;
   }

   @Override
   public String name() {
      return this.video ? Tx.t("Video calls", "Videoanrufe") : Tx.t("Phone", "Telefon");
   }

   @Override
   public boolean fixed() {
      return true;
   }

   @Override
   public String category() {
      return Tx.t("Friends", "Freunde");
   }

   @Override
   public String about() {
      return this.video
         ? Tx.t("Video calls with your friends, no matter which Minecraft server they play on.", "Videoanrufe mit deinen Freunden, egal auf welchem Minecraft-Server sie spielen.")
         : Tx.t("Call your friends and just talk, no matter which Minecraft server they play on.", "Ruf deine Freunde an und rede einfach mit ihnen, egal auf welchem Minecraft-Server sie spielen.");
   }

   @Override
   public int badge() {
      return this.missed + (this.video ? 0 : Mailbox.fresh());
   }

   @Override
   public boolean fullscreen() {
      return this.calling() || this.leave != null && this.slide.pos > 0.5F;
   }

   @Override
   public float toastBottom() {
      return this.calling() || this.leave != null ? 650.0F : 770.0F;
   }

   private boolean calling() {
      return this.big && this.rise.pos > 0.5F;
   }

   /** Der laufende Anruf, wenn er zu dieser App gehoert. */
   private Call mine() {
      Call k = Call.now();
      return k != null && k.video == this.video ? k : null;
   }

   // ------------------------------------------------------------ Von aussen

   /** Zeigt den laufenden Anruf gross. */
   public static void show() {
      Call k = Call.now();
      CallsApp a = of(k == null || k.video);
      App now = Phone.os.locked() ? null : Phone.os.current();
      if (now != a) {
         a.from = now == null ? "" : now.id;
         a.rise.jump(Phone.os.current() == a ? a.rise.pos : 1.0F);
      } else if (!a.big) {
         a.from = null;
      }

      a.big = true;
      a.louder = false;
      a.tools(true);
      a.ownX.jump(Canvas.W);
      Phone.os.open(a);
      // Die grosse Seite hat eigene Knoepfe, die Karte oben ist damit ueberfluessig.
      Phone.os.clear("call");
   }

   /** Liegt die grosse Seite dieses Anrufs gerade vor dem Spieler? */
   public static boolean watching(Call k) {
      CallsApp a = of(k.video);
      return a.big && Phone.mode() != Phone.Mode.AWAY && Phone.os.showing(a.id);
   }

   /** Ist das Mikrofon offen, weil jemand etwas aufspricht? */
   public static boolean recording() {
      return PhoneApps.PHONE.records() || PhoneApps.CALLS.records();
   }

   private boolean records() {
      return this.leave != null && this.leave.recording();
   }

   /** Schaut der Spieler gerade in die Mailbox? */
   public static boolean listening() {
      CallsApp a = PhoneApps.PHONE;
      return a.tab == MAIL && a.nav.depth() == 1 && !a.big && a.leave == null && !a.finder.active() && Phone.mode() != Phone.Mode.AWAY && Phone.os.showing(a.id);
   }

   /** Oeffnet die Mailbox. */
   public static void mailbox() {
      CallsApp a = PhoneApps.PHONE;
      a.big = false;
      a.show(MAIL);
   }

   /** Spricht dieser Person etwas auf die Mailbox. */
   public static void leave(Person who) {
      if (Call.busy()) {
         Phone.os.ui.toast(Tx.t("You are already in a call.", "Du bist schon in einem Anruf."));
         return;
      }

      if (!Cloud.online()) {
         Phone.os.ui.toast(Cloud.say(new Cloud.No(Cloud.signedIn() ? "offline" : Cloud.built() ? "login" : "none")));
         return;
      }

      CallsApp a = PhoneApps.PHONE;
      App now = Phone.os.locked() ? null : Phone.os.current();
      if (a.leave == null || !a.leave.holds()) {
         a.record(who);
         a.from = now == a ? null : now == null ? "" : now.id;
         if (now != a) {
            a.slide.jump(1.0F);
         }
      }

      a.big = false;
      Phone.os.open(a);
   }

   private void record(Person who) {
      if (this.leave != null) {
         this.leave.vanish();
      }

      this.mailbox.hush();
      this.leave = new LeaveMail(who, this::left);
      this.sheet = this.leave;
   }

   /** Die Aufnahmeseite ist fertig. */
   private void left() {
      this.leave = null;
      this.whence();
   }

   /** Geht dorthin zurueck, wo man vor dem Anruf war. */
   private void whence() {
      if (this.big || this.leave != null) {
         return;
      }

      String to = this.from;
      this.from = null;
      if (to != null && Phone.os.current() == this) {
         if (to.isEmpty()) {
            Phone.os.home();
         } else {
            Phone.os.open(to);
         }
      }
   }

   /** Ein Anruf ist vorbei: die Liste stimmt nicht mehr. */
   public static void stale() {
      loaded = false;
   }

   /** Jemand hat angerufen, und niemand ging dran. */
   public static void missed(Person who, boolean video) {
      CallsApp a = of(video);
      stale();
      Phone.os.notify(
         new Note(
            a.id, "missed-" + a.id + "-" + who.id, who.name,
            video ? Tx.t("Missed video call", "Verpasster Videoanruf") : Tx.t("Missed call", "Verpasster Anruf"),
            who::face, a::history
         )
      );
   }

   /** Oeffnet die Liste der letzten Anrufe. */
   private void history() {
      this.show(RECENT);
   }

   private void show(int tab) {
      this.nav.reset(new Page(null));
      this.finder.clear();
      Phone.os.open(this);
      this.tab = tab;
   }

   /** Der Anruf in der schwarzen Pille oben, waehrend man etwas anderes tut. */
   public static final Os.Live LIVE = new Os.Live() {
      @Override
      public float width() {
         Call c = Call.now();
         return c == null || c.state() == State.OVER ? 0.0F : 178.0F;
      }

      @Override
      public void draw(Ui ui, float x, float y, float w, float h) {
         Call k = Call.now();
         if (k == null) {
            return;
         }

         Canvas c = ui.c;
         float cy = y + h * 0.5F;
         c.circle(x + 16.0F, cy, 10.5F, 0xFF22B573);
         c.icon(k.camera() || k.picture() != null ? Icon.VIDEO : Icon.PHONE, x + 16.0F, cy, 12.0F, Look.WHITE);
         String s = k.state() == State.TALK ? k.status() : k.state() == State.IN ? Tx.t("calling", "ruft an") : Tx.t("calling …", "wählt …");
         c.right(Face.BOLD, 13.0F, Type.fit(Face.BOLD, 13.0F, s, 74.0F), x + w - 15.0F, cy + 4.6F, 0xFF5BE584);
         bars(ui, x + 36.0F, cy, k.theirs(), 0xFF5BE584);
      }

      @Override
      public String app() {
         Call k = Call.now();
         return of(k == null || k.video).id;
      }

      /** Zurueck zum Anruf selbst, nicht zur Liste der Freunde. */
      @Override
      public void open(Os os) {
         CallsApp.show();
      }
   };

   /** Kleine Balken, die mit der Stimme wachsen. */
   private static void bars(Ui ui, float x, float cy, float level, int color) {
      for (int i = 0; i < 4; i++) {
         float wave = 0.55F + 0.45F * (float)Math.sin(ui.time * (9.0F + i * 2.3F) + i * 1.9F);
         float h = 3.0F + 13.0F * level * wave;
         ui.c.rect(x + i * 5.0F, cy - h * 0.5F, 3.0F, h, 1.5F, color);
      }
   }

   // ------------------------------------------------------------ Ablauf

   @Override
   public void opened() {
      Phone.os.seen(this);
      Call k = this.mine();
      if (k == null) {
         this.big = false;
         this.rise.jump(0.0F);
      } else if (k.state() == State.IN && !this.big) {
         // Es klingelt gerade: gleich den Anruf zeigen, nicht die Liste.
         this.big = true;
         this.from = null;
         this.rise.jump(1.0F);
         this.tools(true);
         Phone.os.clear("call");
      }

      if (this.leave == null) {
         // Eine Aufnahmeseite, die beim Verlassen noch hinausglitt, liegt nicht mehr da.
         this.sheet = null;
         this.slide.jump(0.0F);
      }

      if (!this.video && Mailbox.fresh() > 0 && Mailbox.newest() >= this.recent.stream().filter(Entry::missed).mapToLong(Entry::at).findFirst().orElse(0L)) {
         this.tab = MAIL;
      } else if (this.missed > 0) {
         this.tab = RECENT;
      }
   }

   @Override
   public void closed() {
      this.ownHeld = false;
      this.mailbox.hush();
      if (this.leave != null) {
         this.leave.interrupt();
         if (!this.leave.holds()) {
            // Nichts darauf, was sich zu behalten lohnt.
            this.leave.vanish();
            this.leave = null;
         }
      }
   }

   @Override
   public boolean back() {
      Call k = this.mine();
      if (this.big && k != null) {
         if (k.state() == State.OVER) {
            k.dismiss();
         } else {
            this.big = false;
         }

         return true;
      }

      if (this.leave != null) {
         this.leave.back();
         return true;
      }

      if (this.nav.depth() == 1 && this.finder.active()) {
         this.finder.clear();
         return true;
      }

      return this.nav.pop();
   }

   @Override
   public void tick() {
      if (this.video) {
         refresh();
      } else {
         Mailbox.tick();
      }

      if (this.leave != null) {
         if (Call.busy() || Phone.mode() == Phone.Mode.AWAY) {
            this.leave.interrupt();
         }

         this.leave.tick();
      }

      if (this.tab != MAIL || this.big || this.leave != null || Call.busy() || Phone.mode() == Phone.Mode.AWAY || this.nav.depth() > 1) {
         this.mailbox.hush();
      }

      if (this.revision != Data.revision()) {
         this.revision = Data.revision();
         this.count();
      }

      if (this.big && this.mine() == null) {
         this.big = false;
         this.whence();
      }
   }

   @Override
   public void click(int button) {
      Phone.touch();
   }

   @Override
   public boolean key(int scancode, boolean down) {
      Call k = this.mine();
      if (down && !this.big && this.leave != null) {
         return this.leave.key(scancode);
      }

      if (!down || k == null || !this.big || k.state() == State.OVER) {
         return false;
      }

      switch (scancode) {
         case 40, 88 -> {
            if (k.state() == State.IN) {
               k.accept(k.video);
            }
         }
         case 16 -> k.mute(!k.muted());
         case 25 -> k.camera(!k.camera());
         default -> {
            return false;
         }
      }

      this.tools(true);
      return true;
   }

   private void tools(boolean on) {
      this.tools = on;
      this.toolsLeft = 5.0F;
   }

   @Override
   public void draw(Ui ui) {
      Call k = this.mine();
      if (k != null) {
         this.last = k;
      }

      this.rise.step(this.big && k != null ? 1.0F : 0.0F, 17.0F, ui.dt);
      this.slide.step(this.leave != null ? 1.0F : 0.0F, 17.0F, ui.dt);
      boolean covers = this.rise.pos > 0.997F;
      boolean was = ui.passive;
      if (!covers && this.slide.pos <= 0.997F) {
         ui.passive = was || this.big || this.leave != null;
         this.nav.draw(ui, p -> {
            ui.c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
            if (p.contact != null) {
               p.contact.draw(ui, this::back);
            } else {
               this.list(ui, p, k);
            }
         });
      }

      if (this.leave == null && this.slide.pos <= 0.003F) {
         this.sheet = null;
      }

      if (!covers && this.sheet != null) {
         ui.passive = was || this.big || this.leave == null;
         ui.c.push();
         ui.c.translate(0.0F, (1.0F - this.slide.pos) * Canvas.H);
         this.sheet.draw(ui);
         ui.c.pop();
      }

      if (this.rise.pos > 0.003F && this.last != null) {
         ui.passive = was || !this.big;
         ui.c.push();
         ui.c.translate(0.0F, (1.0F - this.rise.pos) * Canvas.H);
         this.call(ui, this.last);
         ui.c.pop();
      } else {
         this.last = k;
      }

      ui.passive = was;
   }

   // ------------------------------------------------------------ Kontakte und letzte Anrufe

   private void list(Ui ui, Page p, Call k) {
      Canvas c = ui.c;
      c.bold(32.0F, this.name(), 20.0F, 92.0F, Look.text());
      if (Parts.gate(ui, 400.0F)) {
         return;
      }

      if (ui.iconButton(Ui.id("call-add"), Icon.USER_ADD, Canvas.W - 36.0F, 82.0F, 38.0F, Look.accent, Look.raised())) {
         ui.focus(this.finder.field);
      }

      this.finder.draw(ui, 112.0F);
      float top = 164.0F;
      if (k != null && k.state() != State.OVER) {
         int id = Ui.id("call-return");
         if (ui.tap(id, 16.0F, top, Canvas.W - 32.0F, 44.0F)) {
            this.big = true;
            this.tools(true);
         }

         c.rect(16.0F, top, Canvas.W - 32.0F, 44.0F, 15.0F, Canvas.mix(0xFF22B573, 0xFF000000, ui.press(id) * 0.15F));
         c.icon(Icon.PHONE, 40.0F, top + 22.0F, 19.0F, Look.WHITE);
         c.bold(15.0F, Type.fit(Face.BOLD, 15.0F, k.who.name, 190.0F), 62.0F, top + 27.4F, Look.WHITE);
         c.right(Face.TEXT, 14.0F, k.status(), Canvas.W - 34.0F, top + 27.0F, Look.WHITE);
         top += 52.0F;
      }

      if (!this.finder.active()) {
         String[] names = this.video ? new String[]{Tx.t("Friends", "Freunde"), Tx.t("Recent", "Letzte")} : new String[]{Tx.t("Friends", "Freunde"), Tx.t("Recent", "Letzte"), Tx.t("Voicemail", "Mailbox")};
         this.tab = ui.segments(Ui.id("call-tab"), names, this.tab, 16.0F, top, Canvas.W - 32.0F);
         if (!this.video && this.tab != MAIL) {
            ui.badge(Mailbox.fresh(), Canvas.W - 32.0F, top + 4.0F);
         }

         top += 46.0F;
      }

      top += Parts.offline(ui, top);
      ui.beginScroll(p.scroll, 0.0F, top, Canvas.W, Canvas.H - top - ui.keyboard, p.content + 40.0F);
      float y;
      if (this.finder.active()) {
         y = this.finder.results(ui, 0.0F, this::contact);
      } else if (this.tab == 0) {
         y = this.friends(ui);
      } else if (this.tab == RECENT) {
         y = this.recent(ui);
      } else {
         y = this.mailbox.draw(ui);
      }

      p.content = y;
      ui.endScroll();
   }

   private void contact(Person who) {
      Phone.os.ui.focus(null);
      this.nav.push(new Page(new Contact(who)));
   }

   private float friends(Ui ui) {
      Canvas c = ui.c;
      float y = 0.0F;
      if (!Social.asks.isEmpty()) {
         y += Parts.section(c, Tx.t("Friend requests", "Freundschaftsanfragen"), y);
         for (Person p : List.copyOf(Social.asks)) {
            if (Parts.row(ui, Ui.id("call-ask", (int)p.id), p, Tx.t("wants to be your friend", "möchte dein Freund sein"), Look.sub(), y, 112.0F)) {
               this.contact(p);
            }

            Parts.answer(ui, p, y);
            y += Parts.ROW;
         }
      }

      for (Person p : Social.friends) {
         if (Parts.row(ui, Ui.id("call-friend", (int)p.id), p, p.status(), p.on ? Look.GREEN : Look.sub(), y, 56.0F)) {
            this.contact(p);
         }

         Parts.callButtons(ui, p, this.video, y);
         Parts.line(c, y);
         y += Parts.ROW;
      }

      List<Near.Hint> hints = Near.list();
      if (!hints.isEmpty()) {
         y += Parts.section(c, Tx.t("People you may know", "Personen, die du vielleicht kennst"), y + 6.0F) + 6.0F;
         for (Near.Hint h : hints) {
            Person p = h.who();
            boolean asked = Social.asked.contains(p);
            if (Parts.row(ui, Ui.id("call-near", (int)p.id), p, asked ? Tx.t("Request sent", "Anfrage geschickt") : h.line(), Look.sub(), y, asked ? 20.0F : 134.0F)) {
               this.contact(p);
            }

            if (!asked) {
               if (ui.iconButton(Ui.id("call-near-hide", (int)p.id), Icon.CLOSE, Canvas.W - 126.0F, y + Parts.ROW * 0.5F, 22.0F, Look.faint(), 0)) {
                  Near.hide(p);
               }

               if (ui.button(Ui.id("call-near-add", (int)p.id), Tx.t("Add", "Hinzufügen"), Canvas.W - 112.0F, y + 18.0F, 98.0F, 34.0F, Ui.PRIMARY)) {
                  Social.ask(p);
               }
            }

            Parts.line(c, y);
            y += Parts.ROW;
         }
      }

      if (Social.friends.isEmpty() && hints.isEmpty()) {
         ui.empty(
            this.video ? Icon.VIDEO : Icon.PHONE,
            Tx.t("Call your friends", "Ruf deine Freunde an"),
            Tx.t("Search for a player and send a friend request. As soon as they accept you can call each other, even across servers.", "Suche einen Spieler und schick ihm eine Anfrage. Sobald er annimmt, könnt ihr telefonieren, auch von verschiedenen Servern aus."),
            y + 170.0F
         );
         y += 330.0F;
      }

      return y;
   }

   private static void refresh() {
      if (owner != Social.me.id) {
         owner = Social.me.id;
         all = List.of();
         loaded = false;
         retryAt = 0L;
         spread();
         for (CallsApp a : List.of(PhoneApps.CALLS, PhoneApps.PHONE)) {
            // An- oder abgemeldet: nichts vom vorigen Konto bleibt stehen.
            a.nav.reset(new Page(null));
            a.finder.clear();
            a.mailbox.hush();
            if (a.leave != null) {
               a.leave.vanish();
               a.leave = null;
            }
         }
      }

      if (!loaded && !loading && Social.known && Cloud.online() && System.currentTimeMillis() >= retryAt) {
         load();
      }
   }

   /** Gibt jeder der beiden Apps ihren Teil der Liste. */
   private static void spread() {
      for (CallsApp a : List.of(PhoneApps.CALLS, PhoneApps.PHONE)) {
         a.recent = all.stream().filter(e -> e.video == a.video).toList();
         a.count();
      }
   }

   private void count() {
      long seen = Data.number(Data.section(Data.mine, "calls"), this.id, 0L);
      this.missed = (int)this.recent.stream().filter(e -> e.missed() && e.id > seen).count();
   }

   private static void load() {
      loading = true;
      Cloud.ask("call.list", null, (ok, no) -> {
         loading = false;
         if (ok == null || !ok.isJsonArray()) {
            retryAt = System.currentTimeMillis() + 5_000L;
            return;
         }

         loaded = true;
         List<Entry> out = new ArrayList<>();
         for (JsonElement e : ok.getAsJsonArray()) {
            JsonObject o = e.getAsJsonObject();
            Person who = Social.person(o.get("who"));
            if (who != null) {
               out.add(new Entry(Data.number(o, "id", 0L), who, Data.number(o, "out", 0L) == 1L, Data.number(o, "at", 0L), Data.number(o, "v", 0L) == 1L, Data.number(o, "s", 0L), Data.text(o, "o", "")));
            }
         }

         all = out;
         spread();
      });
   }

   private float recent(Ui ui) {
      Canvas c = ui.c;
      float y = 0.0F;
      if (this.missed > 0 && !ui.passive) {
         Data.put("calls", this.id, this.recent.get(0).id);
         this.missed = 0;
         Phone.os.seen(this);
      }

      for (Entry e : this.recent) {
         if (c.shows(0.0F, y, Canvas.W, Parts.ROW)) {
            String what = this.video ? Tx.t("Video call", "Videoanruf") : Tx.t("Call", "Anruf");
            String line = switch (e.how) {
               case "done" -> what + " · " + Tx.duration(e.seconds);
               case "declined" -> what + Tx.t(" · declined", " · abgelehnt");
               default -> e.out ? what + Tx.t(" · no answer", " · keine Antwort") : Tx.t("Missed", "Verpasst");
            };
            int id = Ui.id("call-recent", (int)e.id);
            if (Parts.row(ui, id, e.who, "      " + line, e.missed() ? Look.RED : Look.sub(), y, 118.0F)) {
               this.contact(e.who);
            }

            // Pfeil: hinaus oder herein.
            c.icon(e.out ? Icon.ARROW_OUT : Icon.ARROW_IN, 87.0F, y + 48.5F, 13.0F, e.missed() ? Look.RED : Look.sub());
            c.right(Face.TEXT, 13.0F, Tx.when(e.at), Canvas.W - 66.0F, y + 40.0F, Look.faint());
            if (ui.iconButton(id + 2, this.video ? Icon.VIDEO : Icon.PHONE, Canvas.W - 38.0F, y + Parts.ROW * 0.5F, 40.0F, Look.WHITE, 0xFF22B573)) {
               Call.start(e.who, this.video);
            }

            Parts.line(c, y);
         }

         y += Parts.ROW;
      }

      if (this.recent.isEmpty()) {
         if (loaded) {
            ui.empty(this.video ? Icon.VIDEO : Icon.PHONE, Tx.t("No calls yet", "Noch keine Anrufe"), Tx.t("Your calls will show up here.", "Hier stehen später deine Anrufe."), 190.0F);
         } else {
            ui.spinner(Canvas.W * 0.5F, 120.0F, 13.0F, Look.accent);
         }

         y = 300.0F;
      }

      return y;
   }

   // ------------------------------------------------------------ Der Anruf

   private void call(Ui ui, Call k) {
      Canvas c = ui.c;
      State s = k.state();
      Tex theirs = k.picture();
      Tex mine = k.camera() && s != State.IN && s != State.OVER && Lens.on() ? Lens.picture() : null;
      boolean preview = s == State.OUT && mine != null;
      boolean film = theirs != null || preview;
      if (ui.block(SCREEN, 0.0F, 0.0F, Canvas.W, Canvas.H)) {
         if (this.louder) {
            this.louder = false;
         } else if (theirs != null) {
            this.tools(!this.tools);
         }
      }

      if (this.tools && theirs != null && s == State.TALK && !this.ownHeld) {
         this.toolsLeft -= ui.dt;
         if (this.toolsLeft <= 0.0F) {
            this.tools = false;
         }
      }

      if (theirs == null || s != State.TALK) {
         this.tools = true;
      }

      if (!this.tools) {
         this.louder = false;
      }

      this.ground(ui, k, film ? theirs != null ? theirs : mine : null);
      float shown = ui.anim(Ui.id("call-tools"), this.tools ? 1.0F : 0.0F, 14.0F);
      if (film) {
         c.vertical(0.0F, 0.0F, Canvas.W, 170.0F, 0.0F, Look.alpha(0xFF000000, 0.55F * shown), 0x00000000);
         c.vertical(0.0F, 600.0F, Canvas.W, 244.0F, 0.0F, 0x00000000, Look.alpha(0xFF000000, 0.6F * shown));
      }

      this.names(ui, k, film, shown);
      if (mine != null && !preview) {
         this.own(ui, k, mine, shown);
      } else {
         this.ownX.jump(Canvas.W);
      }

      if (s == State.IN) {
         this.incoming(ui, k);
      } else if (s != State.OVER) {
         this.controls(ui, k, shown);
      } else if (k.unanswered()) {
         this.offer(ui, k);
      }

      if (s != State.IN && s != State.OVER && this.big) {
         if (ui.iconButton(Ui.id("call-small"), Icon.DOWN, 32.0F, 74.0F, 26.0F, Look.alpha(Look.WHITE, shown), 0)) {
            this.big = false;
         }

         this.side(ui, k, film, mine != null && !preview && this.ownLeft && !this.ownLow, shown);
      }
   }

   /** Unter dem Pfeil: dem anderen schreiben, ohne aufzulegen, und die Lautstaerke. */
   private void side(Ui ui, Call k, boolean film, boolean taken, float shown) {
      // Liegt dort das eigene Bild, weichen die Knoepfe darunter aus.
      float y = ui.anim(Ui.id("call-side"), taken ? 372.0F : 128.0F, 14.0F);
      if (shown < 0.01F) {
         return;
      }

      Canvas c = ui.c;
      boolean was = ui.passive;
      ui.passive = was || shown < 0.5F;
      c.push();
      c.alpha(shown);
      int ground = film ? 0x73000000 : CALM;
      if (ui.iconButton(Ui.id("call-write"), Icon.COMMENT, 34.0F, y, 42.0F, Look.WHITE, ground)) {
         // Der Anruf laeuft in der schwarzen Pille oben weiter.
         this.big = false;
         MessagesApp.show(Phone.os, k.who);
      }

      ui.badge(Social.unread(k.who), 51.0F, y - 16.0F);
      this.loudness(ui, y + 52.0F, ground);
      c.pop();
      ui.passive = was;
   }

   /** Die Lautstaerke: ein runder Knopf, der sich zu einem Regler aufzieht. */
   private void loudness(Ui ui, float y, int ground) {
      Canvas c = ui.c;
      int id = Ui.id("call-loud");
      float open = ui.anim(id + 2, this.louder ? 1.0F : 0.0F, 18.0F);
      float x = 13.0F;
      float w = 42.0F + 200.0F * open;
      c.rect(x, y - 21.0F, w, 42.0F, 21.0F, ground);
      if (ui.iconButton(id, Prefs.volume > 0.01F ? Icon.VOLUME : Icon.MUTE, x + 21.0F, y, 21.0F, Look.WHITE, 0)) {
         this.louder = !this.louder;
         this.tools(true);
      }

      if (open < 0.02F) {
         return;
      }

      float from = x + 52.0F;
      float way = Math.max(1.0F, w - 74.0F);
      if (this.louder) {
         int bar = id + 4;
         if (ui.drag(bar, from - 8.0F, y - 24.0F, way + 26.0F, 48.0F)) {
            Prefs.volume = Math.max(0.0F, Math.min(1.0F, (ui.pointerX() - from) / way));
            this.tools(true);
         }

         if (ui.dropped(bar) || ui.tappedOn(bar)) {
            Prefs.setHere("volume", Math.round(Prefs.volume * 100.0F) / 100.0F);
         }
      }

      c.push();
      c.alpha(open * open);
      c.rect(from, y - 3.0F, way, 6.0F, 3.0F, 0x59FFFFFF);
      c.rect(from, y - 3.0F, Math.max(6.0F, way * Prefs.volume), 6.0F, 3.0F, Look.WHITE);
      c.circle(from + way * Prefs.volume, y, 9.0F, Look.WHITE);
      c.pop();
   }

   /** Niemand ging dran: etwas aufsprechen, noch einmal versuchen oder es lassen. */
   private void offer(Ui ui, Call k) {
      Canvas c = ui.c;
      float in = ui.anim(Ui.id("call-offer", (int)k.who.id), 1.0F, 12.0F);
      c.push();
      c.alpha(in);
      c.centered(Face.TEXT, 14.5F, Tx.t("You can leave a voicemail.", "Du kannst eine Sprachnachricht hinterlassen."), Canvas.W * 0.5F, 640.0F, 0xB3FFFFFF);
      if (this.round(ui, 5, Icon.VOICEMAIL, Tx.t("Voicemail", "Aufsprechen"), 75.0F, 0xF2FFFFFF, 0xFF14161F)) {
         // Die Aufnahmeseite liegt schon da, wenn die des Anrufs hinausgleitet.
         this.record(k.who);
         this.slide.jump(1.0F);
         k.dismiss();
      } else if (this.round(ui, 6, k.video ? Icon.VIDEO : Icon.PHONE, Tx.t("Call again", "Noch einmal"), 195.0F, 0xFF22B573, Look.WHITE)) {
         Call.start(k.who, k.video);
      } else if (this.round(ui, 7, Icon.CLOSE, Tx.t("Done", "Fertig"), 315.0F, CALM, Look.WHITE)) {
         k.dismiss();
      }

      c.pop();
   }

   private void ground(Ui ui, Call k, Tex picture) {
      Canvas c = ui.c;
      if (picture != null) {
         c.cover(picture, 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, true);
         return;
      }

      c.vertical(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0xFF2A2A2E, 0xFF0A0A0B);
      c.push();
      c.alpha(0.07F);
      c.face(k.who.face(), -70.0F, 150.0F, 530.0F, 90.0F);
      c.pop();
   }

   private void names(Ui ui, Call k, boolean film, float shown) {
      Canvas c = ui.c;
      State s = k.state();
      float cx = Canvas.W * 0.5F;
      if (film) {
         c.push();
         c.alpha(shown);
         Parts.title(c, k.who, 20.0F, cx, 80.0F, 250.0F, Look.WHITE);
         c.centered(Face.TEXT, 14.0F, k.status(), cx, 100.0F, 0xE6FFFFFF);
         if (k.otherMuted()) {
            this.chip(c, Icon.MIC_OFF, Tx.t("muted", "stumm"), cx, 128.0F);
         }

         c.pop();
         return;
      }

      float cy = 290.0F;
      if (s == State.OUT || s == State.IN || s == State.LINK) {
         for (int i = 0; i < 3; i++) {
            float t = (ui.time * 0.45F + i / 3.0F) % 1.0F;
            float r = 74.0F + 78.0F * t;
            c.stroke(cx - r, cy - r, r * 2.0F, r * 2.0F, 32.0F + 46.0F * t, 2.0F, Look.alpha(Look.WHITE, 0.30F * (1.0F - t)));
         }
      } else if (s == State.TALK) {
         float level = ui.anim(Ui.id("call-level"), k.theirs(), 16.0F);
         float r = 72.0F + 22.0F * level;
         c.rect(cx - r, cy - r, r * 2.0F, r * 2.0F, 38.0F + 8.0F * level, Look.alpha(Look.accent, 0.12F + 0.33F * level));
      }

      c.shadow(cx - 66.0F, cy - 56.0F, 132.0F, 132.0F, 38.0F, 40.0F, 0x80000000);
      c.face(k.who.face(), cx - 66.0F, cy - 66.0F, 132.0F, 38.0F);
      Parts.title(c, k.who, 30.0F, cx, cy + 122.0F, 330.0F, Look.WHITE);
      c.centered(Face.TEXT, 17.0F, k.status(), cx, cy + 146.0F, 0xCCFFFFFF);
      if (s == State.OVER && k.seconds() > 0L) {
         c.centered(Face.TEXT, 15.0F, Tx.duration(k.seconds()), cx, cy + 172.0F, 0x99FFFFFF);
      } else if (s == State.TALK && k.otherMuted()) {
         this.chip(c, Icon.MIC_OFF, Tx.t("muted", "stumm"), cx, cy + 180.0F);
      }
   }

   private void chip(Canvas c, Icon icon, String s, float cx, float cy) {
      float w = Type.width(Face.TEXT, 13.0F, s) + 42.0F;
      c.rect(cx - w * 0.5F, cy - 14.0F, w, 28.0F, 14.0F, 0x66000000);
      c.icon(icon, cx - w * 0.5F + 17.0F, cy, 15.0F, Look.WHITE);
      c.text(13.0F, s, cx - w * 0.5F + 29.0F, cy + 4.6F, Look.WHITE);
   }

   /** Das eigene Bild: klein in einer Ecke, dorthin ziehbar, wo es nicht stoert. */
   private void own(Ui ui, Call k, Tex t, float shown) {
      Canvas c = ui.c;
      float w = 104.0F;
      float h = 226.0F;
      float homeX = this.ownLeft ? 14.0F : Canvas.W - w - 14.0F;
      float homeY = this.ownLow ? Canvas.H - h - 34.0F - 96.0F * shown : 58.0F + 58.0F * shown;
      boolean held = ui.drag(OWN, this.ownX.pos, this.ownY.pos, w, h);
      if (held && ui.dragging()) {
         if (!this.ownHeld) {
            this.ownHeld = true;
            this.grabX = this.ownX.pos;
            this.grabY = this.ownY.pos;
         }

         this.ownX.jump(this.grabX + ui.dragX());
         this.ownY.jump(this.grabY + ui.dragY());
      } else {
         if (this.ownHeld) {
            this.ownHeld = false;
            this.ownLeft = this.ownX.pos + w * 0.5F < Canvas.W * 0.5F;
            this.ownLow = this.ownY.pos + h * 0.5F > Canvas.H * 0.5F;
            homeX = this.ownLeft ? 14.0F : Canvas.W - w - 14.0F;
            homeY = this.ownLow ? Canvas.H - h - 34.0F - 96.0F * shown : 58.0F + 58.0F * shown;
         } else if (ui.tappedOn(OWN)) {
            k.flip();
         }

         if (this.ownX.pos >= Canvas.W) {
            this.ownY.jump(homeY);
         }

         this.ownX.step(homeX, 15.0F, ui.dt);
         this.ownY.step(homeY, 15.0F, ui.dt);
      }

      float x = this.ownX.pos;
      float y = this.ownY.pos;
      c.shadow(x, y + 6.0F, w, h, 22.0F, 22.0F, 0x99000000);
      c.cover(t, x, y, w, h, 22.0F, true);
      c.stroke(x, y, w, h, 22.0F, 1.0F, 0x33FFFFFF);
      c.icon(Icon.FLIP, x + w - 17.0F, y + h - 17.0F, 16.0F, 0xCCFFFFFF);
      if (k.state() == State.TALK && !k.sending()) {
         c.rect(x, y, w, h, 22.0F, 0x99000000);
         c.paragraph(Face.TEXT, 12.0F, Tx.t("Your picture is paused", "Dein Bild pausiert"), x + 8.0F, y + h * 0.5F - 2.0F, w - 16.0F, 16.0F, Look.WHITE, true);
      }
   }

   private void controls(Ui ui, Call k, float shown) {
      if (shown < 0.01F) {
         return;
      }

      Canvas c = ui.c;
      boolean was = ui.passive;
      ui.passive = was || shown < 0.5F;
      c.push();
      c.alpha(shown);
      c.translate(0.0F, (1.0F - shown) * 40.0F);
      if (k.deaf() || !Speaker.works()) {
         String s = k.deaf()
            ? Tx.t("No microphone found. Check Windows: Privacy › Microphone.", "Kein Mikrofon gefunden. Prüfe in Windows: Datenschutz › Mikrofon.")
            : Tx.t("No speakers or headphones found. You cannot hear the call.", "Keine Lautsprecher oder Kopfhörer gefunden. Du hörst den Anruf nicht.");
         c.rect(24.0F, 634.0F, Canvas.W - 48.0F, 54.0F, 18.0F, 0xE6FBBF24);
         c.paragraph(Face.TEXT, 13.0F, s, 40.0F, 656.0F, Canvas.W - 80.0F, 17.0F, 0xFF1A1405, true);
      }

      boolean cam = k.camera();
      boolean mute = k.muted();
      float[] xs = cam ? new float[]{43.0F, 119.0F, 195.0F, 271.0F, 347.0F} : new float[]{75.0F, 195.0F, 315.0F};
      int i = 0;
      if (cam && this.round(ui, 0, Icon.FLIP, Tx.t("Turn", "Drehen"), xs[i++], CALM, Look.WHITE)) {
         k.flip();
      }

      if (this.round(ui, 1, cam ? Icon.VIDEO : Icon.VIDEO_OFF, Tx.t("Camera", "Kamera"), xs[i++], cam ? CALM : 0xF2FFFFFF, cam ? Look.WHITE : 0xFF14161F)) {
         k.camera(!cam);
         this.tools(true);
      }

      if (this.round(ui, 2, mute ? Icon.MIC_OFF : Icon.MIC, mute ? Tx.t("Muted", "Stumm") : Tx.t("Microphone", "Mikrofon"), xs[i++], mute ? 0xF2FFFFFF : CALM, mute ? 0xFF14161F : Look.WHITE)) {
         k.mute(!mute);
         this.tools(true);
      }

      if (cam && this.round(ui, 3, Icon.MOVE, Tx.t("Look", "Umsehen"), xs[i++], CALM, Look.WHITE)) {
         Phone.aim();
         ui.toast(Tx.t("Move the mouse to look around. Click to come back.", "Bewege die Maus, um dich umzusehen. Ein Klick bringt dich zurück."));
      }

      if (this.round(ui, 4, Icon.HANG_UP, Tx.t("End", "Auflegen"), xs[i], Look.RED, Look.WHITE)) {
         k.hangUp();
      }

      c.pop();
      ui.passive = was;
   }

   private boolean round(Ui ui, int index, Icon icon, String label, float cx, int ground, int color) {
      float cy = 752.0F;
      boolean hit = ui.iconButton(Ui.id("call-round", index), icon, cx, cy, 58.0F, color, ground);
      ui.c.centered(Face.TEXT, 11.5F, label, cx, cy + 43.0F, 0xCCFFFFFF);
      return hit;
   }

   private void incoming(Ui ui, Call k) {
      Canvas c = ui.c;
      if (ui.iconButton(Ui.id("call-no"), Icon.HANG_UP, 92.0F, 712.0F, 74.0F, Look.WHITE, Look.RED)) {
         k.decline();
      }

      float beat = 1.0F + 0.05F * (float)Math.sin(ui.time * 7.0F);
      c.push();
      c.scale(beat, 298.0F, 712.0F);
      if (ui.iconButton(Ui.id("call-yes"), k.video ? Icon.VIDEO : Icon.PHONE, 298.0F, 712.0F, 74.0F, Look.WHITE, 0xFF22B573)) {
         k.accept(k.video);
      }

      c.pop();
      c.centered(Face.TEXT, 14.0F, Tx.t("Decline", "Ablehnen"), 92.0F, 768.0F, 0xE6FFFFFF);
      c.centered(Face.TEXT, 14.0F, Tx.t("Accept", "Annehmen"), 298.0F, 768.0F, 0xE6FFFFFF);
      if (k.video) {
         int id = Ui.id("call-voice");
         String s = Tx.t("Voice only", "Nur mit Ton");
         float inside = 25.0F + Type.width(Face.BOLD, 14.0F, s);
         float w = inside + 44.0F;
         float x = (Canvas.W - inside) * 0.5F;
         if (ui.tap(id, (Canvas.W - w) * 0.5F, 600.0F, w, 42.0F)) {
            k.accept(false);
         }

         c.rect((Canvas.W - w) * 0.5F, 600.0F, w, 42.0F, 21.0F, Canvas.mix(CALM, 0x66FFFFFF, ui.press(id)));
         c.icon(Icon.PHONE, x + 8.5F, 621.0F, 17.0F, Look.WHITE);
         c.bold(14.0F, s, x + 25.0F, 626.0F, Look.WHITE);
      }
   }
}
