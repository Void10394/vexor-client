package com.vexor.phone.apps;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.net.Cloud;
import com.vexor.phone.net.Feed;
import com.vexor.phone.net.Feed.Item;
import com.vexor.phone.ui.Field;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import com.vexor.phone.web.Pane;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;

/** Zwei Reiter: TikTok selbst, mit dem eigenen Konto, und die Videos, die Vexor-Spieler geteilt haben. */
public final class ClipsApp extends SiteApp {
   private static final Pattern LINK = Pattern.compile("https://(?:(?:www|m|vm|vt)\\.)?tiktok\\.com/\\S+");
   /** Adresse des Videos, das auf der Seite von TikTok gerade in der Mitte steht, oder leer. */
   private static final String SEEN = """
      (()=>{const m=location.pathname.match(/^\\/@([\\w.-]+)\\/video\\/(\\d{8,25})/);
      if(m)return'https://www.tiktok.com/@'+m[1]+'/video/'+m[2];
      let best=null,far=1e9;
      for(const a of document.querySelectorAll('article')){const r=a.getBoundingClientRect(),d=Math.abs((r.top+r.bottom-innerHeight)/2);
      if(r.height>100&&d<far){far=d;best=a}}
      if(!best)return'';
      const w=best.querySelector('[id^="xgwrapper-"]'),n=w&&w.id.match(/(\\d{15,22})$/),u=best.querySelector('a[href^="/@"]'),
      p=u&&u.getAttribute('href').match(/^\\/@([\\w.-]+)/);
      return n&&p?'https://www.tiktok.com/@'+p[1]+'/video/'+n[1]:''})()""";
   private final Players players = new Players("clips", this::window, this::paste);
   /** Welcher Reiter offen ist; null, bis die Einstellungen gelesen sind. */
   private Boolean ours;

   public ClipsApp() {
      super(
         "clips",
         "TikTok",
         "https://www.tiktok.com/foryou",
         false,
         0.8F,
         new String[]{
            "Real TikTok videos to swipe through. Sign in on TikTok's own page to see your account, or watch what other players shared.",
            "Echte TikTok-Videos zum Durchwischen. Melde dich auf der Seite von TikTok an, um dein Konto zu sehen, oder schau, was andere Spieler geteilt haben."
         },
         new String[]{"TikTok wants you to sign in after the first video.", "TikTok möchte nach dem ersten Video, dass du dich anmeldest."}
      );
   }

   /** Fuehrt diese Adresse zu TikTok? */
   static boolean knows(String url) {
      return LINK.matcher(url).matches();
   }

   private boolean ours() {
      if (this.ours == null) {
         this.ours = Data.flag(Data.section(Data.here, "web"), "clips-players", false);
      }

      return this.ours;
   }

   private void ours(boolean on) {
      this.ours = on;
      Data.putHere("web", "clips-players", on);
   }

   // ------------------------------------------------------------ Von aussen

   /** Zeigt ein geteiltes Video und danach die anderen aus derselben Liste. */
   public void show(Feed f, Item i) {
      this.ours = true;
      this.players.show(f, i);
      Phone.os.open(this);
   }

   /** Oeffnet ein einzelnes geteiltes Video, zum Beispiel aus einem Gespraech. */
   public void show(long clip) {
      Feed.get(Feed.CLIP, clip, i -> {
         if (i != null) {
            this.show(Feed.of(i), i);
         }
      });
   }

   /** Oeffnet eine Adresse von TikTok im Reiter mit dem eigenen Konto. */
   void visit(String url) {
      this.ours = false;
      this.site.window(url);
      Phone.os.open(this);
   }

   /** Der Player hat ein Fenster geoeffnet, zum Beispiel die Seite des Videos. */
   private void window(Pane child) {
      String url = child.url();
      if (knows(url)) {
         // Lieber in der Ansicht, die auch der andere Reiter zeigt: Die Seite fuers Handy will nur in die App von TikTok.
         child.close();
         this.visit(url);
      } else {
         this.ours = false;
         this.site.adopt(child);
      }
   }

   // ------------------------------------------------------------ Teilen

   /** Das Video, das gerade zu sehen ist, sonst ein eingefuegter Link. */
   private void share() {
      if (this.ours() || !this.known()) {
         this.paste();
         return;
      }

      this.site.script(SEEN, s -> {
         String url = "";
         try {
            url = s == null ? "" : JsonParser.parseString(s).getAsString();
         } catch (JsonParseException | IllegalStateException | UnsupportedOperationException ignored) {
            // Dann eben von Hand.
         }

         if (!knows(url)) {
            this.paste();
            return;
         }

         String found = url;
         String by = url.substring(url.indexOf('@'), url.indexOf("/video/"));
         Phone.os.ask(
            Modal.ask(Tx.t("Share with all players?", "Mit allen Spielern teilen?"), Tx.t("The video by " + by + " then shows up in “Players”.", "Das Video von " + by + " steht dann unter „Spieler“."))
               .add(Tx.t("Cancel", "Abbrechen"), null)
               .add(Tx.t("Share", "Teilen"), () -> this.send(found))
         );
      });
   }

   private void paste() {
      if (!Cloud.signedIn()) {
         SetupApp.account();
         return;
      }

      Field f = new Field("https://vm.tiktok.com/…", 400);
      String copied = Minecraft.getInstance().keyboardHandler.getClipboard();
      if (copied != null && knows(copied.strip())) {
         f.set(copied.strip());
      }

      f.onEnter(() -> {
         Phone.os.back();
         this.send(f.text());
      });
      Phone.os.ask(
         Modal.ask(Tx.t("Share a TikTok", "Ein TikTok teilen"), Tx.t("In TikTok, tap “Share”, then “Copy link”. Paste it here with Ctrl + V.", "Tippe bei TikTok auf „Teilen“ und dann auf „Link kopieren“. Füge ihn hier mit Strg + V ein."))
            .field(f)
            .add(Tx.t("Cancel", "Abbrechen"), null)
            .add(Tx.t("Share", "Teilen"), () -> this.send(f.text()))
      );
   }

   private void send(String text) {
      var m = LINK.matcher(text);
      if (!m.find()) {
         Phone.os.ui.toast(Tx.t("That is not a link to a TikTok video.", "Das ist kein Link zu einem TikTok-Video."));
         return;
      }

      Feed.clip(m.group(), i -> {
         if (i != null) {
            boolean mine = i.mine();
            Phone.os.ui.toast(mine ? Tx.t("Shared with all players", "Mit allen Spielern geteilt") : Tx.t(i.who.name + " has already shared this", i.who.name + " hat das schon geteilt"));
            this.players.added(i);
            if (Phone.os.showing(this.id)) {
               this.ours(true);
            }
         }
      });
   }

   // ------------------------------------------------------------ App

   @Override
   public void opened() {
      this.players.visit();
   }

   @Override
   public void closed() {
      this.players.vanish();
   }

   @Override
   public boolean landscape() {
      return !this.ours() && super.landscape();
   }

   @Override
   public boolean fullscreen() {
      return this.ours() ? this.players.dark() : super.fullscreen();
   }

   @Override
   public int status() {
      return this.ours() ? 0 : super.status();
   }

   @Override
   public float toastBottom() {
      return this.ours() ? 716.0F : super.toastBottom();
   }

   @Override
   public boolean wheel(float steps) {
      return this.ours() ? this.players.wheel(steps) : super.wheel(steps);
   }

   @Override
   public boolean page(int by, boolean again) {
      return this.ours() ? this.players.page(by, again) : super.page(by, again);
   }

   @Override
   public boolean feed() {
      return this.ours() ? this.players.dark() : super.feed();
   }

   @Override
   public boolean key(int scancode, boolean down) {
      return this.ours() && this.players.key(scancode, down);
   }

   @Override
   public boolean back() {
      return this.ours() ? this.players.back() : super.back();
   }

   @Override
   public void draw(Ui ui) {
      if (this.ours()) {
         this.players.draw(ui, this::head);
      } else if (!this.known() && !this.site.covered()) {
         this.hello(ui);
         this.head(ui);
      } else if (this.landscape() || this.fullscreen()) {
         this.site.draw(ui, Site.TOP);
      } else {
         this.site.draw(ui, Players.TOP);
         this.head(ui);
      }
   }

   /** Die beiden Reiter ueber dem Video, daneben das Plus. */
   private void head(Ui ui) {
      boolean ours = this.ours();
      int ink = ours ? this.players.dark() ? Look.WHITE : Look.text() : this.known() || this.site.covered() ? this.site.status() : Look.text();
      if (ours && this.players.aside() && ui.iconButton(Ui.id("clips-back"), Icon.BACK, 28.0F, 69.0F, 24.0F, ink, 0)) {
         this.players.back();
      }

      int now = ours ? 1 : 0;
      int next = ui.segments(Ui.id("clips-tabs"), new String[]{"TikTok", Tx.t("Players", "Spieler")}, now, 90.0F, 50.0F, Canvas.W - 180.0F);
      if (next != now) {
         this.ours(next == 1);
      }

      if (ui.iconButton(Ui.id("clips-share"), Icon.PLUS, Canvas.W - 32.0F, 69.0F, 26.0F, ink, 0)) {
         this.share();
      }
   }
}
