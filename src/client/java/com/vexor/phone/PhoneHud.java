package com.vexor.phone;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.vexor.compat.Compat;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Call;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Note;
import com.vexor.phone.ui.Os;
import com.vexor.phone.ui.Spring;
import com.vexor.phone.ui.Tx;
import net.minecraft.client.Minecraft;

/**
 * Kleine Karte oben rechts im Spiel, wenn etwas ankommt und das Handy in der Tasche steckt. Waehrend eines Gespraechs steht dort
 * eine Pille, damit niemand vergisst, dass das Mikrofon offen ist. Sonst kostet beides nichts.
 */
final class PhoneHud {
   private static final float W = 316.0F;
   private static final float H = 72.0F;
   private static final Canvas C = new Canvas("hud");
   private static final Spring POS = new Spring(0.0F);
   private static final Spring TALK = new Spring(0.0F);
   private static Note last;
   private static Call with;
   private static long before;

   private PhoneHud() {
   }

   static void frame(Os os) {
      Minecraft mc = Minecraft.getInstance();
      boolean away = Phone.mode() == Phone.Mode.AWAY && !Compat.hideGui(mc.options);
      Note n = away ? os.banner() : null;
      Call k = Call.now();
      boolean talk = away && k != null && k.state() != Call.State.IN && k.state() != Call.State.OVER;
      long now = System.nanoTime();
      float dt = Math.min(0.1F, (now - before) / 1.0E9F);
      before = now;
      if (n != null) {
         last = n;
      } else if (POS.pos < 0.004F) {
         POS.jump(0.0F);
         last = null;
      }

      if (talk) {
         with = k;
      } else if (TALK.pos < 0.004F) {
         TALK.jump(0.0F);
         with = null;
      }

      if (last == null && with == null) {
         return;
      }

      POS.step(n == null ? 0.0F : 1.0F, 12.0F, dt);
      TALK.step(talk ? 1.0F : 0.0F, 12.0F, dt);
      RenderTarget main = Compat.getMainRenderTarget(mc);
      float scale = Math.max(0.8F, main.height / 1080.0F * 1.06F);
      Canvas c = C;
      c.begin(main.getColorTextureView(), main.width, main.height, scale);
      float wide = main.width / scale;
      if (last != null) {
         float x = wide - (W + 14.0F) * POS.pos + (last.sticky ? (float)Math.sin(now / 1.0E9 * 38.0) * 1.1F * ring(now) : 0.0F);
         card(c, os, last, x, 14.0F);
      }

      if (with != null) {
         call(c, with, wide, 14.0F + (H + 10.0F) * POS.pos);
      }

      c.end(null);
   }

   private static void call(Canvas c, Call k, float wide, float y) {
      String name = Type.fit(Face.BOLD, 13.5F, k.who.name, 120.0F);
      String time = k.status();
      float nw = Type.width(Face.BOLD, 13.5F, name);
      float tw = Type.width(Face.TEXT, 13.0F, time);
      float w = 38.0F + nw + 10.0F + tw + 34.0F;
      float x = wide - (w + 14.0F) * TALK.pos;
      boolean open = !k.muted() && !k.deaf();
      c.shadow(x, y + 4.0F, w, 38.0F, 19.0F, 14.0F, 0x66000000);
      c.rect(x, y, w, 38.0F, 19.0F, 0xF0161923);
      c.stroke(x, y, w, 38.0F, 19.0F, 1.0F, Look.alpha(0xFF5BE584, 0.25F + 0.6F * k.theirs()));
      c.face(k.who.face(), x + 6.0F, y + 6.0F, 26.0F, 8.0F);
      c.bold(13.5F, name, x + 38.0F, y + 23.8F, Look.WHITE);
      c.text(13.0F, time, x + 48.0F + nw, y + 23.6F, 0xFF5BE584);
      c.icon(open ? Icon.MIC : Icon.MIC_OFF, x + w - 19.0F, y + 19.0F, 15.0F, open ? Look.WHITE : Look.RED);
   }

   /** Ein klingelnder Anruf ruettelt im Takt an der Karte. */
   private static float ring(long now) {
      double t = now / 1.0E9 % 2.0;
      return t < 0.9 ? (float)Math.sin(t / 0.9 * Math.PI) : 0.0F;
   }

   private static void card(Canvas c, Os os, Note n, float x, float y) {
      c.shadow(x, y + 7.0F, W, H, 22.0F, 22.0F, 0x80000000);
      c.rect(x, y, W, H, 22.0F, 0xF0161923);
      c.stroke(x, y, W, H, 22.0F, 1.0F, 0x24FFFFFF);
      App app = os.app(n.app);
      Tex face = n.face == null ? null : n.face.get();
      if (face != null) {
         c.face(face, x + 14.0F, y + 16.0F, 40.0F, 12.0F);
         if (app != null) {
            app.icon(c, x + 39.0F, y + 41.0F, 19.0F);
         }
      } else if (app != null) {
         app.icon(c, x + 14.0F, y + 16.0F, 40.0F);
      }

      String key = Phone.keyName(false);
      float kw = Math.max(24.0F, Type.width(Face.BOLD, 12.5F, key) + 14.0F);
      float kx = x + W - 14.0F - kw;
      c.rect(kx, y + 14.0F, kw, 22.0F, 7.0F, 0x2EFFFFFF);
      c.centered(Face.BOLD, 12.5F, key, kx + kw * 0.5F, y + 25.0F, Look.WHITE);
      String hint = n.sticky ? Tx.t("view", "ansehen") : Tx.t("open", "öffnen");
      float hw = Type.width(Face.TEXT, 11.5F, hint);
      c.text(11.5F, hint, Math.min(x + W - 14.0F - hw, kx + kw * 0.5F - hw * 0.5F), y + 52.0F, 0x99FFFFFF);
      float room = W - 68.0F - Math.max(kw, hw) - 24.0F;
      c.bold(15.0F, Type.fit(Face.BOLD, 15.0F, n.title, room), x + 66.0F, y + 31.0F, Look.WHITE);
      c.text(13.5F, Type.fit(Face.TEXT, 13.5F, n.text, room), x + 66.0F, y + 51.0F, 0xD9FFFFFF);
      if (Prefs.quiet) {
         c.icon(Icon.MOON, x + 8.0F, y + 8.0F, 10.0F, 0x99FFFFFF);
      }
   }
}
