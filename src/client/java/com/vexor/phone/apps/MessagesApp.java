package com.vexor.phone.apps;

import com.vexor.phone.Me;
import com.vexor.phone.Phone;
import com.vexor.phone.PhoneApps;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Call;
import com.vexor.phone.net.Person;
import com.vexor.phone.net.Remote;
import com.vexor.phone.net.Social;
import com.vexor.phone.net.Social.Chat;
import com.vexor.phone.net.Social.Msg;
import com.vexor.phone.net.Social.Way;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Field;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Nav;
import com.vexor.phone.ui.Os;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;

/** Nachrichten an Freunde: Text, Fotos, Beitraege, Videos und Rekorde. */
public final class MessagesApp extends App {
   private enum Kind {
      LIST, CHAT, CONTACT, CHOOSE
   }

   private static final class Page {
      final Kind kind;
      final Person who;
      final Scroll scroll = new Scroll();
      Contact contact;
      /** Was mit dem ausgesuchten Freund geschehen soll. */
      Consumer<Chat> to;
      /** Oberste sichtbare Nachricht und wo sie im letzten Bild stand; so springt nichts, wenn oben aeltere dazukommen. */
      Msg anchor;
      float anchorY;
      boolean placed;
      /** Der Leser ist ganz unten: neue Nachrichten schieben mit. */
      boolean stick = true;
      float before;
      float view;
      float content = 600.0F;

      Page(Kind kind, Person who) {
         this.kind = kind;
         this.who = who;
      }
   }

   private static final float SIDE = 14.0F;
   private static final float LINE = 21.0F;
   private static final float SIZE = 16.0F;
   private static final float MOST = 272.0F;
   /** Hoehe der Zeile mit einer Adresse. */
   private static final float LINK = 36.0F;
   private static final Pattern ADDRESS = Pattern.compile("https?://[^\\s<>\"]{3,}", Pattern.CASE_INSENSITIVE);
   private final Nav<Page> nav = new Nav<>(new Page(Kind.LIST, null));
   private final Finder finder = new Finder("msg", null);
   private final Field write = new Field("", 1000).many();
   private final Scroll writeScroll = new Scroll();
   private final Viewer viewer = new Viewer();
   private Chat writing;
   private String typed = "";
   private float written = LINE;
   private long owner;

   public MessagesApp() {
      super("messages");
      this.write.enter = this::send;
      PhotosApp.TARGETS.add(new PhotosApp.Target("messages", Icon.COMMENT, "Send in a message", "Als Nachricht senden", f -> share(c -> Social.send(c, f))));
   }

   @Override
   public String name() {
      return Tx.t("Messages", "Nachrichten");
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
      return Tx.t("Write to your friends and send them photos, no matter which Minecraft server they play on.", "Schreib deinen Freunden und schick ihnen Fotos, egal auf welchem Minecraft-Server sie spielen.");
   }

   @Override
   public int badge() {
      return Social.unread() + Social.asks.size();
   }

   @Override
   public boolean fullscreen() {
      return this.viewer.shown();
   }

   // ------------------------------------------------------------ Von aussen

   private void check() {
      if (this.owner != Social.me.id) {
         // An- oder abgemeldet: nichts vom vorigen Konto bleibt stehen.
         this.owner = Social.me.id;
         this.writing = null;
         this.finder.clear();
         this.viewer.vanish();
         if (this.nav.depth() > 1) {
            this.nav.reset(new Page(Kind.LIST, null));
         }
      }
   }

   /** Oeffnet das Gespraech mit dieser Person, oder die Uebersicht. */
   public static void show(Os os, Person p) {
      MessagesApp a = PhoneApps.MESSAGES;
      a.check();
      a.viewer.vanish();
      a.finder.clear();
      Page top = a.nav.top();
      if (p == null || top.kind != Kind.CHAT || top.who != p) {
         a.keepDraft();
         a.nav.reset(new Page(Kind.LIST, null));
         if (p != null) {
            a.nav.lay(a.chat(p));
         }
      }

      os.open(a);
   }

   /** Liegt dieses Gespraech gerade offen vor dem Spieler? */
   public static boolean looking(Chat c) {
      Page top = PhoneApps.MESSAGES.nav.top();
      return Phone.mode() != Phone.Mode.AWAY && Phone.os.showing("messages") && top.kind == Kind.CHAT && top.who == c.who;
   }

   /** Laesst einen Freund aussuchen, der etwas bekommen soll. */
   public static void share(Consumer<Chat> to) {
      MessagesApp a = PhoneApps.MESSAGES;
      a.check();
      a.viewer.vanish();
      a.keepDraft();
      a.nav.reset(new Page(Kind.LIST, null));
      Page p = new Page(Kind.CHOOSE, null);
      p.to = to;
      a.nav.lay(p);
      Phone.os.open(a);
   }

   // ------------------------------------------------------------ Seiten

   private Page chat(Person p) {
      this.keepDraft();
      this.writing = Social.chat(p);
      this.write.set(this.writing.draft);
      this.typed = this.writing.draft;
      return new Page(Kind.CHAT, p);
   }

   private void keepDraft() {
      if (this.writing != null) {
         this.writing.draft = this.write.text();
         this.writing = null;
      }
   }

   @Override
   public void closed() {
      if (this.writing != null) {
         this.writing.draft = this.write.text();
      }

      this.viewer.vanish();
   }

   @Override
   public boolean back() {
      if (this.viewer.close()) {
         return true;
      }

      if (this.nav.top().kind == Kind.LIST && this.finder.active()) {
         this.finder.clear();
         return true;
      }

      if (this.nav.top().kind == Kind.CHAT) {
         this.keepDraft();
      }

      boolean was = this.nav.pop();
      if (this.nav.top().kind == Kind.CHAT && this.writing == null) {
         this.writing = Social.chat(this.nav.top().who);
         this.write.set(this.writing.draft);
      }

      return was;
   }

   @Override
   public boolean wheel(float steps) {
      return this.viewer.wheel(steps);
   }

   @Override
   public boolean key(int scancode, boolean down) {
      if (down && scancode == 40 && this.nav.top().kind == Kind.CHAT && !this.viewer.shown()) {
         Phone.os.ui.focus(this.write);
         return true;
      }

      return false;
   }

   @Override
   public void draw(Ui ui) {
      this.check();
      boolean was = ui.passive;
      ui.passive = was || this.viewer.shown();
      this.nav.draw(ui, p -> {
         ui.c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
         switch (p.kind) {
            case LIST -> this.list(ui, p);
            case CHAT -> this.chat(ui, p);
            case CONTACT -> p.contact.draw(ui, this::back);
            case CHOOSE -> this.choose(ui, p);
         }
      });
      ui.passive = was;
      this.viewer.draw(ui);
   }

   private void contact(Person p) {
      this.keepDraft();
      Page n = new Page(Kind.CONTACT, p);
      n.contact = new Contact(p);
      this.nav.push(n);
   }

   // ------------------------------------------------------------ Uebersicht

   private void list(Ui ui, Page p) {
      Canvas c = ui.c;
      c.bold(32.0F, this.name(), 20.0F, 92.0F, Look.text());
      if (Parts.gate(ui, 400.0F)) {
         return;
      }

      if (ui.iconButton(Ui.id("msg-add"), Icon.USER_ADD, Canvas.W - 36.0F, 82.0F, 38.0F, Look.accent, Look.raised())) {
         ui.focus(this.finder.field);
      }

      this.finder.draw(ui, 112.0F);
      float top = 166.0F;
      top += Parts.offline(ui, top);
      ui.beginScroll(p.scroll, 0.0F, top, Canvas.W, Canvas.H - top - ui.keyboard, p.content + 40.0F);
      float y = 0.0F;
      if (this.finder.active()) {
         y += this.finder.results(ui, 0.0F, who -> {
            ui.focus(null);
            if (Social.friend(who)) {
               this.nav.push(this.chat(who));
            } else {
               this.contact(who);
            }
         });
      } else {
         y = this.people(ui);
      }

      p.content = y;
      ui.endScroll();
   }

   private float people(Ui ui) {
      Canvas c = ui.c;
      float y = 0.0F;
      if (!Social.asks.isEmpty()) {
         y += Parts.section(c, Tx.t("Friend requests", "Freundschaftsanfragen"), y);
         for (Person p : List.copyOf(Social.asks)) {
            if (Parts.row(ui, Ui.id("msg-ask", (int)p.id), p, Tx.t("wants to be your friend", "möchte dein Freund sein"), Look.sub(), y, 112.0F)) {
               this.contact(p);
            }

            Parts.answer(ui, p, y);
            y += Parts.ROW;
         }
      }

      List<Chat> chats = Social.shown();
      if (!chats.isEmpty() && y > 0.0F) {
         y += Parts.section(c, Tx.t("Conversations", "Gespräche"), y);
      }

      for (Chat h : chats) {
         this.line(ui, h, y);
         y += Parts.ROW;
      }

      List<Person> silent = Social.friends.stream().filter(p -> chats.stream().noneMatch(h -> h.who == p)).toList();
      if (!silent.isEmpty()) {
         y += Parts.section(c, Tx.t("Friends", "Freunde"), y);
         for (Person p : silent) {
            if (Parts.row(ui, Ui.id("msg-friend", (int)p.id), p, p.status(), p.on ? Look.GREEN : Look.sub(), y, 20.0F)) {
               this.nav.push(this.chat(p));
            }

            Parts.line(c, y);
            y += Parts.ROW;
         }
      }

      if (!Social.asked.isEmpty()) {
         y += Parts.section(c, Tx.t("Waiting for an answer", "Wartet auf Antwort"), y);
         for (Person p : List.copyOf(Social.asked)) {
            if (Parts.row(ui, Ui.id("msg-asked", (int)p.id), p, Tx.t("Request sent", "Anfrage geschickt"), Look.sub(), y, 56.0F)) {
               this.contact(p);
            }

            if (ui.iconButton(Ui.id("msg-undo", (int)p.id), Icon.CLOSE, Canvas.W - 38.0F, y + Parts.ROW * 0.5F, 36.0F, Look.sub(), Look.raised())) {
               Social.leave(p);
            }

            y += Parts.ROW;
         }
      }

      if (y == 0.0F) {
         ui.empty(
            Icon.USERS,
            Tx.t("Find your friends", "Finde deine Freunde"),
            Tx.t("Search for their Vexor or Minecraft name and send a request.", "Suche nach ihrem Vexor- oder Minecraft-Namen und schick eine Anfrage."),
            230.0F
         );
         if (ui.button(Ui.id("msg-find"), Tx.t("Search players", "Spieler suchen"), Icon.SEARCH, 85.0F, 320.0F, 220.0F, 48.0F, Ui.PRIMARY, true)) {
            ui.focus(this.finder.field);
         }

         y = 400.0F;
      }

      return y;
   }

   private void line(Ui ui, Chat h, float y) {
      Canvas c = ui.c;
      Person p = h.who;
      int id = Ui.id("msg-chat", (int)p.id);
      if (!c.shows(0.0F, y, Canvas.W, Parts.ROW)) {
         return;
      }

      boolean hit = ui.tap(id, 0.0F, y, Canvas.W, Parts.ROW);
      if (ui.held(id)) {
         Phone.os.ask(
            Modal.sheet(p.name)
               .add(Tx.t("Contact", "Kontakt"), Icon.USER, false, () -> this.contact(p))
               .add(Tx.t("Clear conversation", "Verlauf leeren"), Icon.TRASH, true, () -> Social.clear(h))
         );
      }

      float press = ui.press(id);
      if (press > 0.01F) {
         c.rect(8.0F, y + 2.0F, Canvas.W - 16.0F, Parts.ROW - 4.0F, 18.0F, Look.alpha(Look.dark ? 0xFFFFFFFF : 0xFF000000, press * 0.07F));
      }

      Parts.face(c, p, 18.0F, y + 11.0F, 48.0F, Look.bg());
      boolean fresh = h.unread > 0;
      String when = h.last == null ? "" : Tx.when(h.last.at);
      float ww = Type.width(Face.TEXT, 13.0F, when);
      c.text(13.0F, when, Canvas.W - 18.0F - ww, y + 31.0F, fresh ? Look.accent : Look.faint());
      Parts.name(c, p, 16.5F, 80.0F, y + 32.0F, Canvas.W - 108.0F - ww, Look.text());
      float x = 80.0F;
      float room = Canvas.W - 98.0F - (fresh ? 36.0F : 0.0F);
      if (h.typingUntil > System.currentTimeMillis()) {
         c.text(14.5F, Tx.t("is typing …", "schreibt …"), x, y + 53.0F, Look.GREEN);
      } else if (!h.draft.isBlank() && h != this.writing) {
         float w = c.text(14.5F, Tx.t("Draft: ", "Entwurf: "), x, y + 53.0F, Look.RED);
         c.text(14.5F, Type.fit(Face.TEXT, 14.5F, h.draft.strip().replace('\n', ' '), room - w), x + w, y + 53.0F, Look.sub());
      } else if (h.last != null) {
         Msg m = h.last;
         if (m.way == Way.FAILED || m.way == Way.SENDING) {
            c.icon(m.way == Way.FAILED ? Icon.INFO : Icon.CLOCK, x + 7.0F, y + 48.0F, 14.0F, m.way == Way.FAILED ? Look.RED : Look.faint());
            x += 20.0F;
            room -= 20.0F;
         }

         c.text(fresh ? Face.BOLD : Face.TEXT, 14.5F, Type.fit(fresh ? Face.BOLD : Face.TEXT, 14.5F, Social.preview(m, true), room), x, y + 53.0F, fresh ? Look.text() : Look.sub());
      }

      if (fresh) {
         String n = h.unread > 99 ? "99+" : Integer.toString(h.unread);
         float w = Math.max(21.0F, Type.width(Face.BOLD, 12.5F, n) + 12.0F);
         c.rect(Canvas.W - 18.0F - w, y + 38.0F, w, 21.0F, 10.5F, Look.accent);
         c.centered(Face.BOLD, 12.5F, n, Canvas.W - 18.0F - w * 0.5F, y + 48.5F, Look.onAccent());
      }

      Parts.line(c, y);
      if (hit) {
         this.nav.push(this.chat(p));
      }
   }

   private void choose(Ui ui, Page p) {
      Canvas c = ui.c;
      if (!Parts.gate(ui, 400.0F)) {
         ui.beginScroll(p.scroll, 0.0F, 98.0F, Canvas.W, Canvas.H - 98.0F, p.content + 40.0F);
         float y = 8.0F;
         for (Person who : Social.friends) {
            if (Parts.row(ui, Ui.id("msg-to", (int)who.id), who, who.status(), who.on ? Look.GREEN : Look.sub(), y, 56.0F)) {
               Page n = this.chat(who);
               this.nav.reset(new Page(Kind.LIST, null));
               this.nav.push(n);
               p.to.accept(this.writing);
            }

            c.icon(Icon.SEND, Canvas.W - 36.0F, y + Parts.ROW * 0.5F, 21.0F, Look.accent);
            Parts.line(c, y);
            y += Parts.ROW;
         }

         if (Social.friends.isEmpty()) {
            ui.empty(Icon.USERS, Tx.t("No friends yet", "Noch keine Freunde"), Tx.t("Add friends in Messages first.", "Füge zuerst in „Nachrichten“ Freunde hinzu."), 260.0F);
            y = 380.0F;
         }

         p.content = y;
         ui.endScroll();
      }

      if (ui.header(Tx.t("Send to", "Senden an"), true)) {
         this.back();
      }
   }

   // ------------------------------------------------------------ Gespraech

   private void chat(Ui ui, Page p) {
      Canvas c = ui.c;
      Chat h = Social.chat(p.who);
      boolean front = p == this.nav.top();
      if (front && !ui.passive && looking(h)) {
         Social.look(h);
      }

      float top = 98.0F;
      float strip = Parts.offline(ui, top);
      float bottom = this.composer(ui, h, front);
      this.messages(ui, p, h, top + strip, bottom);
      this.head(ui, p.who, h);
   }

   private void head(Ui ui, Person p, Chat h) {
      Canvas c = ui.c;
      ui.header("", false);
      if (ui.iconButton(Ui.id("header-back"), Icon.BACK, 24.0F, 74.0F, 24.0F, Look.accent, 0)) {
         this.back();
      }

      int id = Ui.id("msg-head");
      if (ui.tap(id, 46.0F, 50.0F, 220.0F, 46.0F)) {
         this.contact(p);
      }

      Parts.face(c, p, 50.0F, 54.0F, 36.0F, Look.bg());
      Parts.name(c, p, 16.0F, 96.0F, 70.0F, 176.0F, Look.text());
      boolean types = h.typingUntil > System.currentTimeMillis();
      c.text(12.5F, Type.fit(Face.TEXT, 12.5F, types ? Tx.t("is typing …", "schreibt …") : p.status(), 176.0F), 96.0F, 87.0F, types || p.on ? Look.GREEN : Look.sub());
      if (Social.friend(p)) {
         if (ui.iconButton(Ui.id("msg-phone"), Icon.PHONE, Canvas.W - 76.0F, 74.0F, 23.0F, Look.accent, 0)) {
            Call.start(p, false);
         }

         if (ui.iconButton(Ui.id("msg-video"), Icon.VIDEO, Canvas.W - 30.0F, 74.0F, 25.0F, Look.accent, 0)) {
            Call.start(p, true);
         }
      }
   }

   /** Rechnet die Groesse einer Blase aus und merkt sie sich, bis sich die Nachricht aendert. */
   private static void measure(Msg m) {
      switch (m.kind) {
         case Social.TEXT -> {
            if (m.lines == null) {
               m.lines = Type.wrap(Face.TEXT, SIZE, m.text, MOST - 26.0F);
               float w = 0.0F;
               for (String s : m.lines) {
                  w = Math.max(w, Type.width(Face.TEXT, SIZE, s));
               }

               m.wide = w + 27.0F;
               m.high = m.lines.size() * LINE + 16.0F;
               m.link = link(m.text);
               if (!m.link.isEmpty()) {
                  m.wide = Math.max(m.wide, Math.min(MOST, 66.0F + Type.width(Face.BOLD, 13.5F, Site.shorten(m.link))));
                  m.high += LINK;
               }
            }
         }
         case Social.PHOTO -> {
            float w = m.count("w");
            float h = m.count("h");
            if (w <= 0.0F || h <= 0.0F) {
               Tex t = m.file == null ? null : Pictures.file(m.file, 600);
               w = t == null ? 3.0F : t.width;
               h = t == null ? 4.0F : t.height;
            }

            float s = Math.min(232.0F / w, 300.0F / h);
            m.wide = Math.max(96.0F, w * s);
            m.high = Math.max(72.0F, h * s);
         }
         case Social.CALL -> {
            m.wide = Math.max(196.0F, 76.0F + Math.max(Type.width(Face.BOLD, 15.0F, Social.call(m)), Type.width(Face.TEXT, 12.5F, below(m))));
            m.high = 58.0F;
         }
         case Social.POST -> {
            m.wide = 214.0F;
            m.high = 258.0F;
         }
         case Social.CLIP -> {
            m.wide = 250.0F;
            m.high = 78.0F;
         }
         default -> {
            m.wide = 236.0F;
            m.high = 70.0F;
         }
      }
   }

   /** Die erste Adresse in einem Text, ohne die Satzzeichen dahinter; leer, wenn keine darin steht. */
   private static String link(String s) {
      Matcher m = ADDRESS.matcher(s);
      return m.find() ? m.group().replaceFirst("[.,;:!?)\\]}'\"“”]+$", "") : "";
   }

   /** Zweite Zeile auf der Karte eines Anrufs. */
   private static String below(Msg m) {
      return Tx.time(m.at) + Tx.t(" · tap to call back", " · zum Anrufen tippen");
   }

   private static boolean near(Msg a, Msg b) {
      return a != null && b != null && a.mine() == b.mine() && Math.abs(b.at - a.at) < 300_000L;
   }

   private static float layout(Chat h) {
      float y = h.more ? 54.0F : 16.0F;
      List<Msg> l = h.list;
      Msg last = null;

      for (int i = 0; i < l.size(); i++) {
         Msg m = l.get(i);
         measure(m);
         m.stamp = last == null || m.at - last.at > 1_800_000L;
         if (m.stamp) {
            y += last == null ? 24.0F : 40.0F;
         } else {
            y += near(last, m) ? 3.0F : 11.0F;
         }

         Msg next = i + 1 < l.size() ? l.get(i + 1) : null;
         m.tail = next == null || !near(m, next) || next.at - m.at > 1_800_000L;
         m.y = y;
         y += m.high;
         if (m.way == Way.FAILED || m.mine() && m == newest(h)) {
            y += 19.0F;
         }

         last = m;
      }

      if (h.typingUntil > System.currentTimeMillis()) {
         h.dots = y + 11.0F;
         y += 47.0F;
      }

      return y + 14.0F;
   }

   /** Die letzte eigene Nachricht, unter der steht, ob sie gelesen wurde. */
   private static Msg newest(Chat h) {
      Msg m = h.list.isEmpty() ? null : h.list.get(h.list.size() - 1);
      return m != null && m.mine() && m.kind != Social.CALL ? m : null;
   }

   private void messages(Ui ui, Page p, Chat h, float top, float bottom) {
      Canvas c = ui.c;
      float view = bottom - top;
      float content = Math.max(view, layout(h));
      if (!p.placed) {
         p.scroll.jump(content - view);
         p.placed = h.loaded;
         p.stick = true;
      } else if (p.stick && Math.abs(p.view - view) > 0.1F) {
         p.scroll.jump(content - view);
      } else if (!p.stick && p.anchor != null && p.anchor.y != p.anchorY && h.list.contains(p.anchor)) {
         p.scroll.shift(p.anchor.y - p.anchorY);
      }

      boolean grown = content != p.content;
      p.view = view;
      p.content = content;
      ui.beginScroll(p.scroll, 0.0F, top, Canvas.W, view, content);
      if (p.stick && grown) {
         p.scroll.bottom();
      }

      if (h.list.isEmpty()) {
         if (h.loaded) {
            this.first(ui, p.who, view);
         } else {
            ui.spinner(Canvas.W * 0.5F, view * 0.5F, 14.0F, Look.accent);
         }
      }

      if (h.more) {
         ui.spinner(Canvas.W * 0.5F, 26.0F, 10.0F, Look.faint());
         if (p.placed && p.scroll.pos < 260.0F) {
            Social.load(h, true);
         }
      }

      p.anchor = null;
      for (Msg m : List.copyOf(h.list)) {
         if (c.shows(0.0F, m.y - 34.0F, Canvas.W, m.high + 60.0F)) {
            if (p.anchor == null && m.y + m.high > p.scroll.pos) {
               p.anchor = m;
               p.anchorY = m.y;
            }

            this.message(ui, p, h, m, top);
         } else if (p.placed && m.shown == 0L) {
            m.shown = 1L;
         }
      }

      if (h.typingUntil > System.currentTimeMillis()) {
         float y = h.dots;
         c.rect(SIDE, y, 62.0F, 36.0F, 18.0F, Look.raised());
         for (int i = 0; i < 3; i++) {
            float up = Math.max(0.0F, (float)Math.sin(ui.time * 6.0F - i * 0.9F));
            c.circle(SIDE + 19.0F + i * 12.0F, y + 18.0F - up * 3.5F, 3.6F, Look.alpha(Look.sub(), 0.45F + 0.55F * up));
         }
      }

      ui.endScroll();
      if (p.scroll.atBottom()) {
         p.stick = true;
      } else if (p.scroll.pos < p.before - 0.5F) {
         p.stick = false;
      }

      p.before = p.scroll.pos;
      float far = ui.anim(Ui.id("msg-down"), content - view - p.scroll.pos > 420.0F ? 1.0F : 0.0F, 16.0F);
      if (far > 0.01F) {
         c.push();
         c.alpha(far);
         c.shadow(Canvas.W - 56.0F, bottom - 52.0F, 40.0F, 40.0F, 20.0F, 12.0F, 0x66000000);
         if (ui.iconButton(Ui.id("msg-down"), Icon.DOWN, Canvas.W - 36.0F, bottom - 34.0F, 40.0F, Look.text(), Look.raised())) {
            p.stick = true;
            p.scroll.bottom();
         }

         ui.badge(h.unread, Canvas.W - 22.0F, bottom - 52.0F);
         c.pop();
      }
   }

   private void first(Ui ui, Person who, float view) {
      Canvas c = ui.c;
      float y = Math.max(20.0F, view * 0.5F - 110.0F);
      Parts.face(c, who, Canvas.W * 0.5F - 42.0F, y, 84.0F, Look.bg());
      Parts.title(c, who, 20.0F, Canvas.W * 0.5F, y + 116.0F, 300.0F, Look.text());
      c.paragraph(
         Face.TEXT, 14.0F, Tx.t("This is the beginning of your conversation. Say hello!", "Hier beginnt euer Gespräch. Sag Hallo!"), 60.0F, y + 142.0F, Canvas.W - 120.0F, 19.0F, Look.sub(), true
      );
   }

   private void message(Ui ui, Page p, Chat h, Msg m, float top) {
      Canvas c = ui.c;
      if (m.stamp) {
         c.centered(Face.TEXT, 12.0F, Tx.moment(m.at), Canvas.W * 0.5F, m.y - 14.0F, Look.faint());
      }

      long t = System.nanoTime();
      if (m.shown == 0L) {
         m.shown = p.placed && System.currentTimeMillis() - m.at < 8_000L ? t : 1L;
      }

      boolean mine = m.mine();
      float x = mine ? Canvas.W - SIDE - m.wide : SIDE;
      float k = m.shown == 1L ? 1.0F : Math.min(1.0F, (t - m.shown) / 2.4E8F);
      c.push();
      if (k < 1.0F) {
         float e = Ui.ease(k);
         c.alpha(e);
         c.translate(0.0F, (1.0F - e) * 16.0F);
         c.scale(0.92F + 0.08F * e, mine ? Canvas.W - SIDE : SIDE, m.y + m.high);
      }

      int id = Ui.id("msg-m", (int)(m.way == Way.THERE ? m.id : -m.at));
      boolean hit = ui.tap(id, x, m.y, m.wide, m.high);
      if (ui.held(id)) {
         Sounds.play(Sounds.TICK);
         this.menu(h, m);
      }

      c.scale(1.0F - ui.press(id) * 0.02F, x + m.wide * 0.5F, m.y + m.high * 0.5F);
      if (m.way == Way.SENDING && m.kind != Social.TEXT) {
         c.alpha(0.62F);
      }

      switch (m.kind) {
         case Social.TEXT -> this.words(c, m, x, mine);
         case Social.PHOTO -> this.photo(ui, m, x);
         case Social.CALL -> this.call(c, m, x, mine);
         case Social.POST -> this.post(ui, m, x);
         case Social.CLIP -> this.clip(c, m, x);
         case Social.SCORE -> this.score(c, m, x);
         default -> {
         }
      }

      c.pop();
      if (m.way == Way.FAILED) {
         c.right(Face.TEXT, 12.0F, Tx.t("Not sent. Tap to retry.", "Nicht gesendet. Zum Wiederholen antippen."), Canvas.W - SIDE - 4.0F, m.y + m.high + 15.0F, Look.RED);
      } else if (m == newest(h)) {
         String s = m.way == Way.SENDING ? Tx.t("Sending …", "Wird gesendet …") : h.read >= m.id ? Tx.t("Read", "Gelesen") : Tx.t("Sent", "Gesendet");
         c.right(Face.TEXT, 12.0F, s, Canvas.W - SIDE - 4.0F, m.y + m.high + 15.0F, Look.faint());
      }

      if (hit) {
         this.open(h, m, x, top + m.y - p.scroll.pos);
      }
   }

   /** Blase mit einer spitzeren Ecke unten, wo der Absender sitzt. */
   private static void bubble(Canvas c, Msg m, float x, boolean mine) {
      float r = Math.min(19.0F, m.high * 0.5F);
      // Unterwegs ist sie blasser. Deckend gemischt, damit sich nichts doppelt abzeichnet.
      float pale = m.way == Way.SENDING ? 0.38F : 0.0F;
      int from = Canvas.mix(mine ? Look.accent : Look.raised(), Look.bg(), pale);
      int to = Canvas.mix(mine ? Canvas.mix(Look.accent, Look.accent2, 0.7F) : Look.raised(), Look.bg(), pale);
      c.diagonal(x, m.y, m.wide, m.high, r, from, to);
      if (m.tail) {
         c.clip(mine ? x + m.wide - r : x, m.y + m.high - r, r, r);
         c.diagonal(x, m.y, m.wide, m.high, 5.0F, from, to);
         c.unclip();
      }
   }

   private void words(Canvas c, Msg m, float x, boolean mine) {
      bubble(c, m, x, mine);
      int color = mine ? Look.onAccent() : Look.text();
      for (int i = 0; i < m.lines.size(); i++) {
         c.text(SIZE, m.lines.get(i), x + 13.5F, m.y + 24.0F + i * LINE, color);
      }

      if (!m.link.isEmpty()) {
         float y = m.y + m.high - LINK - 1.0F;
         c.rect(x + 9.0F, y, m.wide - 18.0F, LINK - 8.0F, 13.0F, Look.alpha(color, 0.15F));
         c.icon(Icon.GLOBE, x + 25.0F, y + 14.0F, 16.0F, color);
         c.bold(13.5F, Type.fit(Face.BOLD, 13.5F, Site.shorten(m.link), m.wide - 58.0F), x + 39.0F, y + 18.8F, color);
      }
   }

   private void photo(Ui ui, Msg m, float x) {
      Canvas c = ui.c;
      String id = m.note("m");
      Tex t = m.file != null ? Pictures.file(m.file, 600) : Remote.photo(id, 600);
      c.rect(x, m.y, m.wide, m.high, 20.0F, Look.raised());
      if (t != null) {
         c.cover(t, x, m.y, m.wide, m.high, 20.0F, true);
      } else if (m.file == null && Remote.gone(id)) {
         c.icon(Icon.IMAGE, x + m.wide * 0.5F, m.y + m.high * 0.5F, 30.0F, Look.faint());
      } else {
         ui.spinner(x + m.wide * 0.5F, m.y + m.high * 0.5F, 12.0F, Look.sub());
      }

      if (m.way == Way.SENDING && t != null) {
         c.circle(x + m.wide * 0.5F, m.y + m.high * 0.5F, 22.0F, 0x99000000);
         ui.spinner(x + m.wide * 0.5F, m.y + m.high * 0.5F, 11.0F, Look.WHITE);
      }
   }

   private void call(Canvas c, Msg m, float x, boolean mine) {
      boolean lost = m.note("o").equals("missed") && !mine;
      c.rect(x, m.y, m.wide, m.high, 20.0F, Look.raised());
      c.circle(x + 30.0F, m.y + 29.0F, 18.0F, Look.alpha(lost ? Look.RED : Look.GREEN, 0.18F));
      c.icon(m.count("v") == 1L ? Icon.VIDEO : Icon.PHONE, x + 30.0F, m.y + 29.0F, 19.0F, lost ? Look.RED : Look.GREEN);
      c.bold(15.0F, Social.call(m), x + 58.0F, m.y + 27.0F, Look.text());
      c.text(12.5F, below(m), x + 58.0F, m.y + 45.0F, Look.sub());
   }

   private void post(Ui ui, Msg m, float x) {
      Canvas c = ui.c;
      c.rect(x, m.y, m.wide, m.high, 20.0F, Look.raised());
      Tex t = Remote.photo(m.note("m"), 600);
      if (t != null) {
         c.cover(t, x + 6.0F, m.y + 6.0F, m.wide - 12.0F, m.high - 52.0F, 15.0F, true);
      } else {
         ui.spinner(x + m.wide * 0.5F, m.y + (m.high - 44.0F) * 0.5F, 12.0F, Look.sub());
      }

      c.bold(14.0F, Type.fit(Face.BOLD, 14.0F, m.note("by"), m.wide - 58.0F), x + 14.0F, m.y + m.high - 17.0F, Look.text());
      c.icon(Icon.HEART, x + m.wide - 22.0F, m.y + m.high - 22.0F, 17.0F, 0xFFFF4D7D);
   }

   private void clip(Canvas c, Msg m, float x) {
      c.rect(x, m.y, m.wide, m.high, 20.0F, Look.raised());
      c.rect(x + 11.0F, m.y + 11.0F, 42.0F, 56.0F, 11.0F, 0xFF05060A);
      c.icon(Icon.PLAY, x + 33.0F, m.y + 39.0F, 20.0F, Look.WHITE);
      c.bold(14.0F, Type.fit(Face.BOLD, 14.0F, "@" + m.note("author"), m.wide - 78.0F), x + 65.0F, m.y + 28.0F, Look.text());
      String title = m.note("title").isBlank() ? Tx.t("TikTok video, tap to watch", "TikTok-Video, zum Ansehen tippen") : m.note("title");
      List<String> lines = Type.wrap(Face.TEXT, 12.5F, title, m.wide - 78.0F);
      for (int i = 0; i < Math.min(2, lines.size()); i++) {
         String s = i == 1 && lines.size() > 2 ? Type.fit(Face.TEXT, 12.5F, lines.get(1) + " …", m.wide - 78.0F) : lines.get(i);
         c.text(12.5F, s, x + 65.0F, m.y + 46.0F + i * 16.0F, Look.sub());
      }
   }

   private void score(Canvas c, Msg m, float x) {
      App game = Phone.os.app(m.note("game"));
      c.rect(x, m.y, m.wide, m.high, 20.0F, Look.raised());
      if (game != null) {
         game.icon(c, x + 12.0F, m.y + 12.0F, 46.0F);
      }

      c.text(13.0F, Social.game(m.note("game")) + Tx.t(" · record", " · Rekord"), x + 70.0F, m.y + 29.0F, Look.sub());
      c.bold(19.0F, Tx.number(m.count("best")), x + 70.0F, m.y + 52.0F, Look.text());
      c.icon(Icon.TROPHY, x + m.wide - 26.0F, m.y + 35.0F, 20.0F, Look.YELLOW);
   }

   private void open(Chat h, Msg m, float x, float y) {
      if (m.way == Way.FAILED) {
         Phone.os.ask(
            Modal.ask(Tx.t("Not sent", "Nicht gesendet"), m.trouble)
               .add(Tx.t("Delete", "Löschen"), null, true, () -> Social.discard(h, m))
               .add(Tx.t("Try again", "Noch einmal"), () -> Social.retry(h, m))
         );
         return;
      }

      switch (m.kind) {
         case Social.PHOTO -> {
            Phone.os.ui.focus(null);
            this.viewer.open(m.note("m"), m.file, (m.mine() ? Tx.t("You", "Du") : h.who.name) + " · " + Tx.moment(m.at), x, y, m.wide, m.high);
         }
         case Social.CALL -> Call.start(h.who, m.count("v") == 1L);
         case Social.POST -> PhoneApps.INSTA.show(m.count("id"));
         case Social.CLIP -> PhoneApps.CLIPS.show(m.count("id"));
         case Social.SCORE -> Phone.os.open(m.note("game"));
         default -> {
            if (!m.link.isEmpty()) {
               visit(m.link);
            }
         }
      }
   }

   private static void visit(String url) {
      Phone.os.ask(
         Modal.ask(Tx.t("Open this page?", "Diese Seite öffnen?"), Site.shorten(url))
            .add(Tx.t("Cancel", "Abbrechen"), null)
            .add(Tx.t("Open", "Öffnen"), () -> {
               if (ClipsApp.knows(url)) {
                  PhoneApps.CLIPS.visit(url);
               } else {
                  PhoneApps.WEB.visit(url);
               }
            })
      );
   }

   private void menu(Chat h, Msg m) {
      if (m.kind == Social.CALL) {
         return;
      }

      Modal s = Modal.sheet("");
      if (m.kind == Social.TEXT) {
         s.add(Tx.t("Copy", "Kopieren"), Icon.COPY, false, () -> {
            Minecraft.getInstance().keyboardHandler.setClipboard(m.text);
            Phone.os.ui.toast(Tx.t("Copied", "Kopiert"));
         });
      }

      if (m.way != Way.THERE) {
         s.add(Tx.t("Try again", "Noch einmal senden"), Icon.SEND, false, () -> Social.retry(h, m));
         s.add(Tx.t("Delete", "Löschen"), Icon.TRASH, true, () -> Social.discard(h, m));
      } else if (m.mine()) {
         s.add(Tx.t("Delete for both", "Für beide löschen"), Icon.TRASH, true, () -> Social.unsend(h, m));
      } else {
         s.add(Tx.t("Report", "Melden"), Icon.FLAG, true, () -> Parts.report(5, m.id, null));
      }

      Phone.os.ask(s);
   }

   // ------------------------------------------------------------ Schreiben

   /** @return Oberkante der Schreibzeile */
   private float composer(Ui ui, Chat h, boolean front) {
      Canvas c = ui.c;
      float low = Canvas.H - Math.max(24.0F, ui.keyboard);
      if (!Social.friend(h.who)) {
         float y = low - 58.0F;
         c.rect(0.0F, y - 4.0F, Canvas.W, Canvas.H - y + 4.0F, 0.0F, Look.bg());
         c.rect(0.0F, y - 4.0F, Canvas.W, 0.75F, 0.0F, Look.line());
         c.centered(Face.TEXT, 13.5F, Tx.t("You are not friends. Then you cannot write.", "Ihr seid keine Freunde, deshalb geht Schreiben nicht."), Canvas.W * 0.5F, y + 26.0F, Look.sub());
         return y - 4.0F;
      }

      this.write.hint = Tx.t("Message", "Nachricht");
      float rows = Math.max(1.0F, Math.min(5.0F, this.written / LINE));
      float box = ui.anim(Ui.id("msg-box"), rows * LINE + 19.0F, 24.0F);
      float y = low - box - 9.0F;
      c.rect(0.0F, y - 9.0F, Canvas.W, Canvas.H - y + 9.0F, 0.0F, Look.bg());
      c.rect(0.0F, y - 9.0F, Canvas.W, 0.75F, 0.0F, Look.line());
      if (ui.iconButton(Ui.id("msg-plus"), Icon.PLUS, 30.0F, low - 29.0F, 36.0F, Look.text(), Look.raised())) {
         this.add(h);
      }

      c.rect(56.0F, y, Canvas.W - 56.0F - 14.0F, box, Math.min(20.0F, box * 0.5F), Look.raised());
      boolean some = !this.write.text().isBlank();
      float room = Canvas.W - 56.0F - 14.0F - 62.0F;
      ui.beginScroll(this.writeScroll, 62.0F, y + 1.0F, room + 6.0F, box - 2.0F, this.written + 17.0F);
      float was = this.written;
      this.written = ui.area(this.write, Ui.id("msg-write"), 72.0F, 8.5F, room - 8.0F, box - 18.0F, SIZE, LINE);
      ui.endScroll();
      if (this.write.caret() == this.write.text().length() && (was != this.written || this.written > 5.0F * LINE)) {
         this.writeScroll.bottom();
      }

      float k = ui.anim(Ui.id("msg-send"), some ? 1.0F : 0.0F, 22.0F);
      if (k > 0.5F) {
         c.push();
         c.scale(0.7F + 0.3F * k, Canvas.W - 34.0F, low - 28.5F);
         if (ui.iconButton(Ui.id("msg-send"), Icon.SEND, Canvas.W - 34.0F, low - 28.5F, 32.0F, Look.onAccent(), Look.accent)) {
            this.send();
         }

         c.pop();
      } else if (ui.iconButton(Ui.id("msg-image"), Icon.IMAGE, Canvas.W - 35.0F, low - 28.5F, 22.0F, Look.sub(), 0)) {
         this.fromGallery(h);
      }

      if (front && !this.write.text().equals(this.typed)) {
         this.typed = this.write.text();
         if (!this.typed.isBlank()) {
            Social.typing(h);
         }
      }

      return y - 9.0F;
   }

   private void send() {
      Page p = this.nav.top();
      if (p.kind == Kind.CHAT && this.writing != null && !this.write.text().isBlank()) {
         String s = this.write.take();
         this.typed = "";
         this.writing.draft = "";
         p.stick = true;
         Social.send(this.writing, s);
      }
   }

   private void fromGallery(Chat h) {
      Phone.os.ui.focus(null);
      PhoneApps.PHOTOS.pick("messages", (Path f) -> {
         this.nav.top().stick = true;
         Social.send(h, f);
      });
   }

   private void picture(Chat h, Path file) {
      this.nav.top().stick = true;
      Social.send(h, file);
   }

   /** Bilder, die jemand ins offene Gespraech zieht. */
   @Override
   public boolean drop(List<Path> files) {
      Page p = this.nav.top();
      if (p.kind != Kind.CHAT || this.viewer.shown() || !Social.friend(p.who)) {
         return false;
      }

      List<Path> good = Pick.pictures(files);
      if (!good.isEmpty()) {
         Chat h = Social.chat(p.who);
         String many = good.size() + Tx.t(" pictures", " Bilder");
         Phone.os.ask(
            Modal.ask(
                  Tx.t("Send " + (good.size() == 1 ? "this picture" : many) + "?", (good.size() == 1 ? "Dieses Bild" : many) + " senden?"),
                  Tx.t("To ", "An ") + p.who.name
               )
               .add(Tx.t("Cancel", "Abbrechen"), null)
               .add(Tx.t("Send", "Senden"), () -> good.forEach(f -> this.picture(h, f)))
         );
      }

      return true;
   }

   private void add(Chat h) {
      Modal m = Modal.sheet(Tx.t("Add", "Hinzufügen"))
         .add(Tx.t("Photo from the gallery", "Foto aus der Galerie"), Icon.IMAGE, false, () -> this.fromGallery(h))
         .add(Tx.t("Picture from this PC", "Bild von diesem PC"), Icon.FOLDER, false, () -> Pick.choose(f -> this.picture(h, f)))
         .add(Tx.t("Open camera", "Kamera öffnen"), Icon.CAMERA, false, () -> Phone.os.open("camera"));
      var player = Minecraft.getInstance().player;
      if (player != null) {
         m.add(Tx.t("My position", "Meine Position"), Icon.FLAG, false, () -> {
            String place = Me.place() + ": " + (int)Math.floor(player.getX()) + " / " + (int)Math.floor(player.getY()) + " / " + (int)Math.floor(player.getZ());
            this.write.insert(this.write.text().isBlank() ? place : " " + place);
         });
      }

      Phone.os.ask(m);
   }
}
