package com.vexor.phone.apps;

import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.net.Person;
import com.vexor.phone.net.Profile;
import com.vexor.phone.net.Social;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.List;

/** Wer einem Spieler folgt oder wem er folgt. */
final class PeoplePage implements Leaf {
   private final boolean followers;
   private final Scroll scroll = new Scroll();
   private List<Person> list;
   private boolean failed;

   PeoplePage(Person who, boolean followers) {
      this.followers = followers;
      Profile.people(who, followers, all -> {
         this.list = all;
         this.failed = all == null;
      });
   }

   @Override
   public void draw(Ui ui, Place place) {
      Canvas c = ui.c;
      int n = this.list == null ? 0 : this.list.size();
      ui.beginScroll(this.scroll, 0.0F, 98.0F, Canvas.W, Canvas.H - 98.0F, n * Parts.ROW + 60.0F);
      if (this.list == null && !this.failed) {
         ui.spinner(Canvas.W * 0.5F, 250.0F, 14.0F, Deeds.PINK);
      } else if (n == 0) {
         ui.empty(
            this.failed ? Icon.OFFLINE : Icon.USERS,
            this.failed ? Tx.t("Could not load", "Konnte nicht laden") : this.followers ? Tx.t("No followers yet", "Noch keine Follower") : Tx.t("Not following anyone yet", "Folgt noch niemandem"),
            this.failed ? Tx.t("Go back and try again.", "Geh zurück und versuch es noch einmal.") : Tx.t("That can change quickly.", "Das kann sich schnell ändern."),
            270.0F,
            Deeds.PINK
         );
      }

      float y = 6.0F;
      for (int i = 0; i < n; i++) {
         Person p = this.list.get(i);
         if (c.shows(0.0F, y, Canvas.W, Parts.ROW)) {
            String line = p.id == Social.me.id ? Tx.t("That's you", "Das bist du") : Social.friend(p) ? Tx.t("Friend", "Freund") : Tx.t("Vexor player", "Vexor-Spieler");
            if (Parts.row(ui, Ui.id("people", (int)p.id), p, line, Look.sub(), y, 34.0F)) {
               place.open(new ProfilePage(p));
            }

            c.icon(Icon.FORWARD, Canvas.W - 26.0F, y + Parts.ROW * 0.5F, 14.0F, Look.faint());
            Parts.line(c, y);
         }

         y += Parts.ROW;
      }

      ui.endScroll();
      if (ui.header(this.followers ? Tx.t("Followers", "Follower") : Tx.t("Following", "Folgt"), true)) {
         place.back();
      }
   }
}
