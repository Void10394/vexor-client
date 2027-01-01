package com.vexor.phone.apps;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Me;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Field;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Nav;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import com.vexor.phone.Phone;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

/** Notizen: kurze Texte, die mit dem Konto mitwandern. Auf Wunsch traegt ein Knopf ein, wo man gerade steht. */
public final class NotesApp extends App {
   private static final int MOST = 40;

   private static final class Page {
      final Scroll scroll = new Scroll();
      /** -1 = die Liste. */
      long note = -1L;
   }

   private final Nav<Page> nav = new Nav<>(new Page());
   private final Field text = new Field("", 1200).many();
   private long open = -1L;
   private long owner;

   public NotesApp() {
      super("notes");
   }

   @Override
   public String name() {
      return Tx.t("Notes", "Notizen");
   }

   @Override
   public String category() {
      return Tx.t("Useful", "Nützlich");
   }

   @Override
   public String about() {
      return Tx.t("Write down what you want to remember: shopping lists, plans, places. One tap adds the spot you are standing on.", "Schreib auf, was du dir merken willst: Einkaufslisten, Pläne, Orte. Ein Tipp trägt die Stelle ein, an der du gerade stehst.");
   }

   // ------------------------------------------------------------ Daten

   private static JsonArray list() {
      JsonElement e = Data.section(Data.mine, "notes").get("list");
      return e != null && e.isJsonArray() ? e.getAsJsonArray() : new JsonArray();
   }

   private static JsonObject find(long id) {
      for (JsonElement e : list()) {
         if (e.isJsonObject() && Data.number(e.getAsJsonObject(), "id", 0L) == id) {
            return e.getAsJsonObject();
         }
      }

      return null;
   }

   /** Schreibt die Notiz; eine leere verschwindet. Die zuletzt geaenderte steht oben. */
   private static void write(long id, String text) {
      JsonObject old = find(id);
      if (old != null && Data.text(old, "text", "").equals(text)) {
         return;
      }

      JsonArray out = new JsonArray();
      if (!text.isBlank()) {
         JsonObject n = new JsonObject();
         n.addProperty("id", id);
         n.addProperty("text", text);
         n.addProperty("at", System.currentTimeMillis());
         out.add(n);
      }

      for (JsonElement e : list()) {
         if (out.size() < MOST && e.isJsonObject() && Data.number(e.getAsJsonObject(), "id", 0L) != id) {
            out.add(e);
         }
      }

      Data.put("notes", "list", out);
   }

   /** Abgemeldet oder ein anderes Konto: die offene Notiz gehoert nicht hierher. */
   private void check() {
      long now = Data.owner();
      if (now != this.owner) {
         if (this.owner != 0L) {
            this.open = -1L;
            this.text.set("");
            this.nav.reset(new Page());
         }

         this.owner = now;
      }
   }

   private void save() {
      this.check();
      if (this.open >= 0L) {
         write(this.open, this.text.text());
      }
   }

   @Override
   public void opened() {
      this.check();
      if (this.open >= 0L) {
         // Seit dem letzten Mal kann sie auf einem anderen PC weitergeschrieben worden sein.
         JsonObject n = find(this.open);
         this.text.set(n == null ? "" : Data.text(n, "text", ""));
      }
   }

   @Override
   public void closed() {
      this.save();
   }

   @Override
   public boolean back() {
      this.save();
      this.open = -1L;
      return this.nav.pop();
   }

   private void edit(long id) {
      this.save();
      JsonObject n = find(id);
      this.open = id;
      this.text.set(n == null ? "" : Data.text(n, "text", ""));
      Page p = new Page();
      p.note = id;
      this.nav.push(p);
   }

   // ------------------------------------------------------------ Bild

   @Override
   public void draw(Ui ui) {
      this.check();
      this.nav.draw(ui, p -> {
         ui.c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
         if (p.note < 0L) {
            this.index(ui, p);
         } else {
            this.editor(ui, p);
         }
      });
   }

   private void index(Ui ui, Page p) {
      Canvas c = ui.c;
      List<JsonObject> all = new ArrayList<>();
      list().forEach(e -> all.add(e.getAsJsonObject()));
      ui.beginScroll(p.scroll, 0.0F, 98.0F, Canvas.W, Canvas.H - 98.0F, 20.0F + all.size() * 88.0F + 110.0F);
      float y = 10.0F;

      for (int i = 0; i < all.size(); i++) {
         JsonObject n = all.get(i);
         String[] lines = Data.text(n, "text", "").strip().split("\n", 3);
         int id = Ui.id("note", (int)Data.number(n, "id", 0L));
         if (ui.tap(id, 16.0F, y, Canvas.W - 32.0F, 78.0F)) {
            this.edit(Data.number(n, "id", 0L));
         }

         c.rect(16.0F, y, Canvas.W - 32.0F, 78.0F, 20.0F, Canvas.mix(Look.card(), Look.raised(), ui.press(id)));
         c.rect(16.0F + 14.0F, y + 18.0F, 4.0F, 42.0F, 2.0F, 0xFFFFC23D);
         c.bold(16.5F, Type.fit(Face.BOLD, 16.5F, lines[0], 300.0F), 46.0F, y + 32.0F, Look.text());
         String second = lines.length > 1 ? lines[1] : "";
         String when = Tx.when(Data.number(n, "at", 0L));
         float w = c.text(13.5F, when, 46.0F, y + 54.0F, Look.accent);
         c.text(13.5F, Type.fit(Face.TEXT, 13.5F, second, 288.0F - w), 46.0F + w + 9.0F, y + 54.0F, Look.sub());
         y += 88.0F;
      }

      if (all.isEmpty()) {
         ui.empty(Icon.TEXT, Tx.t("No notes yet", "Noch keine Notizen"), Tx.t("Tap the plus to write your first one.", "Tippe auf das Plus und schreib deine erste."), 250.0F);
      }

      ui.endScroll();
      ui.header(this.name(), false);
      if (ui.iconButton(Ui.id("note-new"), Icon.PLUS, Canvas.W - 34.0F, 76.0F, 36.0F, Look.onAccent(), Look.accent)) {
         if (all.size() >= MOST) {
            ui.toast(Tx.t("That is the most notes the phone can keep", "Mehr Notizen passen nicht auf das Handy"));
         } else {
            this.edit(System.currentTimeMillis() % 1_000_000_000L);
            ui.focus(this.text);
         }
      }
   }

   private void editor(Ui ui, Page p) {
      Canvas c = ui.c;
      this.text.hint = Tx.t("Write something …", "Schreib etwas …");
      float high = Canvas.H - 98.0F - Math.max(0.0F, ui.keyboard) - 62.0F;
      ui.beginScroll(p.scroll, 0.0F, 98.0F, Canvas.W, high, this.height + 40.0F);
      this.height = ui.area(this.text, Ui.id("note-text"), 22.0F, 12.0F, Canvas.W - 44.0F, high - 30.0F, 17.0F, 25.0F);
      ui.endScroll();
      if (ui.header(Tx.t("Note", "Notiz"), true)) {
         ui.focus(null);
         this.back();
      }

      float y = Canvas.H - Math.max(26.0F, ui.keyboard) - 54.0F;
      if (ui.button(Ui.id("note-place"), Tx.t("Add my position", "Meine Position"), Icon.FLAG, 16.0F, y, 214.0F, 44.0F, Ui.SECONDARY, Minecraft.getInstance().player != null)) {
         var player = Minecraft.getInstance().player;
         String place = Me.place() + ": " + (int)Math.floor(player.getX()) + " / " + (int)Math.floor(player.getY()) + " / " + (int)Math.floor(player.getZ());
         this.text.insert(this.text.text().isEmpty() || this.text.text().endsWith("\n") ? place + "\n" : "\n" + place + "\n");
      }

      if (ui.iconButton(Ui.id("note-copy"), Icon.SHARE, 262.0F, y + 22.0F, 40.0F, Look.text(), Look.raised())) {
         Minecraft.getInstance().keyboardHandler.setClipboard(this.text.text());
         ui.toast(Tx.t("Copied", "Kopiert"));
      }

      if (ui.iconButton(Ui.id("note-delete"), Icon.TRASH, Canvas.W - 38.0F, y + 22.0F, 40.0F, Look.RED, Look.raised())) {
         Phone.os.ask(
            Modal.ask(Tx.t("Delete this note?", "Diese Notiz löschen?"), Tx.t("This cannot be undone.", "Das lässt sich nicht rückgängig machen."))
               .add(Tx.t("Cancel", "Abbrechen"), null)
               .add(Tx.t("Delete", "Löschen"), null, true, () -> this.drop(ui))
         );
      }
   }

   private void drop(Ui ui) {
      this.text.set("");
      write(this.open, "");
      this.open = -1L;
      ui.focus(null);
      this.nav.pop();
   }

   private float height = 100.0F;
}