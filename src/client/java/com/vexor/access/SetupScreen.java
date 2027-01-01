package com.vexor.access;

import java.text.DateFormat;
import java.util.Date;
import net.vexor.client.config.ModuleConfigStore;
import net.vexor.client.module.ClientModule;
import net.vexor.client.module.ModuleRegistry;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Das Setup: beim ersten Start und jederzeit ueber den VEXOR-Knopf. Entschieden wird auf der Website; hier sieht FREE nur,
 * was FREE enthaelt, und kann bei Bedarf Discord verbinden. Mit VIP+ gibt es drei Schalter und Themes, vorbelegt mit der Auswahl der Website.
 */
public final class SetupScreen extends Stage {
   private boolean fps;
   private boolean visuals;
   private String theme;
   private Boolean shownVip;
   private boolean discord;

   public SetupScreen(Screen parent) {
      super("Vexor Setup", parent);
      Setup s = Setup.get();
      this.fps = s.fps;
      this.visuals = s.visuals;
      this.theme = s.theme;
   }

   private static boolean first() {
      Setup s = Setup.get();
      return Access.vip() ? !s.doneVip : !s.doneFree && !s.doneVip;
   }

   @Override
   boolean closable() {
      return !first();
   }

   @Override
   Themes theme() {
      return Access.vip() ? Themes.of(this.theme) : Themes.ALL.get(0);
   }

   private void finish() {
      Setup s = Setup.get();
      boolean vip = Access.vip();
      boolean newTheme = vip && (!s.theme.equals(this.theme) || !s.doneVip);
      s.fps = this.fps;
      if (vip) {
         s.visuals = this.visuals;
         s.theme = this.theme;
         s.doneVip = true;
      }

      s.doneFree = true;
      s.dirty = true;
      s.save();
      if (newTheme) {
         Themes.of(this.theme).apply();
      }

      Access.changed();
      ModuleConfigStore.getInstance().save();
      this.onClose();
   }

   @Override
   void draw(int accent, int second) {
      boolean vip = Access.vip();
      this.noticeVip(vip);
      if (vip) {
         this.drawVip(accent, second);
      } else {
         if (this.discord) {
            this.drawDiscord(accent, second);
         } else {
            this.drawFree(accent, second);
         }
      }
   }

   /** Gerade bestaetigt? Dann die Auswahl von der Website uebernehmen, wenn es eine gibt. */
   private void noticeVip(boolean vip) {
      if (vip && Boolean.FALSE.equals(this.shownVip)) {
         Setup s = Setup.get();
         if (s.rev > 0L) {
            this.fps = s.fps;
            this.visuals = s.visuals;
            this.theme = s.theme;
         }

         this.discord = false;
      }

      this.shownVip = vip;
   }

   // ------------------------------------------------------------ Discord, nur fuer VIP+

   private void drawDiscord(int accent, int second) {
      float cx = this.w * 0.5F;
      float top = this.h * 0.5F - 310.0F * this.s;
      this.badge(cx, top, "VEXOR VIP+", GOLD, 1.0F);
      this.centred(big(), 46.0F, cx, top + 44.0F * this.s, WHITE, 1.0F, "CONNECT YOUR");
      this.gradient(big(), 58.0F, cx, top + 94.0F * this.s, second, accent, 1.0F, "DISCORD");
      this.centred(body(), 19.0F, cx, top + 170.0F * this.s, GREY, 1.0F, "VEXOR checks if your account has the VIP+ role on our server.");
      this.account(cx, top + 226.0F * this.s, accent, 1.0F);
      float y = top + 366.0F * this.s;
      if (Access.signedIn() && Access.status() == Access.Status.VERIFIED && Access.linkCode().isEmpty()) {
         this.centred(body(), 17.0F, cx, y, GOLD, 1.0F, "This account does not have the VIP+ role yet.");
         if (this.button("get", cx - 170.0F * this.s, y + 34.0F * this.s, 340.0F * this.s, 56.0F * this.s, "GET VIP+ ON DISCORD", 21.0F, 0xFF8B5CF6, 0xFFB98A3C, true, 1.0F)) {
            Access.open("https://discord.gg/VWUdSrxcJd");
         }
      }

      float by = top + 510.0F * this.s;
      if (this.button("back", cx - 110.0F * this.s, by, 220.0F * this.s, 46.0F * this.s, "BACK", 18.0F, accent, accent, false, 1.0F)) {
         Access.cancelLink();
         this.discord = false;
      }
   }

   // ------------------------------------------------------------ VIP+

   private void drawVip(int accent, int second) {
      float cx = this.w * 0.5F;
      float top = this.h * 0.5F - 400.0F * this.s;
      float a = this.intro(0.0F);
      this.badge(cx, top, "VIP+", GOLD, a);
      this.centred(big(), 46.0F, cx, top + 44.0F * this.s, WHITE, a, "CREATE YOUR OWN");
      this.gradient(big(), 58.0F, cx, top + 94.0F * this.s, accent, second, this.intro(0.08F), "VEXOR EXPERIENCE");
      this.centred(body(), 19.0F, cx, top + 170.0F * this.s, GREY, this.intro(0.14F), "Choose the features you want. Your Minecraft. Your rules.");

      float cw = 360.0F * this.s;
      float gap = 24.0F * this.s;
      float x = cx - (cw * 2.0F + gap) * 0.5F;
      float y = top + 220.0F * this.s;
      if (this.card("fps", 0, x, y, cw, "FPS BOOST", "Lighter settings, less background work and calm frames with many players nearby.", this.fps, false, accent, second)) {
         this.fps = !this.fps;
      }

      if (this.card("visuals", 1, x + cw + gap, y, cw, "VISUALS", "Sky, hands, glow, animations, crosshair, HUD styles and every other visual.", this.visuals, true, accent, second)) {
         this.visuals = !this.visuals;
      }

      float ty = y + 316.0F * this.s;
      float ta = this.intro(0.42F);
      this.centred(bold(), 16.0F, cx, ty, GREY, ta, "THEME");
      float tw = 168.0F * this.s;
      float tg = 12.0F * this.s;
      float tx = cx - (tw * Themes.ALL.size() + tg * (Themes.ALL.size() - 1)) * 0.5F;
      for (Themes t : Themes.ALL) {
         this.swatch(t, tx, ty + 28.0F * this.s, tw, 52.0F * this.s, ta);
         tx += tw + tg;
      }

      float by = ty + 108.0F * this.s;
      if (this.button("finish", cx - 190.0F * this.s, by, 380.0F * this.s, 62.0F * this.s, first() ? "FINISH SETUP" : "SAVE", 26.0F, accent, second, true, this.intro(0.5F))) {
         this.finish();
      }

      this.account(cx, by + 86.0F * this.s, accent, this.intro(0.55F));
   }

   private void swatch(Themes t, float x, float y, float width, float height, float a) {
      String id = "theme-" + t.id();
      if (a > 0.6F && this.hit(id, x, y, width, height)) {
         this.theme = t.id();
      }

      boolean on = t.id().equals(this.theme);
      float k = this.ease(id + "#on", on ? 1.0F : 0.0F, 12.0F);
      float hv = this.hover(id);
      float r = 12.0F * this.s;
      this.dl.addRectFilled(x, y, x + width, y + height, col(t.panel(), 0.95F * a), r);
      this.dl.addRect(x, y, x + width, y + height, col(on ? t.accent() : WHITE, (0.12F + 0.25F * hv + 0.6F * k) * a), r, 0, (1.0F + k) * this.s);
      float cy = y + height * 0.5F;
      this.dl.addCircleFilled(x + 24.0F * this.s, cy, 10.0F * this.s, col(t.accent(), a), 24);
      this.dl.addCircleFilled(x + 36.0F * this.s, cy, 7.0F * this.s, col(t.second(), a), 24);
      this.text(body(), 15.0F, x + 54.0F * this.s, cy - 8.0F * this.s, on ? WHITE : GREY, a, t.name());
      this.ring(id, x, y, width, height, r, a);
   }

   private boolean card(String id, int index, float x, float y, float width, String title, String text, boolean on, boolean premium, int accent, int second) {
      float a = this.intro(0.2F + index * 0.07F);
      float height = 290.0F * this.s;
      y += (1.0F - a) * 26.0F * this.s;
      boolean hit = a > 0.6F && this.hit(id, x, y, width, height);
      float k = this.ease(id + "#card", on ? 1.0F : 0.0F, 10.0F);
      float hv = this.hover(id);
      y -= hv * 4.0F * this.s;
      float r = 20.0F * this.s;
      for (int i = 3; i >= 1 && k > 0.02F; i--) {
         float g = i * 5.0F * this.s;
         this.dl.addRectFilled(x - g, y - g, x + width + g, y + height + g, col(accent, 0.035F * k * a), r + g);
      }

      this.dl.addRectFilled(x, y, x + width, y + height, col(CARD, 0.94F * a), r);
      this.dl.addRect(x, y, x + width, y + height, col(k > 0.5F ? accent : WHITE, (0.10F + 0.10F * hv + 0.55F * k) * a), r, 0, (1.0F + k) * this.s);
      float p = 26.0F * this.s;
      this.icon(index, x + p + 26.0F * this.s, y + p + 26.0F * this.s, on, accent, second, k, a);
      if (premium) {
         float bw = 58.0F * this.s;
         this.dl.addRectFilled(x + width - p - bw, y + p, x + width - p, y + p + 26.0F * this.s, col(GOLD, 0.13F * a), 13.0F * this.s);
         this.dl.addRect(x + width - p - bw, y + p, x + width - p, y + p + 26.0F * this.s, col(GOLD, 0.55F * a), 13.0F * this.s, 0, Math.max(1.0F, this.s));
         this.centred(bold(), 16.0F, x + width - p - bw * 0.5F, y + p + 5.0F * this.s, GOLD, a, "VIP+");
      }

      this.text(bold(), 27.0F, x + p, y + 98.0F * this.s, WHITE, a, title);
      this.wrapped(body(), 16.0F, x + p, y + 136.0F * this.s, width - p * 2.0F, GREY, a, text);
      float by = y + height - p - 30.0F * this.s;
      this.toggle(id, x + p, by, on, accent, second, a);
      this.text(bold(), 18.0F, x + p + 74.0F * this.s, by + 6.0F * this.s, on ? GREEN : GREY, a, on ? "ACTIVE" : "OFF");
      this.ring(id, x, y, width, height, r, a);
      return hit;
   }

   /** 0 = Tacho, 1 = Auge, 2 = Raster. */
   private void icon(int kind, float x, float y, boolean on, int accent, int second, float k, float a) {
      float r = 26.0F * this.s;
      this.dl.addRectFilled(x - r, y - r, x + r, y + r, col(net.vexor.client.gui.mainmenu.MenuFrame.mix(0xFF232A40, accent, 0.85F * k), a), 14.0F * this.s);
      int ink = col(WHITE, a);
      float t = 2.6F * this.s;
      float q = 13.0F * this.s;
      if (kind == 0) {
         for (int i = 0; i < 14; i++) {
            double b0 = Math.PI * (0.85 + i * 0.0929);
            double b1 = Math.PI * (0.85 + (i + 1) * 0.0929);
            this.dl.addLine(x + (float)Math.cos(b0) * q, y + 3.0F * this.s + (float)Math.sin(b0) * q, x + (float)Math.cos(b1) * q, y + 3.0F * this.s + (float)Math.sin(b1) * q, ink, t);
         }

         double n = Math.PI * (1.15 + 0.55 * k + (on ? 0.03 * Math.sin(this.time * 9.0F) : 0.0));
         this.dl.addLine(x, y + 3.0F * this.s, x + (float)Math.cos(n) * q * 0.75F, y + 3.0F * this.s + (float)Math.sin(n) * q * 0.75F, ink, t);
      } else if (kind == 1) {
         for (int i = 0; i < 12; i++) {
            float u0 = -1.0F + i / 6.0F;
            float u1 = -1.0F + (i + 1) / 6.0F;
            float v0 = (1.0F - u0 * u0) * 9.0F * this.s;
            float v1 = (1.0F - u1 * u1) * 9.0F * this.s;
            this.dl.addLine(x + u0 * 15.0F * this.s, y - v0, x + u1 * 15.0F * this.s, y - v1, ink, t);
            this.dl.addLine(x + u0 * 15.0F * this.s, y + v0, x + u1 * 15.0F * this.s, y + v1, ink, t);
         }

         this.dl.addCircleFilled(x, y, 4.6F * this.s, ink, 16);
      } else {
         for (int i = 0; i < 4; i++) {
            float gx = x + (i % 2 == 0 ? -12.0F : 2.0F) * this.s;
            float gy = y + (i < 2 ? -12.0F : 2.0F) * this.s;
            this.dl.addRectFilled(gx, gy, gx + 10.0F * this.s, gy + 10.0F * this.s, ink, 3.0F * this.s);
         }
      }
   }

   private void badge(float cx, float y, String text, int color, float a) {
      float bw = this.width(bold(), 18.0F, text) + 34.0F * this.s;
      float bh = 30.0F * this.s;
      this.dl.addRectFilled(cx - bw * 0.5F, y, cx + bw * 0.5F, y + bh, col(color, 0.13F * a), bh * 0.5F);
      this.dl.addRect(cx - bw * 0.5F, y, cx + bw * 0.5F, y + bh, col(color, 0.6F * a), bh * 0.5F, 0, Math.max(1.0F, this.s));
      this.centred(bold(), 18.0F, cx, y + 6.0F * this.s, color, a, text);
   }

   // ------------------------------------------------------------ FREE

   private static final String[] INCLUDED = {
      "HUD & Hotkeys", "Waypoints", "Auto Reconnect", "Name Protect", "Low Health Warning", "Chat Shortcuts"
   };

   private void drawFree(int accent, int second) {
      float cx = this.w * 0.5F;
      float top = this.h * 0.5F - 390.0F * this.s;
      float a = this.intro(0.0F);
      this.badge(cx, top, "FREE", second, a);
      this.centred(big(), 46.0F, cx, top + 44.0F * this.s, WHITE, a, "YOUR CLIENT.");
      this.gradient(big(), 58.0F, cx, top + 94.0F * this.s, second, accent, this.intro(0.08F), "YOUR RULES.");
      this.centred(body(), 19.0F, cx, top + 170.0F * this.s, GREY, this.intro(0.14F), "Everything on this page is part of VEXOR FREE.");

      float cw = 360.0F * this.s;
      float gap = 24.0F * this.s;
      float y = top + 220.0F * this.s;
      float x = cx - (cw * 2.6F + gap) * 0.5F;
      if (this.card("fps", 0, x, y, cw, "FPS BOOST", "Lighter settings, less background work and calm frames with many players nearby.", this.fps, false, accent, second)) {
         this.fps = !this.fps;
      }

      float bx = x + cw + gap;
      float bw = cw * 1.6F;
      float b = this.intro(0.27F);
      float bh = 290.0F * this.s;
      float r = 20.0F * this.s;
      float p = 26.0F * this.s;
      this.dl.addRectFilled(bx, y, bx + bw, y + bh, col(CARD, 0.94F * b), r);
      this.dl.addRect(bx, y, bx + bw, y + bh, col(WHITE, 0.10F * b), r, 0, Math.max(1.0F, this.s));
      this.icon(2, bx + p + 26.0F * this.s, y + p + 26.0F * this.s, true, accent, second, 1.0F, b);
      this.text(bold(), 27.0F, bx + 98.0F * this.s, y + p + 2.0F * this.s, WHITE, b, "STANDARD FEATURES");
      this.text(body(), 16.0F, bx + 98.0F * this.s, y + p + 34.0F * this.s, GREY, b, "Always included. Turn each one on in the Vexor menu.");
      for (int i = 0; i < INCLUDED.length; i++) {
         float ix = bx + p + i % 2 * (bw * 0.48F);
         float iy = y + (110.0F + i / 2 * 32.0F) * this.s;
         this.dl.addCircleFilled(ix + 5.0F * this.s, iy + 10.0F * this.s, 4.0F * this.s, col(i % 2 == 0 ? second : accent, b), 12);
         this.text(body(), 17.0F, ix + 20.0F * this.s, iy, WHITE, 0.9F * b, INCLUDED[i]);
      }

      this.text(body(), 15.0F, bx + p, y + bh - 42.0F * this.s, GREY, b, "Open the Vexor menu in game with RIGHT SHIFT.");

      float by = y + 330.0F * this.s;
      if (this.button("finish", cx - 190.0F * this.s, by, 380.0F * this.s, 62.0F * this.s, first() ? "FINISH SETUP" : "SAVE", 26.0F, second, accent, true, this.intro(0.4F))) {
         this.finish();
      }

      if (this.button("plans", cx - 130.0F * this.s, by + 84.0F * this.s, 260.0F * this.s, 44.0F * this.s, "I HAVE VIP+", 18.0F, accent, accent, false, this.intro(0.46F))) {
         this.discord = true;
      }
   }

   // ------------------------------------------------------------ Konto

   private void account(float cx, float y, int accent, float a) {
      float bh = 44.0F * this.s;
      if (!Access.linkCode().isEmpty()) {
         this.centred(body(), 16.0F, cx, y, GREY, a, "Finish the sign-in in your browser. It has to show the same code:");
         this.centred(bold(), 32.0F, cx, y + 24.0F * this.s, WHITE, a, Access.linkCode());
         if (this.button("again", cx - 210.0F * this.s, y + 68.0F * this.s, 200.0F * this.s, bh, "OPEN BROWSER", 18.0F, accent, accent, false, a)) {
            Access.connect();
         }

         if (this.button("cancel", cx + 10.0F * this.s, y + 68.0F * this.s, 200.0F * this.s, bh, "CANCEL", 18.0F, accent, accent, false, a)) {
            Access.cancelLink();
         }

         return;
      }

      if (Access.signedIn()) {
         String who = Access.username().isEmpty() ? "Discord connected" : "Connected as " + Access.username();
         String state = switch (Access.status()) {
            case VERIFIED -> (Access.vip() ? "VIP+" : "FREE") + "  ·  checked " + DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(Access.verifiedAt()));
            case OFFLINE -> "server not reachable, trying again";
            default -> "checking";
         };
         this.centred(body(), 16.0F, cx, y, GREY, a, who + "  ·  " + state);
         if (this.button("check", cx - 210.0F * this.s, y + 30.0F * this.s, 200.0F * this.s, bh, Access.checking() ? "CHECKING..." : "CHECK AGAIN", 18.0F, accent, accent, false, a)) {
            Access.checkNow();
         }

         if (this.button("logout", cx + 10.0F * this.s, y + 30.0F * this.s, 200.0F * this.s, bh, "DISCONNECT", 18.0F, accent, accent, false, a)) {
            Access.disconnect();
         }

         if (Access.status() == Access.Status.VERIFIED && !Access.vip() && !Access.member()) {
            this.centred(body(), 15.0F, cx, y + 86.0F * this.s, GREY, a, "This Discord account is not on the Vexor server.");
         }
      } else {
         this.centred(body(), 16.0F, cx, y, GREY, a, "Your browser opens. Sign in with the account that has the role.");
         if (this.button("connect", cx - 160.0F * this.s, y + 32.0F * this.s, 320.0F * this.s, 54.0F * this.s, Access.linking() ? "ONE MOMENT..." : "CONNECT DISCORD", 21.0F, 0xFF5865F2, accent, true, a)) {
            Access.connect();
         }
      }

      String note = Access.message();
      if (!note.isEmpty()) {
         this.centred(body(), 15.0F, cx, y + 104.0F * this.s, GOLD, a, note);
      }
   }

   // ------------------------------------------------------------ Ersatz ohne Vexor-Oberflaeche

   @Override
   void plain() {
      boolean vip = Access.vip();
      int x = this.width / 2 - 110;
      int y = Math.max(20, this.height / 2 - 80);
      this.addRenderableWidget(this.option("FPS Boost", x, y, () -> this.fps, () -> this.fps = !this.fps));
      if (vip) {
         this.addRenderableWidget(this.option("Visuals", x, y + 24, () -> this.visuals, () -> this.visuals = !this.visuals));
      }

      this.addRenderableWidget(Button.builder(Component.literal(Access.signedIn() ? "Check VIP+ again" : "I have VIP+: connect Discord"), b -> {
         if (Access.signedIn()) {
            Access.checkNow();
         } else {
            Access.connect();
         }
      }).bounds(x, y + 84, 220, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Finish setup"), b -> this.finish()).bounds(x, y + 112, 220, 20).build());
   }

   private Button option(String name, int x, int y, java.util.function.BooleanSupplier value, Runnable flip) {
      return Button.builder(Component.literal(name + ": " + (value.getAsBoolean() ? "ON" : "OFF")), b -> {
         flip.run();
         b.setMessage(Component.literal(name + ": " + (value.getAsBoolean() ? "ON" : "OFF")));
      }).bounds(x, y, 220, 20).build();
   }

   @Override
   public void tick() {
      if (!com.vexor.vk.VkImGui.usable() && this.shownVip != null && this.shownVip != Access.vip()) {
         this.rebuildWidgets();
      }

      this.noticeVip(Access.vip());
   }
}
