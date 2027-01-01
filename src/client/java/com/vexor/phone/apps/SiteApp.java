package com.vexor.phone.apps;

import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import com.vexor.phone.web.Pane;

/**
 * Eine App, in der die echte Seite eines Dienstes laeuft. Wer sein Konto benutzen will, meldet sich dort selbst an; Vexor
 * sieht weder Passwort noch Konto.
 */
public class SiteApp extends App {
   private final String name;
   private final String address;
   private final String[] about;
   private final String[] account;
   private boolean snaps;
   protected final Site site;

   /**
    * @param phone zeigt die Seite, wie sie auf Handys aussieht, sonst die fuer Computer
    * @param fits Zoom, bei dem die Computer-Seite auf das Handy passt
    * @param about was die App ist, englisch und deutsch
    * @param account was man ueber das Anmelden wissen muss, englisch und deutsch
    */
   public SiteApp(String id, String name, String home, boolean phone, float fits, String[] about, String[] account) {
      super(id);
      this.name = name;
      this.address = Site.shorten(home).replaceFirst("^(m|accounts)\\.", "");
      this.about = about;
      this.account = account;
      this.site = new Site(id, home, phone, fits);
   }

   /** Hier fotografiert man vor allem: Die Erklaerung am Anfang sagt darum auch, was die Kamera zeigt. */
   public SiteApp snaps() {
      this.snaps = true;
      return this;
   }

   @Override
   public String name() {
      return this.name;
   }

   @Override
   public String category() {
      return Tx.t("Social & video", "Soziales und Video");
   }

   @Override
   public String about() {
      return Tx.t(this.about[0], this.about[1]);
   }

   private String key() {
      return "known-" + this.id;
   }

   /** Hat der Spieler die Erklaerung am Anfang schon gesehen? */
   protected boolean known() {
      return Data.flag(Data.section(Data.here, "web"), this.key(), false);
   }

   @Override
   public boolean landscape() {
      return this.site.landscape();
   }

   @Override
   public boolean fullscreen() {
      return this.site.fullscreen();
   }

   @Override
   public int status() {
      return this.known() ? this.site.status() : 0;
   }

   @Override
   public boolean wheel(float steps) {
      return this.known() && this.site.wheel(steps);
   }

   /** Beim Umsehen mit der Kamera fuehrt jeder Klick zum Finger zurueck. */
   @Override
   public void click(int button) {
      Phone.touch();
   }

   @Override
   public boolean page(int by, boolean again) {
      if (this.known()) {
         this.site.page(by, again);
      }

      return this.known();
   }

   @Override
   public boolean feed() {
      return this.known();
   }

   @Override
   public boolean back() {
      return this.known() && this.site.back();
   }

   @Override
   public void draw(Ui ui) {
      if (this.known()) {
         this.site.draw(ui, Site.TOP);
      } else {
         this.hello(ui);
      }
   }

   /** Vor dem ersten Mal: was hier laeuft und wem man sein Passwort gibt. */
   protected void hello(Ui ui) {
      Canvas c = ui.c;
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
      c.shadow(Canvas.W * 0.5F - 48.0F, 126.0F, 96.0F, 96.0F, 26.0F, 24.0F, Look.dark ? 0x80000000 : 0x40101426);
      this.icon(c, Canvas.W * 0.5F - 48.0F, 116.0F, 96.0F);
      c.centered(Face.BOLD, 27.0F, this.name, Canvas.W * 0.5F, 252.0F, Look.text());
      float y = 312.0F;
      y = this.point(c, Icon.GLOBE, Look.BLUE, y, Tx.t("The real site", "Die echte Seite"), Tx.t("You see " + this.address + " itself, just as big as your phone.", "Du siehst " + this.address + " selbst, so groß wie dein Handy."));
      y = this.point(
         c,
         Icon.USER,
         Look.GREEN,
         y,
         Tx.t("Your own account", "Dein eigenes Konto"),
         Tx.t(this.account[0] + " Vexor never sees your password, and you stay signed in.", this.account[1] + " Vexor sieht dein Passwort nie, und du bleibst angemeldet.")
      );
      if (this.snaps) {
         this.point(
            c,
            Icon.CAMERA,
            0xFFFF9F43,
            y,
            Tx.t("With your phone's camera", "Mit der Kamera vom Handy"),
            Tx.t(
               "Tap the camera on the page and allow it. It shows your Minecraft world, never your real face.",
               "Tipp auf der Seite auf die Kamera und erlaube sie. Sie zeigt deine Minecraft-Welt, nie dein echtes Gesicht."
            )
         );
      } else {
         this.point(
            c,
            Icon.BOLT,
            0xFFFF9F43,
            y,
            Tx.t("Runs only while you look", "Läuft nur, wenn du hinschaust"),
            Tx.t("Put the phone away and it rests, so your game stays smooth.", "Steckst du das Handy weg, ruht sie. So bleibt dein Spiel flüssig.")
         );
      }

      if (ui.button(Ui.id("site-go"), Tx.t("Continue", "Weiter"), 24.0F, 726.0F, Canvas.W - 48.0F, 52.0F, Ui.PRIMARY)) {
         Data.putHere("web", this.key(), true);
      }

      if (!Pane.works()) {
         c.centered(Face.TEXT, 12.5F, Tx.t("Opens in the browser of your PC", "Öffnet sich im Browser deines PCs"), Canvas.W * 0.5F, 706.0F, Look.faint());
      }
   }

   private float point(Canvas c, Icon icon, int color, float y, String title, String text) {
      c.tile(30.0F, y, 44.0F, 44.0F, 13.0F, Canvas.mix(color, 0xFFFFFFFF, 0.18F), color);
      c.icon(icon, 52.0F, y + 22.0F, 25.0F, Look.WHITE);
      c.bold(17.0F, title, 92.0F, y + 15.0F, Look.text());
      return y + 38.0F + c.paragraph(Face.TEXT, 14.5F, text, 92.0F, y + 36.0F, Canvas.W - 122.0F, 20.0F, Look.sub(), false) + 14.0F;
   }
}
