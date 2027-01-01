package com.vexor.phone.net;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.apps.CallsApp;
import com.vexor.phone.audio.Memo;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.ui.Note;
import com.vexor.phone.ui.Tx;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Sprachnachrichten: was Freunde hinterlassen haben, und eigene auf dem Weg zu ihnen. Sie liegen auf dem Vexor-Server, bis der
 * Empfaenger sie loescht; der Ton kommt erst auf dieses Handy, wenn jemand die Nachricht antippt.
 */
public final class Mailbox {
   public static final class Mail {
      public final long id;
      public final Person who;
      public final long at;
      public final float seconds;
      public boolean heard;
      /** Der Ton, sobald er geholt ist. */
      public Memo memo;
      public boolean loading;
      /** Den Ton gibt es nicht mehr. */
      public boolean gone;
      private final String file;

      private Mail(JsonObject o, Person who) {
         this.id = Data.number(o, "id", 0L);
         this.who = who;
         this.at = Data.number(o, "at", 0L);
         this.seconds = Data.number(o, "ms", 0L) / 1000.0F;
         this.heard = Data.number(o, "heard", 0L) == 1L;
         this.file = Data.text(o, "file", "");
      }
   }

   /** Eine eigene Sprachnachricht. Klappt das Verschicken nicht, geht sie beim naechsten Versuch ohne neues Hochladen hinaus. */
   public static final class Out {
      private final Person to;
      private final Memo memo;
      private String file;

      public Out(Person to, Memo memo) {
         this.to = to;
         this.memo = memo;
      }

      /** @param done bekommt null, wenn sie in der Mailbox des anderen liegt, sonst den Grund */
      public void send(Consumer<Cloud.No> done) {
         if (this.file != null) {
            this.deliver(done);
            return;
         }

         Pictures.background(() -> {
            byte[] data = this.memo.pack();
            Cloud.game(() -> Cloud.upload("voice", data, (ok, no) -> {
               if (ok == null) {
                  done.accept(no);
               } else {
                  this.file = Data.text(ok.getAsJsonObject(), "id", "");
                  this.deliver(done);
               }
            }));
         });
      }

      private void deliver(Consumer<Cloud.No> done) {
         Cloud.ask("mail.send", Cloud.body("id", this.to.id, "media", this.file), (ok, no) -> {
            if (no != null && no.is("media")) {
               // Zu lange gewartet: der Server hat den Ton schon weggeraeumt.
               this.file = null;
            }

            done.accept(no);
         });
      }
   }

   /** Das Neueste zuerst. */
   private static List<Mail> list = List.of();
   /** Hier geloescht, aber der Server weiss es vielleicht noch nicht. */
   private static final Set<Long> DROPPED = new HashSet<>();
   private static boolean loaded;
   private static boolean loading;
   private static long retryAt;

   private Mailbox() {
   }

   public static List<Mail> list() {
      return list;
   }

   /** Einmal geholt, seit das Spiel laeuft? */
   public static boolean known() {
      return loaded || !list.isEmpty();
   }

   /** So viele sind noch nicht angehoert. */
   public static int fresh() {
      int n = 0;
      for (Mail m : list) {
         n += m.heard ? 0 : 1;
      }

      return n;
   }

   /** Wann die neueste kam, die noch niemand angehoert hat; 0 = keine. */
   public static long newest() {
      for (Mail m : list) {
         if (!m.heard) {
            return m.at;
         }
      }

      return 0L;
   }

   // ------------------------------------------------------------ Vom Server

   /** Zwanzigmal je Sekunde: holt die Liste, wenn sie nicht mehr stimmt. */
   public static void tick() {
      if (!loaded && !loading && Social.known && Cloud.online() && System.currentTimeMillis() >= retryAt) {
         loading = true;
         Cloud.ask("mail.list", null, (ok, no) -> {
            loading = false;
            if (ok == null) {
               retryAt = System.currentTimeMillis() + 5_000L;
            } else {
               loaded = true;
               fill(ok);
            }
         });
      }
   }

   static void stale() {
      loaded = false;
   }

   static void empty() {
      list = List.of();
      DROPPED.clear();
      loaded = false;
      retryAt = 0L;
   }

   private static Mail mail(JsonObject o) {
      Person who = Social.person(o.get("who"));
      return who == null ? null : new Mail(o, who);
   }

   private static void fill(JsonElement from) {
      List<Mail> out = new ArrayList<>();
      for (JsonElement e : Cloud.list(from)) {
         Mail there = mail(e.getAsJsonObject());
         if (there == null) {
            continue;
         }

         if (DROPPED.contains(there.id)) {
            forget(there);
            continue;
         }

         // Was schon hier ist, behaelt seinen Ton und laeuft weiter.
         Mail here = list.stream().filter(m -> m.id == there.id).findFirst().orElse(there);
         if (here.heard && !there.heard) {
            tell(here);
         }

         here.heard |= there.heard;
         out.add(here);
      }

      list = out;
      announce();
   }

   /** Was ankam, waehrend das Spiel zu war, bekommt zusammen eine Mitteilung. */
   private static void announce() {
      long told = Data.number(Data.section(Data.mine, "calls"), "mail", 0L);
      List<Mail> fresh = list.stream().filter(m -> !m.heard && m.id > told).toList();
      if (!fresh.isEmpty()) {
         Mail m = fresh.get(0);
         Data.put("calls", "mail", m.id);
         if (fresh.size() == 1) {
            note(m);
         } else {
            Phone.os.notify(new Note("phone", "mail", Tx.t("Voicemail", "Mailbox"), fresh.size() + Tx.t(" new voicemails", " neue Sprachnachrichten"), m.who::face, CallsApp::mailbox));
         }
      }
   }

   private static void note(Mail m) {
      // Zum verpassten Anruf gehoert jetzt etwas Besseres.
      Phone.os.clear("missed-phone-" + m.who.id);
      Phone.os.clear("missed-calls-" + m.who.id);
      Phone.os.notify(
         new Note("phone", key(m), m.who.name, Tx.t("New voicemail · ", "Neue Sprachnachricht · ") + Tx.duration(Math.max(1, Math.round(m.seconds))), m.who::face, CallsApp::mailbox)
      );
   }

   private static String key(Mail m) {
      return "mail-" + m.who.id;
   }

   static void arrived(JsonObject o) {
      Mail m = mail(o);
      if (m == null || list.stream().anyMatch(x -> x.id == m.id)) {
         return;
      }

      List<Mail> out = new ArrayList<>(list);
      out.add(0, m);
      list = out;
      if (m.id > Data.number(Data.section(Data.mine, "calls"), "mail", 0L)) {
         Data.put("calls", "mail", m.id);
      }

      if (CallsApp.listening()) {
         Sounds.play(Sounds.RECEIVED);
      } else {
         note(m);
      }
   }

   // ------------------------------------------------------------ Anhoeren und Loeschen

   /** Holt den Ton. Danach steht er in {@link Mail#memo}, oder {@link Mail#gone} ist wahr. */
   public static void open(Mail m) {
      if (m.memo != null || m.loading || m.gone) {
         return;
      }

      m.loading = true;
      Cloud.download(m.file, data -> {
         if (data == null) {
            m.loading = false;
            Phone.os.ui.toast(Cloud.say(new Cloud.No("offline")));
            return;
         }

         Pictures.background(() -> {
            Memo memo = Memo.open(data);
            Cloud.game(() -> {
               m.loading = false;
               m.memo = memo;
               m.gone = memo == null;
            });
         });
      });
   }

   public static void heard(Mail m) {
      if (!m.heard) {
         m.heard = true;
         tell(m);
         Phone.os.clear(key(m));
      }
   }

   private static void tell(Mail m) {
      Cloud.ask("mail.heard", Cloud.body("id", m.id), (ok, no) -> {
      });
   }

   public static void drop(Mail m) {
      DROPPED.add(m.id);
      list = list.stream().filter(x -> x != m).toList();
      Phone.os.clear(key(m));
      forget(m);
   }

   private static void forget(Mail m) {
      Cloud.ask("mail.drop", Cloud.body("id", m.id), (ok, no) -> {
         // Ohne Verbindung geht es beim naechsten Laden der Liste noch einmal hinaus.
         if (no != null && !no.is("offline") && !no.is("gone")) {
            Phone.os.ui.toast(Cloud.say(no));
            DROPPED.remove(m.id);
            stale();
         }
      });
   }
}
