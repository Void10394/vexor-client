package com.vexor.phone.net;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.apps.CallsApp;
import com.vexor.phone.apps.MessagesApp;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.ui.Note;
import com.vexor.phone.ui.Tx;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;

/** Freunde, Anfragen und Nachrichten. Der Server meldet jede Aenderung von selbst; hier steht immer der neueste Stand. */
public final class Social {
   /** Das eigene Konto. */
   public static final class Self {
      public long id;
      public String name = "";
      public String minecraft = "";
      public String minecraftName = "";
      public boolean proven;
      public boolean staff;
      public String bio = "";
      /** Andere sehen nicht, ob man online ist. */
      public boolean hidden;
      public long born;
   }

   public static final int TEXT = 0;
   public static final int PHOTO = 1;
   public static final int CALL = 2;
   public static final int POST = 3;
   public static final int CLIP = 4;
   public static final int SCORE = 5;

   public enum Way {
      THERE, SENDING, FAILED
   }

   public static final class Msg {
      public long id;
      public long who;
      public long at;
      public int kind;
      public String text = "";
      public JsonObject data;
      public Way way = Way.THERE;
      /** Warum sie nicht ankam. */
      public String trouble = "";
      /** Eigenes Foto, solange es noch hochgeladen wird. */
      public Path file;
      private String key = "";
      private JsonObject extra;
      /** Zeilen, Groesse und Platz der Blase, vom Zeichnen gemerkt. */
      public List<String> lines;
      /** Die erste Adresse im Text oder leer. */
      public String link = "";
      public float wide;
      public float high;
      public float y;
      /** Davor steht die Uhrzeit. */
      public boolean stamp;
      /** Die letzte in einer Reihe desselben Absenders. */
      public boolean tail;
      /** Wann sie zum ersten Mal zu sehen war; 0 = noch nie. */
      public long shown;

      public boolean mine() {
         return this.who == me.id;
      }

      public String note(String key) {
         return Data.text(this.data, key, "");
      }

      public long count(String key) {
         return Data.number(this.data, key, 0L);
      }
   }

   public static final class Chat {
      public final Person who;
      /** Aelteste zuerst. */
      public final List<Msg> list = new ArrayList<>();
      public Msg last;
      public int unread;
      /** Bis zu dieser Nachricht hat der andere gelesen. */
      public long read;
      public boolean loaded;
      public boolean loading;
      public boolean more;
      public long typingUntil;
      /** Wo die drei Punkte stehen, vom Zeichnen gemerkt. */
      public float dots;
      private long typedAt;
      public String draft = "";

      private Chat(Person who) {
         this.who = who;
      }
   }

   public static Self me = new Self();
   public static final List<Person> friends = new ArrayList<>();
   /** Wer mein Freund werden will. */
   public static final List<Person> asks = new ArrayList<>();
   /** Wen ich gefragt habe. */
   public static final List<Person> asked = new ArrayList<>();
   public static final List<Chat> chats = new ArrayList<>();
   /** Ungelesene Neuigkeiten aus Instacraft und Clips. */
   public static int news;
   /** Mitteilung des Vexor-Teams. */
   public static String notice = "";
   /** Einmal verbunden gewesen, seit das Spiel laeuft. */
   public static boolean known;
   private static final Map<Long, Person> PEOPLE = new HashMap<>();
   private static final Random DICE = new Random();
   private static long clock;
   private static final Comparator<Person> ORDER = Comparator.comparing((Person p) -> !p.on).thenComparing(p -> p.name.toLowerCase(java.util.Locale.ROOT));

   private Social() {
   }

   // ------------------------------------------------------------ Personen

   /** Liest eine Karte vom Server und frischt die Person auf; null bei Unsinn. */
   public static Person person(JsonElement card) {
      if (card == null || !card.isJsonObject()) {
         return null;
      }

      JsonObject o = card.getAsJsonObject();
      long id = Data.number(o, "id", 0L);
      if (id <= 0L) {
         return null;
      }

      Person p = PEOPLE.computeIfAbsent(id, Person::new);
      p.name = Data.text(o, "n", p.name);
      String u = Data.text(o, "u", "");
      try {
         p.minecraft = u.isEmpty() ? null : UUID.fromString(u);
      } catch (IllegalArgumentException e) {
         p.minecraft = null;
      }

      p.proven = Data.number(o, "v", 0L) == 1L;
      p.staff = Data.number(o, "r", 0L) == 1L;
      if (o.has("on")) {
         p.on = Data.flag(o, "on", false);
         p.seen = Data.number(o, "seen", 0L);
      }

      return p;
   }

   public static List<Person> people(JsonElement list) {
      List<Person> out = new ArrayList<>();
      for (JsonElement e : Cloud.list(list)) {
         Person p = person(e);
         if (p != null) {
            out.add(p);
         }
      }

      return out;
   }

   public static boolean friend(Person p) {
      return friends.contains(p);
   }

   private static void sort() {
      friends.sort(ORDER);
   }

   /** Aendert etwas am eigenen Konto: bio (Text ueber mich) oder quiet (niemand sieht, ob ich online bin). */
   public static void change(JsonObject what) {
      Cloud.ask("me.set", what, (ok, no) -> {
         if (ok != null) {
            self(ok.getAsJsonObject());
         } else {
            Phone.os.ui.toast(Cloud.say(no));
         }
      });
   }

   static void self(JsonObject o) {
      Self s = new Self();
      s.id = Data.number(o, "id", 0L);
      s.name = Data.text(o, "n", "");
      s.minecraft = Data.text(o, "u", "");
      s.minecraftName = Data.text(o, "mcn", "");
      s.proven = Data.number(o, "v", 0L) == 1L;
      s.staff = Data.number(o, "r", 0L) == 1L;
      s.bio = Data.text(o, "bio", "");
      s.hidden = Data.flag(o, "quiet", false);
      s.born = Data.number(o, "born", 0L);
      me = s;
      person(o);
   }

   /** Das eigene Konto so, wie andere es sehen; null, solange niemand angemeldet ist. */
   public static Person myself() {
      return PEOPLE.get(me.id);
   }

   // ------------------------------------------------------------ Vom Server

   static void hello(JsonObject m) {
      self(m.getAsJsonObject("me"));
      refill(friends, m.get("friends"));
      refill(asks, m.get("asks"));
      refill(asked, m.get("asked"));
      sort();
      news = (int)Data.number(m, "news", 0L);
      notice = Data.text(m, "note", "");
      List<Chat> old = new ArrayList<>(chats);
      chats.clear();

      for (JsonElement e : Cloud.list(m.get("chats"))) {
         JsonObject o = e.getAsJsonObject();
         Person who = person(o.get("who"));
         if (who == null) {
            continue;
         }

         Chat c = old.stream().filter(x -> x.who == who).findFirst().orElseGet(() -> new Chat(who));
         Msg last = message(o.getAsJsonObject("last"));
         // Waehrend der Pause kam etwas dazu: beim naechsten Ansehen neu laden.
         if (c.loaded && (c.list.isEmpty() || newest(c) != last.id)) {
            c.loaded = false;
         }

         c.last = last;
         c.unread = (int)Data.number(o, "unread", 0L);
         c.read = Data.number(o, "read", 0L);
         c.loading = false;
         chats.add(c);
         old.remove(c);
      }

      // Gespraeche mit Nachrichten, die noch nicht draussen sind, und gerade erst geoeffnete bleiben.
      for (Chat c : old) {
         if (friend(c.who) && (c.list.isEmpty() || c.list.stream().anyMatch(x -> x.way != Way.THERE))) {
            c.loading = false;
            chats.add(c);
         }
      }

      known = true;
      Mailbox.stale();
      for (Chat c : chats) {
         for (Msg x : List.copyOf(c.list)) {
            if (x.way == Way.SENDING) {
               post(c, x);
            }
         }
      }

      order();
   }

   private static long newest(Chat c) {
      for (int i = c.list.size() - 1; i >= 0; i--) {
         if (c.list.get(i).way == Way.THERE) {
            return c.list.get(i).id;
         }
      }

      return 0L;
   }

   private static void refill(List<Person> to, JsonElement from) {
      to.clear();
      to.addAll(people(from));
   }

   /** Ohne Leitung weiss niemand, wer gerade da ist. Der naechste Gruss des Servers sagt es neu. */
   static void offline() {
      long now = System.currentTimeMillis();
      for (Person p : PEOPLE.values()) {
         if (p.on) {
            p.on = false;
            p.seen = now;
         }
      }

      sort();
   }

   /** Abgemeldet: nichts bleibt im Speicher. */
   static void empty() {
      me = new Self();
      friends.clear();
      asks.clear();
      asked.clear();
      chats.clear();
      PEOPLE.clear();
      news = 0;
      notice = "";
      known = false;
      Feed.empty();
      Mailbox.empty();
   }

   static void push(String p, JsonObject m) {
      switch (p) {
         case "msg" -> arrived(Data.number(m, "chat", 0L), message(m.getAsJsonObject("m")));
         case "read" -> {
            Chat c = find(Data.number(m, "id", 0L));
            if (c != null) {
               c.read = Math.max(c.read, Data.number(m, "upto", 0L));
            }
         }
         case "seen" -> {
            Chat c = find(Data.number(m, "id", 0L));
            if (c != null) {
               c.unread = 0;
               Phone.os.clear(key(c.who));
            }
         }
         case "typing" -> {
            Chat c = find(Data.number(m, "id", 0L));
            if (c != null) {
               c.typingUntil = System.currentTimeMillis() + 6_000L;
            }
         }
         case "unmsg" -> {
            Chat c = find(Data.number(m, "id", 0L));
            if (c != null) {
               gone(c, Data.number(m, "m", 0L));
            }
         }
         case "ask" -> {
            Person who = person(m.get("who"));
            if (who != null && !asks.contains(who)) {
               asks.add(0, who);
               tell("ask-" + who.id, who, who.name, Tx.t("wants to be your friend", "möchte dein Freund sein"), () -> MessagesApp.show(Phone.os, null));
            }
         }
         case "asked" -> {
            Person who = person(m.get("who"));
            if (who != null && !asked.contains(who)) {
               asked.add(0, who);
            }
         }
         case "friend" -> {
            Person who = person(m.get("who"));
            if (who != null) {
               boolean wanted = asked.contains(who);
               befriend(who);
               if (wanted) {
                  tell("ask-" + who.id, who, who.name, Tx.t("is your friend now", "ist jetzt dein Freund"), () -> MessagesApp.show(Phone.os, who));
               }
            }
         }
         case "unfriend" -> {
            Person who = PEOPLE.get(Data.number(m, "id", 0L));
            if (who != null) {
               friends.remove(who);
               asks.remove(who);
               asked.remove(who);
               Phone.os.clear("ask-" + who.id);
            }
         }
         case "on" -> {
            Person who = PEOPLE.get(Data.number(m, "id", 0L));
            if (who != null) {
               who.on = Data.flag(m, "on", false);
               who.seen = Data.number(m, "seen", who.seen);
               sort();
            }
         }
         case "mail" -> Mailbox.arrived(m.getAsJsonObject("m"));
         case "mails" -> Mailbox.stale();
         case "note" -> {
            notice = Data.text(m, "text", "");
            if (!notice.isEmpty()) {
               Phone.os.notify(new Note("settings", "team", "Vexor", notice, null, null));
            }
         }
         default -> {
            for (Consumer<Push> l : LISTENERS) {
               l.accept(new Push(p, m));
            }
         }
      }
   }

   /** Meldungen, die eine App angehen (Neuigkeiten, neue Beitraege). */
   public record Push(String kind, JsonObject data) {
   }

   public static final List<Consumer<Push>> LISTENERS = new ArrayList<>();

   private static void tell(String key, Person who, String title, String text, Runnable open) {
      Phone.os.notify(new Note("messages", key, title, text, who::face, open));
   }

   private static void befriend(Person who) {
      asks.remove(who);
      asked.remove(who);
      if (!friends.contains(who)) {
         friends.add(who);
      }

      sort();
   }

   // ------------------------------------------------------------ Freunde

   /** @param done bekommt die Treffer; der zweite Wert sagt, wie man zueinander steht (none, asked, asks, friend, blocked) */
   public static void search(String text, Consumer<Map<Person, String>> done) {
      Cloud.ask("who.find", Cloud.body("q", text), (ok, no) -> {
         Map<Person, String> out = new java.util.LinkedHashMap<>();
         for (JsonElement e : Cloud.list(ok)) {
            Person p = person(e);
            if (p != null) {
               out.put(p, Data.text(e.getAsJsonObject(), "state", "none"));
            }
         }

         done.accept(out);
      });
   }

   public static void ask(Person p) {
      Cloud.ask("friend.ask", Cloud.body("id", p.id), (ok, no) -> {
         if (no != null) {
            Phone.os.ui.toast(Cloud.say(no));
         } else if (ok.isJsonObject()) {
            person(ok);
            befriend(p);
            Sounds.play(Sounds.POWER);
         } else if (!asked.contains(p) && !friends.contains(p)) {
            asked.add(0, p);
            Phone.os.ui.toast(Tx.t("Request sent to ", "Anfrage geschickt an ") + p.name);
         }
      });
   }

   public static void accept(Person p) {
      Cloud.ask("friend.yes", Cloud.body("id", p.id), (ok, no) -> {
         if (no != null) {
            asks.remove(p);
            Phone.os.ui.toast(Cloud.say(no));
         } else {
            person(ok);
            befriend(p);
            Sounds.play(Sounds.POWER);
         }
      });
      Phone.os.clear("ask-" + p.id);
   }

   /** Anfrage ablehnen oder zuruecknehmen, oder die Freundschaft beenden. */
   public static void leave(Person p) {
      Cloud.ask("friend.no", Cloud.body("id", p.id), (ok, no) -> {
         if (no != null) {
            Phone.os.ui.toast(Cloud.say(no));
         } else {
            friends.remove(p);
            asks.remove(p);
            asked.remove(p);
         }
      });
      Phone.os.clear("ask-" + p.id);
   }

   public static void block(Person p, boolean on, Runnable done) {
      Cloud.ask("block", Cloud.body("id", p.id, "on", on), (ok, no) -> {
         if (no != null) {
            Phone.os.ui.toast(Cloud.say(no));
            return;
         }

         p.blocked = on;
         if (on) {
            friends.remove(p);
            asks.remove(p);
            asked.remove(p);
         }

         if (done != null) {
            done.run();
         }
      });
   }

   // ------------------------------------------------------------ Gespraeche

   private static Chat find(long id) {
      for (Chat c : chats) {
         if (c.who.id == id) {
            return c;
         }
      }

      return null;
   }

   private static String key(Person p) {
      return "chat-" + p.id;
   }

   /** Das Gespraech mit dieser Person; es wird noch nichts angelegt, solange niemand schreibt. */
   public static Chat chat(Person p) {
      Chat c = find(p.id);
      if (c == null) {
         c = new Chat(p);
         chats.add(c);
      }

      return c;
   }

   /** Leere Gespraeche verschwinden wieder aus der Liste. */
   public static List<Chat> shown() {
      List<Chat> out = new ArrayList<>();
      for (Chat c : chats) {
         if (c.last != null || !c.draft.isBlank()) {
            out.add(c);
         }
      }

      return out;
   }

   /** Ungelesene Nachrichten von dieser Person. */
   public static int unread(Person p) {
      Chat c = find(p.id);
      return c == null ? 0 : c.unread;
   }

   public static int unread() {
      int n = 0;
      for (Chat c : chats) {
         n += c.unread;
      }

      return n;
   }

   private static void order() {
      chats.sort((a, b) -> Long.compare(b.last == null ? 0L : b.last.at, a.last == null ? 0L : a.last.at));
   }

   private static Msg message(JsonObject o) {
      Msg m = new Msg();
      m.id = Data.number(o, "id", 0L);
      m.who = Data.number(o, "who", 0L);
      m.at = Data.number(o, "at", 0L);
      m.kind = (int)Data.number(o, "kind", 0L);
      m.text = Data.text(o, "text", "");
      m.data = o.has("data") && o.get("data").isJsonObject() ? o.getAsJsonObject("data") : null;
      return m;
   }

   public static void load(Chat c, boolean older) {
      if (c.loading || !Cloud.online() || older && !c.more) {
         return;
      }

      c.loading = true;
      Long before = null;
      if (older) {
         for (Msg m : c.list) {
            if (m.way == Way.THERE) {
               before = m.id;
               break;
            }
         }
      }

      Cloud.ask("chat.load", Cloud.body("id", c.who.id, "before", before), (ok, no) -> {
         c.loading = false;
         if (ok == null) {
            return;
         }

         JsonObject o = ok.getAsJsonObject();
         List<Msg> got = new ArrayList<>();
         Cloud.list(o.get("list")).forEach(e -> got.add(message(e.getAsJsonObject())));
         if (!older) {
            c.list.removeIf(m -> m.way == Way.THERE);
         }

         for (Msg m : got) {
            c.list.removeIf(x -> x.way == Way.THERE && x.id == m.id);
         }

         c.list.addAll(0, got);
         c.more = Data.flag(o, "more", false);
         c.read = Math.max(c.read, Data.number(o, "read", 0L));
         c.loaded = true;
      });
   }

   /** Der Spieler sieht das Gespraech gerade an. */
   public static void look(Chat c) {
      if (!c.loaded) {
         load(c, false);
      }

      long last = newest(c);
      if (c.unread > 0 && c.loaded && last > 0L && Cloud.online()) {
         c.unread = 0;
         Cloud.ask("chat.read", Cloud.body("id", c.who.id, "upto", last), (ok, no) -> {
         });
         Phone.os.clear(key(c.who));
      }
   }

   private static void arrived(long with, Msg m) {
      Chat c = find(with);
      if (c == null) {
         Person p = PEOPLE.get(with);
         if (p == null) {
            // Kennt dieses Handy den anderen noch nicht, fragt es kurz nach.
            Cloud.ask("who.get", Cloud.body("id", with), (ok, no) -> {
               if (person(ok) != null) {
                  arrived(with, m);
               }
            });
            return;
         }

         c = chat(p);
         c.loaded = true;
      }

      if (m.mine()) {
         Msg twin = c.list.stream().filter(x -> x.way == Way.SENDING && x.kind == m.kind && x.text.equals(m.text)).findFirst().orElse(null);
         if (twin != null) {
            confirm(c, twin, m);
            return;
         }
      }

      if (c.list.stream().anyMatch(x -> x.way == Way.THERE && x.id == m.id)) {
         return;
      }

      if (c.loaded) {
         int at = c.list.size();
         while (at > 0 && c.list.get(at - 1).way != Way.THERE) {
            at--;
         }

         c.list.add(at, m);
      }

      if (c.last == null || c.last.way != Way.SENDING) {
         c.last = m;
      }

      order();
      c.typingUntil = 0L;
      if (m.kind == CALL && m.note("o").equals("missed") && !m.mine()) {
         CallsApp.missed(c.who, m.count("v") == 1L);
      }

      if (m.mine() || m.kind == CALL) {
         return;
      }

      boolean looking = MessagesApp.looking(c);
      if (!looking) {
         c.unread++;
         Chat open = c;
         tell(key(c.who), c.who, c.who.name, preview(m, false), () -> MessagesApp.show(Phone.os, open.who));
      } else {
         c.unread++;
         look(c);
         Sounds.play(Sounds.RECEIVED);
      }
   }

   private static void confirm(Chat c, Msg mine, Msg there) {
      mine.id = there.id;
      mine.at = there.at;
      mine.data = there.data;
      mine.way = Way.THERE;
      if (c.last == mine || c.last == null || c.last.way == Way.THERE && c.last.at <= mine.at) {
         c.last = mine;
      }

      c.list.sort(Comparator.comparingLong(x -> x.way == Way.THERE ? x.id : Long.MAX_VALUE));
      order();
   }

   private static void gone(Chat c, long id) {
      c.list.removeIf(m -> m.way == Way.THERE && m.id == id);
      if (c.last != null && c.last.id == id) {
         if (!c.list.isEmpty()) {
            c.last = c.list.get(c.list.size() - 1);
         } else {
            // Was davor war, weiss nur der Server.
            c.loaded = false;
            c.last.kind = TEXT;
            c.last.text = Tx.t("Message deleted", "Nachricht gelöscht");
            c.last.lines = null;
         }
      }
   }

   // ------------------------------------------------------------ Schreiben

   /** Jetzt, aber nie zweimal dasselbe: daran erkennt die Oberflaeche eine Nachricht, die noch keine Nummer hat. */
   private static long stamp() {
      return clock = Math.max(clock + 1L, System.currentTimeMillis());
   }

   private static Msg outgoing(int kind, String text, JsonObject extra) {
      Msg m = new Msg();
      byte[] k = new byte[8];
      DICE.nextBytes(k);
      m.who = me.id;
      m.at = stamp();
      m.kind = kind;
      m.text = text;
      m.way = Way.SENDING;
      m.key = HexFormat.of().formatHex(k);
      m.extra = extra;
      return m;
   }

   private static void add(Chat c, Msg m) {
      c.list.add(m);
      c.last = m;
      order();
   }

   public static void send(Chat c, String text) {
      Msg m = outgoing(TEXT, text.strip(), null);
      add(c, m);
      post(c, m);
      Sounds.play(Sounds.SENT);
   }

   /** Beitrag, Clip oder Rekord weitergeben. */
   public static void share(Chat c, int kind, JsonObject what, JsonObject shown) {
      Msg m = outgoing(kind, "", what);
      m.data = shown;
      add(c, m);
      post(c, m);
      Sounds.play(Sounds.SENT);
   }

   public static void send(Chat c, Path photo) {
      Msg m = outgoing(PHOTO, "", null);
      m.file = photo;
      add(c, m);
      Sounds.play(Sounds.SENT);
      post(c, m);
   }

   public static void retry(Chat c, Msg m) {
      m.way = Way.SENDING;
      m.at = stamp();
      c.list.remove(m);
      add(c, m);
      post(c, m);
   }

   public static void discard(Chat c, Msg m) {
      c.list.remove(m);
      if (c.last == m) {
         c.last = c.list.isEmpty() ? null : c.list.get(c.list.size() - 1);
      }
   }

   private static void failed(Msg m, Cloud.No no) {
      // Ohne Verbindung bleibt sie stehen und geht nach dem Verbinden von selbst hinaus.
      if (!no.is("offline")) {
         m.way = Way.FAILED;
         m.trouble = Cloud.say(no);
      }
   }

   private static void post(Chat c, Msg m) {
      if (!Cloud.online()) {
         return;
      }

      if (m.kind == PHOTO && m.extra == null) {
         photo(m.file, (id, no) -> {
            if (id == null) {
               failed(m, no);
            } else {
               m.extra = Cloud.body("media", id.getAsString());
               post(c, m);
            }
         });
         return;
      }

      JsonObject q = m.extra == null ? new JsonObject() : m.extra.deepCopy();
      q.addProperty("id", c.who.id);
      q.addProperty("kind", m.kind);
      q.addProperty("text", m.text);
      q.addProperty("k", m.key);
      Cloud.ask("chat.send", q, (ok, no) -> {
         if (ok == null) {
            failed(m, no);
         } else if (m.way != Way.THERE) {
            confirm(c, m, message(ok.getAsJsonObject()));
         }
      });
   }

   /** Verkleinert ein Foto und laedt es hoch; die Antwort ist seine Kennung. */
   public static void photo(Path file, Cloud.Answer done) {
      Pictures.background(() -> {
         byte[] small;

         try {
            small = shrink(Files.readAllBytes(file));
         } catch (IOException | RuntimeException e) {
            Data.LOG.warn("[Vexor] Handy: Foto {} geht nicht: {}", file.getFileName(), e.toString());
            small = null;
         }

         byte[] jpeg = small;
         Cloud.game(() -> {
            if (jpeg == null) {
               done.on(null, new Cloud.No("image"));
            } else {
               Cloud.upload("media", jpeg, (ok, no) -> done.on(ok == null ? null : ok.getAsJsonObject().get("id"), no));
            }
         });
      });
   }

   /** Hoechstens 1920 Punkte lang und klein genug fuer den Server. */
   private static byte[] shrink(byte[] data) throws IOException {
      BufferedImage image = Pictures.own(data, 1920);
      return image == null ? null : pack(image);
   }

   /** Als JPEG unter 690 kB, ohne sichtbaren Unterschied auf dem Handy. */
   static byte[] pack(BufferedImage image) throws IOException {
      byte[] out = null;
      for (float q = 0.9F; q > 0.3F; q -= 0.12F) {
         out = Pictures.jpeg(image, q);
         if (out.length < 690_000) {
            return out;
         }
      }

      return Pictures.jpeg(Pictures.scale(image, 1280), 0.6F);
   }

   public static void typing(Chat c) {
      long now = System.currentTimeMillis();
      if (now - c.typedAt > 4_000L && friend(c.who) && c.who.on && Cloud.online()) {
         c.typedAt = now;
         Cloud.ask("chat.typing", Cloud.body("id", c.who.id), (ok, no) -> {
         });
      }
   }

   /** Nimmt eine eigene Nachricht auf beiden Handys zurueck. */
   public static void unsend(Chat c, Msg m) {
      Cloud.ask("chat.unsend", Cloud.body("m", m.id), (ok, no) -> {
         if (no != null) {
            Phone.os.ui.toast(Cloud.say(no));
         } else {
            gone(c, m.id);
         }
      });
   }

   /** Leert den Verlauf nur auf dieser Seite. */
   public static void clear(Chat c) {
      Cloud.ask("chat.clear", Cloud.body("id", c.who.id), (ok, no) -> {
         if (no != null) {
            Phone.os.ui.toast(Cloud.say(no));
         } else {
            c.list.clear();
            c.last = null;
            c.unread = 0;
            c.more = false;
            chats.remove(c);
         }
      });
   }

   /** @param done laeuft, wenn die Meldung angekommen ist; darf fehlen */
   public static void report(int kind, long id, String why, Runnable done) {
      Cloud.ask("report", Cloud.body("kind", kind, "id", id, "why", why), (ok, no) -> {
         Phone.os.ui.toast(no != null ? Cloud.say(no) : Tx.t("Thanks. The Vexor team will take a look.", "Danke. Das Vexor-Team sieht es sich an."));
         if (no == null && done != null) {
            done.run();
         }
      });
   }

   // ------------------------------------------------------------ In Worten

   public static String game(String id) {
      return switch (id) {
         case "voidway" -> "Voidway";
         case "skyhop" -> "Skyhop";
         case "orefuse" -> "Orefuse";
         default -> id;
      };
   }

   /** Eine Zeile fuer Uebersicht und Mitteilung. */
   public static String preview(Msg m, boolean named) {
      String s = switch (m.kind) {
         case PHOTO -> Tx.t("Photo", "Foto");
         case CALL -> call(m);
         case POST -> Tx.t("Post by ", "Beitrag von ") + m.note("by");
         case CLIP -> Tx.t("Video by ", "Video von ") + m.note("author");
         case SCORE -> game(m.note("game")) + ": " + Tx.number(m.count("best"));
         default -> m.text.replace('\n', ' ');
      };
      return named && m.mine() && m.kind != CALL ? Tx.t("You: ", "Du: ") + s : s;
   }

   public static String call(Msg m) {
      boolean video = m.count("v") == 1L;
      String what = video ? Tx.t("Video call", "Videoanruf") : Tx.t("Call", "Anruf");
      return switch (m.note("o")) {
         case "done" -> what + " · " + Tx.duration(m.count("s"));
         case "declined" -> what + Tx.t(" · declined", " · abgelehnt");
         default -> m.mine() ? what + Tx.t(" · no answer", " · keine Antwort") : (video ? Tx.t("Missed video call", "Verpasster Videoanruf") : Tx.t("Missed call", "Verpasster Anruf"));
      };
   }

   public static List<Person> sorted(List<Person> list) {
      List<Person> out = new ArrayList<>(list);
      Collections.sort(out, ORDER);
      return out;
   }
}
