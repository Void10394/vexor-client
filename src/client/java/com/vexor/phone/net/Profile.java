package com.vexor.phone.net;

import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.audio.Sounds;
import java.util.List;
import java.util.function.Consumer;

/** Was der Server ueber einen Spieler weiss, dazu seine Beitraege und Videos. */
public final class Profile {
   public final Person who;
   public final Feed posts;
   public final Feed clips;
   public String bio = "";
   public String minecraft = "";
   public String state = "none";
   public int postCount;
   public int clipCount;
   public int followers;
   public int following;
   /** Folge ich ihm? */
   public boolean follows;
   private boolean loaded;
   private boolean loading;
   private long loadedAt;
   private String trouble = "";

   public Profile(Person who) {
      this.who = who;
      this.posts = Feed.posts("user", who);
      this.clips = Feed.clips(who);
   }

   public boolean mine() {
      return this.who.id == Social.me.id;
   }

   public boolean loaded() {
      return this.loaded;
   }

   public String trouble() {
      return this.trouble;
   }

   /** In jedem Bild aufrufen: laedt beim ersten Mal und frischt danach gelegentlich auf. */
   public void look() {
      if (!this.loading && Cloud.online() && System.currentTimeMillis() - this.loadedAt > (this.loaded ? 60_000L : 4_000L)) {
         this.refresh();
      }
   }

   public void refresh() {
      if (this.loading || !Cloud.online()) {
         return;
      }

      this.loading = true;
      this.loadedAt = System.currentTimeMillis();
      Cloud.ask("who.get", Cloud.body("id", this.who.id), (ok, no) -> {
         this.loading = false;
         if (ok == null) {
            this.trouble = Cloud.say(no);
            return;
         }

         JsonObject o = ok.getAsJsonObject();
         Social.person(o);
         this.trouble = "";
         this.loaded = true;
         this.bio = Data.text(o, "bio", "");
         this.minecraft = Data.text(o, "mcn", "");
         this.state = Data.text(o, "state", "none");
         this.postCount = (int)Data.number(o, "posts", 0L);
         this.clipCount = (int)Data.number(o, "clips", 0L);
         this.followers = (int)Data.number(o, "followers", 0L);
         this.following = (int)Data.number(o, "following", 0L);
         this.follows = Data.flag(o, "follows", false);
      });
   }

   public void follow(boolean on) {
      if (this.follows == on) {
         return;
      }

      this.follows = on;
      this.followers = Math.max(0, this.followers + (on ? 1 : -1));
      Sounds.play(on ? Sounds.LIKE : Sounds.TICK);
      follow(this.who, on, good -> {
         if (!good && this.follows == on) {
            this.follows = !on;
            this.followers = Math.max(0, this.followers + (on ? -1 : 1));
         }
      });
   }

   static void follow(Person p, boolean on, Consumer<Boolean> done) {
      Cloud.ask("follow", Cloud.body("id", p.id, "on", on), (ok, no) -> {
         if (no != null) {
            Phone.os.ui.toast(Cloud.say(no));
         }

         done.accept(no == null);
      });
   }

   /** Wer ihm folgt oder wem er folgt; null, wenn es nicht geladen hat. */
   public static void people(Person p, boolean followers, Consumer<List<Person>> done) {
      Cloud.ask("follow.list", Cloud.body("id", p.id, "of", followers ? "followers" : "following"), (ok, no) -> {
         if (no != null) {
            Phone.os.ui.toast(Cloud.say(no));
         }

         done.accept(ok == null ? null : Social.people(ok));
      });
   }
}
