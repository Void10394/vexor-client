package com.vexor.phone.apps;

import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Cloud;
import com.vexor.phone.net.Person;
import com.vexor.phone.net.Social;
import com.vexor.phone.ui.Field;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** Suchfeld fuer Spieler: zeigt sofort passende Freunde und kurz danach alle anderen, die der Vexor-Server kennt. */
final class Finder {
   private final String place;
   private final Boolean video;
   private boolean calls = true;
   final Field field = new Field("", 16).only(cp -> cp < 128 && (Character.isLetterOrDigit(cp) || cp == '_'));
   private String seen = "";
   private String asked = "";
   private long changedAt;
   private boolean busy;
   private Map<Person, String> found = Map.of();

   /** @param video welche Anrufart hinter den Freunden steht; null = beide */
   Finder(String place, Boolean video) {
      this.place = place;
      this.video = video;
   }

   /** Ohne Anrufknoepfe hinter den Freunden. */
   Finder plain() {
      this.calls = false;
      return this;
   }

   /** Wird gerade gesucht? Dann zeigt die App statt ihrer Liste die Treffer. */
   boolean active() {
      return !this.field.text().isEmpty();
   }

   void clear() {
      this.field.set("");
      this.found = Map.of();
      this.asked = "";
   }

   void draw(Ui ui, float y) {
      this.field.hint = Tx.t("Search players", "Spieler suchen");
      ui.field(this.field, Ui.id("find-" + this.place), 16.0F, y, Canvas.W - 32.0F, 42.0F, Icon.SEARCH);
      if (this.active() && ui.iconButton(Ui.id("find-clear-" + this.place), Icon.CLOSE, Canvas.W - 36.0F, y + 21.0F, 15.0F, Look.sub(), 0)) {
         this.clear();
         ui.focus(null);
      }

      String text = this.field.text();
      long now = System.currentTimeMillis();
      if (!text.equals(this.seen)) {
         this.seen = text;
         this.changedAt = now;
      }

      if (text.length() < 2) {
         this.found = Map.of();
         this.asked = "";
      } else if (!text.equals(this.asked) && !this.busy && now - this.changedAt > 350L && Cloud.online()) {
         this.asked = text;
         this.busy = true;
         Social.search(text, m -> {
            this.busy = false;
            this.found = m;
         });
      }
   }

   /** @param open was ein Tipp auf die Zeile tut @return die Hoehe des Inhalts */
   float results(Ui ui, float y, Consumer<Person> open) {
      Canvas c = ui.c;
      float from = y;
      String low = this.field.text().toLowerCase(Locale.ROOT);
      List<Person> friends = new ArrayList<>();
      for (Person p : Social.friends) {
         if (p.name.toLowerCase(Locale.ROOT).contains(low)) {
            friends.add(p);
         }
      }

      if (!friends.isEmpty()) {
         y += Parts.section(c, Tx.t("Friends", "Freunde"), y);
         for (Person p : friends) {
            if (Parts.row(ui, Ui.id("find-friend-" + this.place, (int)p.id), p, p.status(), Look.sub(), y, !this.calls ? 20.0F : this.video == null ? 104.0F : 56.0F)) {
               open.accept(p);
            }

            if (this.calls) {
               Parts.callButtons(ui, p, this.video, y);
            }

            y += Parts.ROW;
         }
      }

      boolean title = false;
      for (Map.Entry<Person, String> e : this.found.entrySet()) {
         Person p = e.getKey();
         if (friends.contains(p) || !p.name.toLowerCase(Locale.ROOT).startsWith(low) && !low.startsWith(this.asked.toLowerCase(Locale.ROOT))) {
            continue;
         }

         if (!title) {
            title = true;
            y += Parts.section(c, Tx.t("On the Vexor server", "Auf dem Vexor-Server"), y);
         }

         String tie = Parts.tie(p, e.getValue());
         String line = switch (tie) {
            case "asked" -> Tx.t("Request sent", "Anfrage geschickt");
            case "asks" -> Tx.t("Wants to be your friend", "Möchte dein Freund sein");
            case "blocked" -> Tx.t("blocked", "blockiert");
            default -> p.on ? Tx.t("online", "online") : "Vexor";
         };
         if (Parts.row(ui, Ui.id("find-row-" + this.place, (int)p.id), p, line, Look.sub(), y, tie.equals("asked") ? 20.0F : 122.0F)) {
            open.accept(p);
         }

         if (tie.equals("asks")) {
            Parts.answer(ui, p, y);
         } else if (tie.equals("none") && ui.button(Ui.id("find-add-" + this.place, (int)p.id), Tx.t("Add", "Hinzufügen"), Canvas.W - 126.0F, y + 17.0F, 110.0F, 36.0F, Ui.PRIMARY)) {
            Social.ask(p);
         }

         y += Parts.ROW;
      }

      if (friends.isEmpty() && !title) {
         if (this.busy || !this.asked.equals(this.field.text()) && this.field.text().length() >= 2 && Cloud.online()) {
            ui.spinner(Canvas.W * 0.5F, y + 70.0F, 13.0F, Look.accent);
         } else if (this.field.text().length() < 2) {
            c.centered(Face.TEXT, 14.5F, Tx.t("Type at least two letters.", "Tippe mindestens zwei Buchstaben."), Canvas.W * 0.5F, y + 70.0F, Look.sub());
         } else {
            ui.empty(
               Icon.SEARCH,
               Tx.t("Nobody found", "Niemand gefunden"),
               Tx.t("Only players with a Vexor account show up here. Check the spelling or invite your friend.", "Hier stehen nur Spieler mit einem Vexor-Konto. Prüfe die Schreibweise oder lade deinen Freund ein."),
               y + 130.0F
            );
         }

         y += 260.0F;
      }

      return y - from;
   }
}
