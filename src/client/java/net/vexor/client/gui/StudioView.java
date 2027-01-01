package net.vexor.client.gui;

import com.vexor.access.Access;
import com.vexor.access.Gate;
import com.vexor.access.Groups;
import com.vexor.access.Setup;
import com.vexor.access.Themes;
import com.vexor.compat.Cols;
import com.vexor.compat.Ig;
import imgui.ImDrawList;
import imgui.ImFont;
import imgui.ImGui;
import imgui.type.ImString;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.vexor.client.config.ModuleConfigStore;
import net.vexor.client.gui.mainmenu.MenuFrame;
import net.vexor.client.imgui.ImGuiManager;
import net.vexor.client.module.ClientModule;
import net.vexor.client.module.ModuleRegistry;
import net.vexor.client.module.setting.Setting;
import net.minecraft.client.Minecraft;

/**
 * Das Mod-Menue: ein Fenster mit Seitenleiste, Startseite und grossen Karten. Einstellungen oeffnen sich rechts daneben.
 */
final class StudioView {
   private static final int WHITE = 0xFFF4F5FA;
   private static final int GREY = 0xFF9296A5;
   private static final int GREEN = 0xFF4ADE80;
   private static final int GOLD = 0xFFE3C27A;
   private static final int WINDOW_FLAGS = 8511;

   enum Page {
      HOME("Home", "Everything important in one place."),
      PERFORMANCE("Performance", "More frames, less work for your PC."),
      VISUALS("Visuals", "Make Minecraft look the way you like it."),
      TOOLS("Tools", "Small helpers for every day."),
      HUD("HUD Editor", ""),
      FRIENDS("Friends", ""),
      THEMES("Themes", "One click changes the colours of every Vexor menu."),
      CONFIG("Configs", "");

      final String label;
      final String text;

      Page(String label, String text) {
         this.label = label;
         this.text = text;
      }
   }

   private final ClickGuiRenderer gui;
   private final ImString search = new ImString(64);
   private Page page = Page.HOME;
   private boolean onlyActive;
   private boolean fresh;
   private long changedAt = System.nanoTime();
   private float railY = -1.0F;
   private float detail;
   private ClientModule shown;
   private float fps;
   private ImDrawList dl;
   private float k;
   private float a;
   private int accent;
   private int second;
   private int panel;

   StudioView(ClickGuiRenderer gui) {
      this.gui = gui;
   }

   /** Gilt dieses Menue gerade? */
   static boolean active() {
      return true;
   }

   private static List<Page> pages() {
      List<Page> list = new ArrayList<>(List.of(Page.values()));
      if (!Access.vip()) {
         list.remove(Page.THEMES);
         list.remove(Page.VISUALS);
      } else if (!Setup.get().visuals) {
         list.remove(Page.VISUALS);
      }

      if (!Setup.get().fps) {
         list.remove(Page.PERFORMANCE);
      }

      return list;
   }

   private void open(Page next) {
      if (next != this.page) {
         this.gui.closeSettings();
         this.page = next;
         this.fresh = next == Page.PERFORMANCE;
         this.search.set("");
         this.changedAt = System.nanoTime();
         this.gui.studioPage(next == Page.CONFIG);
      }
   }

   void render(float dt, float open) {
      Themes theme = Themes.current();
      this.accent = theme.accent();
      this.second = theme.second();
      this.panel = theme.card();
      if (!pages().contains(this.page)) {
         this.open(Page.HOME);
      }

      float sw = ImGui.getIO().getDisplaySizeX();
      float sh = ImGui.getIO().getDisplaySizeY();
      this.k = Math.min(Math.max(VexorWidgets.s(1.0F), Math.min(sw / 1400.0F, sh / 880.0F)), Math.min(sw / 1240.0F, sh / 780.0F));
      this.a = open;
      this.fps += (Minecraft.getInstance().getFps() - this.fps) * Math.min(1.0F, dt * 6.0F);
      float view = ClickGuiRenderer.easeOut(ClickGuiRenderer.elapsed(this.changedAt, 240.0F));
      if (this.page == Page.HUD) {
         this.gui.renderHudStudio(dt, open * view, view);
         this.backBar(sw, sh);
         return;
      }

      float w = 1180.0F * this.k;
      float h = 720.0F * this.k;
      float x = (sw - w) * 0.5F;
      float y = (sh - h) * 0.5F + (1.0F - open) * 18.0F * this.k;
      float rail = 226.0F * this.k;
      float r = 22.0F * this.k;
      ImGui.setNextWindowPos(x, y, 1);
      ImGui.setNextWindowSize(w, h, 1);
      Ig.pushStyleVar(0, Math.max(0.01F, open));
      Ig.pushStyleVar(2, 0.0F, 0.0F);
      Ig.pushStyleVar(14, 0.0F, 0.0F);
      Ig.pushStyleVar(3, r);
      Ig.pushStyleColor(2, 0);
      if (Ig.begin("##studio", WINDOW_FLAGS)) {
         this.dl = ImGui.getWindowDrawList();
         ClickGuiRenderer.drawShadow(x, y, w, h, r, 7);
         this.dl.addRectFilled(x, y, x + w, y + h, this.col(this.panel, 0.97F), r);
         this.dl.addRectFilled(x, y, x + rail, y + h, this.col(theme.panel(), 0.9F), r, 0x50);
         this.dl.addLine(x + rail, y, x + rail, y + h, this.col(WHITE, 0.07F), 1.0F);
         this.dl.addRect(x, y, x + w, y + h, this.col(WHITE, 0.10F), r, 0, 1.0F);
         this.rail(x, y, rail, h, dt);
         float cx = x + rail + 30.0F * this.k;
         float cw = w - rail - 60.0F * this.k;
         this.a = open * view;
         if (this.page == Page.FRIENDS || this.page == Page.CONFIG) {
            float cardW = Math.min(cw, 640.0F * this.k);
            this.gui.studioRect = new float[]{x + rail + (w - rail - cardW) * 0.5F, y + 18.0F * this.k, cardW, h - 36.0F * this.k};
         } else {
            this.head(cx, y + 28.0F * this.k, cw);
            float top = y + 112.0F * this.k + (1.0F - view) * 12.0F * this.k;
            float room = y + h - 20.0F * this.k - top;
            if (!this.query().isEmpty()) {
               this.grid(this.found(), cx, top, cw, room, dt);
            } else {
               switch (this.page) {
                  case HOME -> this.home(cx, top, cw);
                  case THEMES -> this.themes(cx, top, cw);
                  case PERFORMANCE -> this.performance(cx, top, cw, room, dt);
                  case VISUALS -> this.grid(of(Groups.VISUALS), cx, top, cw, room, dt);
                  default -> this.grid(of(Groups.STANDARD, Groups.CORE), cx, top, cw, room, dt);
               }
            }
         }
      }

      Ig.end();
      Ig.popStyleColor();
      Ig.popStyleVar(4);
      if (this.gui.studioRect != null) {
         try {
            if (this.page == Page.CONFIG) {
               this.gui.renderConfigCard(dt, open * view, 1.0F);
            } else {
               this.gui.renderFriendsCard(dt, open * view, 1.0F);
            }
         } finally {
            this.gui.studioRect = null;
         }
      }
   }

   // ------------------------------------------------------------ Rahmen

   private void rail(float x, float y, float w, float h, float dt) {
      float p = 18.0F * this.k;
      this.emblem(x + p + 20.0F * this.k, y + 46.0F * this.k, 19.0F * this.k);
      this.text(this.bold(), 25.0F, x + p + 50.0F * this.k, y + 27.0F * this.k, WHITE, 1.0F, "VEXOR");
      boolean vip = Access.vip();
      this.text(this.body(), 13.0F, x + p + 51.0F * this.k, y + 52.0F * this.k, vip ? GOLD : GREY, 1.0F, vip ? "VIP+ edition" : "Free edition");
      float iy = y + 98.0F * this.k;
      float ih = 42.0F * this.k;
      float target = iy;
      List<Page> pages = pages();
      for (int i = 0; i < pages.size(); i++) {
         if (pages.get(i) == this.page) {
            target = iy + i * (ih + 5.0F * this.k);
         }
      }

      this.railY = this.railY < 0.0F ? target - y : ClickGuiRenderer.smooth(this.railY, target - y, dt, 16.0F);
      float sy = y + this.railY;
      this.dl.addRectFilled(x + p, sy, x + w - p, sy + ih, this.col(this.accent, 0.20F), 12.0F * this.k);
      this.dl.addRectFilled(x + p, sy + 11.0F * this.k, x + p + 3.0F * this.k, sy + ih - 11.0F * this.k, this.col(this.accent, 1.0F), 2.0F * this.k);
      for (Page item : pages) {
         boolean hit = this.hit("nav" + item.name(), x + p, iy, w - p * 2.0F, ih);
         float hover = this.hover("nav" + item.name());
         boolean on = item == this.page;
         int ink = on ? WHITE : MenuFrame.mix(GREY, WHITE, hover);
         this.icon(item, x + p + 25.0F * this.k, iy + ih * 0.5F, on ? this.accent : ink);
         this.text(this.body(), 17.0F, x + p + 48.0F * this.k, iy + ih * 0.5F - 9.0F * this.k, ink, 1.0F, item.label);
         if (hit) {
            this.open(item);
         }

         iy += ih + 5.0F * this.k;
      }

      float by = y + h - 66.0F * this.k;
      String who = Access.signedIn() && !Access.username().isEmpty() ? Access.username() : "Account";
      if (this.hit("setup", x + p, by, w - p * 2.0F, 48.0F * this.k)) {
         Gate.openSetup();
      }

      float hv = this.hover("setup");
      this.dl.addRectFilled(x + p, by, x + w - p, by + 48.0F * this.k, this.col(WHITE, 0.05F + 0.05F * hv), 13.0F * this.k);
      boolean checked = Access.status() == Access.Status.VERIFIED;
      this.dl.addCircleFilled(x + p + 21.0F * this.k, by + 24.0F * this.k, 5.0F * this.k, this.col(checked ? GREEN : GREY, 1.0F), 16);
      this.text(this.body(), 15.0F, x + p + 38.0F * this.k, by + 7.0F * this.k, WHITE, 1.0F, this.fit(who, 15.0F, w - p * 2.0F - 50.0F * this.k));
      this.text(this.body(), 13.0F, x + p + 38.0F * this.k, by + 26.0F * this.k, GREY, 1.0F, "Open setup");
   }

   private void head(float x, float y, float w) {
      String q = this.query();
      this.text(this.bold(), 34.0F, x, y, WHITE, 1.0F, q.isEmpty() ? this.page == Page.HOME ? this.greeting() : this.page.label : "Search");
      this.text(this.body(), 16.0F, x, y + 42.0F * this.k, GREY, 1.0F, q.isEmpty() ? this.page.text : this.found().size() + " found");
      float bw = 250.0F * this.k;
      ImGui.setCursorScreenPos(x + w - bw, y + 6.0F * this.k);
      Ig.pushStyleVar(11, 14.0F * this.k, 9.0F * this.k);
      ImGui.setNextItemWidth(bw);
      Cols.searchBox("##studio_search", "Search features...", this.search);
      Ig.popStyleVar();
      if (q.isEmpty() && (this.page == Page.VISUALS || this.page == Page.TOOLS)) {
         float cw = 116.0F * this.k;
         float cx = x + w - bw - 12.0F * this.k - cw;
         if (this.hit("active", cx, y + 6.0F * this.k, cw, 36.0F * this.k)) {
            this.onlyActive = !this.onlyActive;
         }

         float on = VexorWidgets.animate(ImGui.getID("active#on"), this.onlyActive, 14.0F);
         this.dl.addRectFilled(cx, y + 6.0F * this.k, cx + cw, y + 42.0F * this.k, this.col(MenuFrame.mix(0xFF252B3E, this.accent, on), 0.9F), 18.0F * this.k);
         this.centred(this.body(), 15.0F, cx + cw * 0.5F, y + 15.0F * this.k, WHITE, "Only active");
      }
   }

   /** Der HUD-Editor braucht das ganze Bild; nur ein kleiner Knopf fuehrt zurueck. */
   private void backBar(float sw, float sh) {
      float w = 230.0F * this.k;
      float h = 46.0F * this.k;
      float x = (sw - w) * 0.5F;
      float y = sh - h - 26.0F * this.k;
      ImGui.setNextWindowPos(x, y, 1);
      ImGui.setNextWindowSize(w, h, 1);
      Ig.pushStyleVar(2, 0.0F, 0.0F);
      Ig.pushStyleVar(3, h * 0.5F);
      Ig.pushStyleColor(2, 0);
      if (Ig.begin("##studio_back", 319)) {
         this.dl = ImGui.getWindowDrawList();
         boolean hit = this.hit("back", x, y, w, h);
         float hv = this.hover("back");
         this.dl.addRectFilled(x, y, x + w, y + h, this.col(MenuFrame.mix(this.accent, WHITE, 0.12F * hv), 1.0F), h * 0.5F);
         VexorWidgets.chevronLeft(this.dl, x + 28.0F * this.k, y + h * 0.5F, 5.0F * this.k, -1);
         this.text(this.body(), 17.0F, x + 48.0F * this.k, y + h * 0.5F - 9.0F * this.k, 0xFFFFFFFF, 1.0F, "Back to the Vexor menu");
         if (hit) {
            this.open(Page.HOME);
         }
      }

      Ig.end();
      Ig.popStyleColor();
      Ig.popStyleVar(2);
   }

   // ------------------------------------------------------------ Startseite

   private String greeting() {
      int hour = java.time.LocalTime.now().getHour();
      return (hour < 5 ? "Good night, " : hour < 12 ? "Good morning, " : hour < 18 ? "Good afternoon, " : "Good evening, ") + com.vexor.vip.VipState.sessionName();
   }

   private void home(float x, float y, float w) {
      float gap = 16.0F * this.k;
      float tw = (w - gap * 2.0F) / 3.0F;
      float th = 112.0F * this.k;
      int on = 0;
      int all = 0;
      for (ClientModule m : ModuleRegistry.all()) {
         if (Access.allows(m) && !m.isAction()) {
            all++;
            on += m.isEnabled() ? 1 : 0;
         }
      }

      this.stats(x, y, tw, th, gap, on + " / " + all);
      y += th + gap;
      Setup s = Setup.get();
      boolean vip = Access.vip();
      float bw = vip ? (w - gap) * 0.5F : w;
      float bh = 94.0F * this.k;
      this.turbo(x, y, w, bh);
      y += bh + gap;
      if (this.big("boost", x, y, bw, bh, "FPS BOOST", "Lighter settings and less background work.", s.fps)) {
         s.fps = !s.fps;
         this.saved(s);
      }

      if (vip && this.big("look", x + bw + gap, y, bw, bh, "VISUALS", "Every visual feature of VIP+ at once.", s.visuals)) {
         s.visuals = !s.visuals;
         this.saved(s);
      }

      y += bh + 20.0F * this.k;
      this.text(this.bold(), 20.0F, x, y, WHITE, 1.0F, "Quick access");
      y += 34.0F * this.k;
      String[] ids = vip && s.visuals ? new String[]{"custom-crosshair", "3d-hand", "motion-blur", "fullbright", "color-grading", "hud"}
         : new String[]{"hud", "hotkeys", "waypoints", "low-health-warning", "auto-reconnect", "name-protect"};
      float qh = 84.0F * this.k;
      int i = 0;
      for (String id : ids) {
         ClientModule m = byId(id);
         if (m != null && Access.allows(m)) {
            this.quick(m, x + i % 3 * (tw + gap), y + i / 3 * (qh + 12.0F * this.k), tw, qh);
            i++;
         }
      }
   }

   private void turbo(float x, float y, float w, float h) {
      ClientModule m = byId("boost-mode");
      if (m != null) {
         String key = m.keybind() == -1 ? "" : " Key: " + ClickGuiRenderer.keyName(m.keybind()) + ".";
         if (this.big("turbo", x, y, w, h, "BOOST MODE", Access.allows(m) ? "Maximum FPS with one click. Pauses heavy effects and shaders." + key : "Turn on FPS BOOST first.", com.vexor.access.BoostMode.active())) {
            com.vexor.access.BoostMode.press();
         }
      }
   }

   private void stats(float x, float y, float tw, float th, float gap, String active) {
      this.tile(x, y, tw, th, "FPS", Integer.toString(Math.round(this.fps)), "right now", this.accent);
      this.tile(x + tw + gap, y, tw, th, "FRAME TIME", this.fps < 1.0F ? "-" : String.format(Locale.ROOT, "%.1f ms", 1000.0F / this.fps), "per picture", this.second);
      this.tile(x + (tw + gap) * 2.0F, y, tw, th, "ACTIVE FEATURES", active, "in your client", this.accent);
   }

   /** Oben FPS und Schalter, darunter die Karten; die Einstellungen von Performance sind gleich offen. */
   private void performance(float x, float y, float w, float h, float dt) {
      float gap = 16.0F * this.k;
      float bh = 112.0F * this.k;
      float tw = (w - gap * 2.0F) / 3.0F;
      this.tile(x, y, tw, bh, "FPS", Integer.toString(Math.round(this.fps)), "right now", this.accent);
      if (this.big("boost", x + tw + gap, y, tw * 2.0F + gap, bh, "FPS BOOST", "Lighter settings and less background work.", Setup.get().fps)) {
         Setup.get().fps = !Setup.get().fps;
         this.saved(Setup.get());
         return;
      }

      if (this.fresh) {
         this.fresh = false;
         ClientModule m = byId("boost-mode");
         if (m != null) {
            this.gui.openSettings(m);
         }
      }

      this.grid(of(Groups.FPS), x, y + bh + gap, w, h - bh - gap, dt);
   }

   private void saved(Setup s) {
      s.markChanged();
      ModuleConfigStore.getInstance().save();
   }

   private void tile(float x, float y, float w, float h, String title, String value, String text, int color) {
      this.dl.addRectFilled(x, y, x + w, y + h, this.col(WHITE, 0.04F), 16.0F * this.k);
      this.dl.addRect(x, y, x + w, y + h, this.col(WHITE, 0.06F), 16.0F * this.k, 0, 1.0F);
      this.dl.addRectFilled(x + 20.0F * this.k, y + h - 3.0F * this.k, x + 76.0F * this.k, y + h, this.col(color, 1.0F), 2.0F * this.k);
      this.text(this.body(), 13.0F, x + 20.0F * this.k, y + 16.0F * this.k, GREY, 1.0F, title);
      this.text(this.bold(), 36.0F, x + 20.0F * this.k, y + 36.0F * this.k, WHITE, 1.0F, value);
      this.text(this.body(), 13.0F, x + 20.0F * this.k, y + 80.0F * this.k, GREY, 0.8F, text);
   }

   private boolean big(String id, float x, float y, float w, float h, String title, String text, boolean on) {
      boolean hit = this.hit(id, x, y, w, h);
      float hv = this.hover(id);
      float t = VexorWidgets.animate(ImGui.getID(id + "#on"), on, 10.0F);
      float r = 18.0F * this.k;
      this.dl.addRectFilled(x, y, x + w, y + h, this.col(MenuFrame.mix(0xFF1A2033, this.accent, 0.10F + 0.55F * t), 0.95F), r);
      this.dl.addRectFilled(x + w - r, y, x + w, y + h, this.col(this.second, 0.32F * t), r, 0xA0);
      this.dl.addRectFilledMultiColor(x + r, y, x + w - r, y + h, this.col(this.second, 0.0F), this.col(this.second, 0.32F * t), this.col(this.second, 0.32F * t), this.col(this.second, 0.0F));
      this.dl.addRect(x, y, x + w, y + h, this.col(WHITE, 0.10F + 0.14F * hv), r, 0, 1.0F);
      this.text(this.bold(), 26.0F, x + 24.0F * this.k, y + 28.0F * this.k, WHITE, 1.0F, title);
      this.text(this.body(), 15.0F, x + 24.0F * this.k, y + 64.0F * this.k, 0xFFD5D8E4, 0.9F, this.fit(text, 15.0F, w - 130.0F * this.k));
      this.toggle(x + w - 82.0F * this.k, y + h * 0.5F - 15.0F * this.k, 58.0F * this.k, 30.0F * this.k, t);
      return hit;
   }

   private void quick(ClientModule m, float x, float y, float w, float h) {
      if (this.hit("q" + m.id(), x, y, w, h)) {
         m.toggle();
      }

      float hv = this.hover("q" + m.id());
      float t = VexorWidgets.animate(ImGui.getID("q" + m.id() + "#on"), m.isEnabled(), 12.0F);
      this.dl.addRectFilled(x, y, x + w, y + h, this.col(WHITE, 0.035F + 0.03F * hv), 14.0F * this.k);
      this.dl.addRect(x, y, x + w, y + h, this.col(MenuFrame.mix(WHITE, this.accent, t), 0.07F + 0.45F * t), 14.0F * this.k, 0, 1.0F);
      this.monogram(m, x + 16.0F * this.k, y + h * 0.5F - 19.0F * this.k, 38.0F * this.k, t);
      this.text(this.body(), 16.0F, x + 66.0F * this.k, y + 17.0F * this.k, WHITE, 1.0F, this.fit(m.name(), 16.0F, w - 78.0F * this.k));
      this.text(this.body(), 13.0F, x + 66.0F * this.k, y + 39.0F * this.k, m.isEnabled() ? GREEN : GREY, 1.0F, m.isEnabled() ? "Active" : "Off");
   }

   private void themes(float x, float y, float w) {
      float gap = 18.0F * this.k;
      float tw = (w - gap * 2.0F) / 3.0F;
      float th = 220.0F * this.k;
      Setup s = Setup.get();
      int i = 0;
      for (Themes t : Themes.ALL) {
         float tx = x + i % 3 * (tw + gap);
         float ty = y + i / 3 * (th + gap);
         boolean on = t.id().equals(s.theme);
         if (this.hit("t" + t.id(), tx, ty, tw, th) && !on) {
            s.theme = t.id();
            t.apply();
            this.saved(s);
         }

         float hv = this.hover("t" + t.id());
         float r = 18.0F * this.k;
         this.dl.addRectFilled(tx, ty, tx + tw, ty + th, this.col(t.panel(), 1.0F), r);
         this.dl.addRectFilled(tx + 18.0F * this.k, ty + 20.0F * this.k, tx + 58.0F * this.k, ty + 128.0F * this.k, this.col(t.card(), 1.0F), 9.0F * this.k);
         for (int b = 0; b < 3; b++) {
            float by = ty + (20.0F + b * 38.0F) * this.k;
            this.dl.addRectFilled(tx + 68.0F * this.k, by, tx + tw - 18.0F * this.k, by + 30.0F * this.k, this.col(t.card(), 1.0F), 8.0F * this.k);
            this.dl.addRectFilled(tx + tw - 52.0F * this.k, by + 9.0F * this.k, tx + tw - 28.0F * this.k, by + 21.0F * this.k, this.col(b == 1 ? t.second() : t.accent(), 1.0F), 6.0F * this.k);
            this.dl.addCircleFilled(tx + 38.0F * this.k, by + 15.0F * this.k, 6.0F * this.k, this.col(b == 0 ? t.accent() : GREY, b == 0 ? 1.0F : 0.4F), 16);
         }

         this.dl.addRect(tx, ty, tx + tw, ty + th, this.col(on ? t.accent() : WHITE, on ? 1.0F : 0.10F + 0.2F * hv), r, 0, on ? 2.0F * this.k : 1.0F);
         this.text(this.bold(), 21.0F, tx + 20.0F * this.k, ty + 146.0F * this.k, WHITE, 1.0F, t.name());
         this.text(this.body(), 14.0F, tx + 20.0F * this.k, ty + 176.0F * this.k, on ? GREEN : GREY, 1.0F, on ? "In use" : "Click to use");
         i++;
      }
   }

   // ------------------------------------------------------------ Karten und Einstellungen

   private void grid(List<ClientModule> modules, float x, float y, float w, float h, float dt) {
      ClientModule open = this.gui.settingsModule;
      if (open != null) {
         this.shown = open;
      }

      this.detail = ClickGuiRenderer.smooth(this.detail, open != null ? 1.0F : 0.0F, dt, 15.0F);
      float dw = Math.min(VexorWidgets.s(400.0F), w * 0.5F);
      float shift = this.detail < 0.01F ? 0.0F : (dw + 18.0F * this.k) * this.detail;
      float gw = w - shift;
      ImGui.setCursorScreenPos(x, y);
      if (Ig.beginChild("##studio_grid", gw, h, false, 24)) {
         ImDrawList outer = this.dl;
         this.dl = ImGui.getWindowDrawList();
         float gap = 14.0F * this.k;
         int cols = gw > 780.0F * this.k ? 3 : gw > 420.0F * this.k ? 2 : 1;
         float cw = (gw - gap * (cols - 1) - 6.0F * this.k) / cols;
         float ch = 136.0F * this.k;
         float ox = ImGui.getCursorScreenPosX();
         float oy = ImGui.getCursorScreenPosY();
         int i = 0;
         for (ClientModule m : modules) {
            this.card(m, ox + i % cols * (cw + gap), oy + 2.0F + i / cols * (ch + gap), cw, ch);
            i++;
         }

         if (i == 0) {
            this.text(this.body(), 17.0F, ox, oy + 8.0F * this.k, GREY, 1.0F, this.query().isEmpty() ? "Nothing is active here yet." : "No feature with this name.");
         }

         ImGui.setCursorPos(0.0F, 0.0F);
         ImGui.dummy(1.0F, (float)Math.ceil(i / (double)cols) * (ch + gap));
         this.gui.applySmoothScroll("studio_" + this.page.name(), dt);
         this.dl = outer;
      }

      Ig.endChild();
      if (this.detail > 0.02F && this.shown != null) {
         this.details(this.shown, x + w - dw * this.detail, y, dw, h, dt);
      }
   }

   private void card(ClientModule m, float x, float y, float w, float h) {
      float tw = 46.0F * this.k;
      float th = 24.0F * this.k;
      float tx = x + w - tw - 18.0F * this.k;
      float ty = y + 24.0F * this.k;
      // Der Schalter liegt auf der Karte und muss deshalb zuerst gemeldet werden.
      if (!m.isAction() && this.hit("s" + m.id(), tx - 6.0F * this.k, ty - 6.0F * this.k, tw + 12.0F * this.k, th + 12.0F * this.k)) {
         m.toggle();
      }

      if (this.hit("c" + m.id(), x, y, w, h)) {
         if (m.isAction()) {
            m.onClick();
         } else if (this.gui.settingsModule == m) {
            this.gui.closeSettings();
         } else {
            this.gui.openSettings(m);
         }
      }

      float hv = this.hover("c" + m.id());
      boolean picked = this.gui.settingsModule == m;
      float t = VexorWidgets.animate(ImGui.getID("c" + m.id() + "#on"), m.isEnabled(), 12.0F);
      float r = 16.0F * this.k;
      this.dl.addRectFilled(x, y, x + w, y + h, this.col(MenuFrame.mix(0xFF161B2B, this.accent, 0.04F + 0.12F * t + 0.05F * hv), 0.95F), r);
      this.dl.addRect(x, y, x + w, y + h, this.col(MenuFrame.mix(WHITE, this.accent, Math.max(t, picked ? 1.0F : 0.0F)), picked ? 1.0F : 0.07F + 0.4F * t + 0.1F * hv), r, 0,
         picked ? 2.0F * this.k : 1.0F);
      this.monogram(m, x + 18.0F * this.k, y + 17.0F * this.k, 38.0F * this.k, t);
      if (m.isAction()) {
         VexorWidgets.chevronRight(this.dl, x + w - 28.0F * this.k, ty + th * 0.5F, 5.0F * this.k, -1);
      } else {
         this.toggle(tx, ty, tw, th, t);
      }

      this.text(this.body(), 17.0F, x + 18.0F * this.k, y + 66.0F * this.k, WHITE, 1.0F, this.fit(m.name(), 17.0F, w - 36.0F * this.k));
      String text = m.description() == null ? "" : m.description();
      this.lines(text, 13.5F, x + 18.0F * this.k, y + 91.0F * this.k, w - 36.0F * this.k);
   }

   private void details(ClientModule m, float x, float y, float w, float h, float dt) {
      float r = 18.0F * this.k;
      this.dl.addRectFilled(x, y, x + w, y + h, this.col(WHITE, 0.045F * this.detail), r);
      this.dl.addRect(x, y, x + w, y + h, this.col(WHITE, 0.08F * this.detail), r, 0, 1.0F);
      float pad = VexorWidgets.s(20.0F);
      this.text(this.bold(), 23.0F, x + pad, y + 18.0F * this.k, WHITE, this.detail, this.fit(m.name(), 26.0F, w - pad * 2.0F - 40.0F * this.k));
      if (this.hit("close", x + w - 50.0F * this.k, y + 12.0F * this.k, 36.0F * this.k, 36.0F * this.k)) {
         this.gui.closeSettings();
      }

      VexorWidgets.cross(this.dl, x + w - 32.0F * this.k, y + 30.0F * this.k, 5.0F * this.k, this.hover("close") > 0.5F ? -1 : -4542808);
      float top = 56.0F * this.k;
      ImGui.setCursorScreenPos(x, y + top);
      Ig.pushStyleVar(0, Math.max(0.01F, this.a * this.detail));
      if (Ig.beginChild("##studio_detail", w, h - top - 10.0F * this.k, false, 24)) {
         float cw = w - pad * 2.0F;
         float labelY = ImGui.getCursorPosY() + VexorWidgets.s(16.0F);
         this.gui.sectionLabel("Settings", pad);
         if (m.hasModifiedSettings()) {
            this.gui.renderResetAllChip(m, pad, cw, labelY);
         }

         boolean any = false;
         for (Setting setting : m.settings()) {
            if (setting.isVisible()) {
               any = true;
               Ig.pushID(setting.id());
               this.gui.renderSetting(m, setting, pad, cw);
               Ig.popID();
            }
         }

         if (!any) {
            ClickGuiRenderer.mutedParagraph("Nothing to set here. Just turn it on.", pad, ImGui.getCursorPosY() + VexorWidgets.s(8.0F), w - pad);
         }

         this.gui.sectionLabel("Keybind", pad);
         Ig.pushID("##keybind_row");
         this.gui.renderKeybindRow(m, pad, cw);
         Ig.popID();
         ImGui.dummy(1.0F, VexorWidgets.s(18.0F));
         this.gui.applySmoothScroll("studio_detail_" + m.id(), dt);
      }

      Ig.endChild();
      Ig.popStyleVar();
   }

   // ------------------------------------------------------------ Listen

   private String query() {
      return this.search.get().toLowerCase(Locale.ROOT).trim();
   }

   private List<ClientModule> found() {
      String q = this.query();
      List<ClientModule> list = new ArrayList<>();
      for (ClientModule m : ModuleRegistry.all()) {
         if (Access.allows(m) && !m.id().equals("vexor-setup") && m.name().toLowerCase(Locale.ROOT).contains(q)) {
            list.add(m);
         }
      }

      return list;
   }

   private List<ClientModule> of(Groups... groups) {
      List<Groups> wanted = List.of(groups);
      boolean filter = this.onlyActive && (this.page == Page.VISUALS || this.page == Page.TOOLS);
      List<ClientModule> list = new ArrayList<>();
      for (ClientModule m : ModuleRegistry.all()) {
         if (wanted.contains(Groups.of(m)) && Access.allows(m) && !m.id().equals("vexor-setup") && (!filter || m.isEnabled())) {
            list.add(m);
         }
      }

      list.sort(java.util.Comparator.comparing(ClientModule::name, String.CASE_INSENSITIVE_ORDER));
      return list;
   }

   private static ClientModule byId(String id) {
      for (ClientModule m : ModuleRegistry.all()) {
         if (m.id().equals(id)) {
            return m;
         }
      }

      return null;
   }

   // ------------------------------------------------------------ Zeichnen

   private int col(int argb, float alpha) {
      return MenuFrame.col(argb, Math.max(0.0F, Math.min(1.0F, alpha * this.a)));
   }

   private ImFont bold() {
      return ImGuiManager.getInstance().menuItemFont();
   }

   private ImFont body() {
      return ImGuiManager.getInstance().menuBodyFont();
   }

   private float width(ImFont font, float size, String text) {
      return VexorWidgets.textWidth(font, text) * size * this.k / font.getFontSize();
   }

   private void text(ImFont font, float size, float x, float y, int argb, float alpha, String text) {
      this.dl.addText(font, Math.max(8, Math.round(size * this.k)), Math.round(x), Math.round(y), this.col(argb, alpha), text);
   }

   private void centred(ImFont font, float size, float cx, float y, int argb, String text) {
      this.text(font, size, cx - this.width(font, size, text) * 0.5F, y, argb, 1.0F, text);
   }

   private String fit(String text, float size, float max) {
      if (this.width(this.body(), size, text) <= max) {
         return text;
      }

      int n = text.length();
      while (n > 1 && this.width(this.body(), size, text.substring(0, n) + "...") > max) {
         n--;
      }

      return text.substring(0, n).trim() + "...";
   }

   /** Hoechstens zwei Zeilen Beschreibung. */
   private void lines(String text, float size, float x, float y, float max) {
      int cut = 0;
      String[] words = text.split(" ");
      StringBuilder line = new StringBuilder();
      while (cut < words.length) {
         String next = line.isEmpty() ? words[cut] : line + " " + words[cut];
         if (!line.isEmpty() && this.width(this.body(), size, next) > max) {
            break;
         }

         line = new StringBuilder(next);
         cut++;
      }

      this.text(this.body(), size, x, y, GREY, 1.0F, line.toString());
      if (cut < words.length) {
         String rest = String.join(" ", java.util.Arrays.copyOfRange(words, cut, words.length));
         this.text(this.body(), size, x, y + size * 1.35F * this.k, GREY, 1.0F, this.fit(rest, size, max));
      }
   }

   private boolean hit(String id, float x, float y, float w, float h) {
      ImGui.setCursorScreenPos(x, y);
      boolean hit = ImGui.invisibleButton("##st_" + id, w, h);
      boolean over = ImGui.isItemHovered();
      if (over) {
         ImGui.setMouseCursor(7);
      }

      this.hovers.put(id, VexorWidgets.animate(ImGui.getID("##st_" + id), over, 16.0F));
      return hit;
   }

   private final java.util.HashMap<String, Float> hovers = new java.util.HashMap<>();

   private float hover(String id) {
      return this.hovers.getOrDefault(id, 0.0F);
   }

   private void toggle(float x, float y, float w, float h, float t) {
      this.dl.addRectFilled(x, y, x + w, y + h, this.col(MenuFrame.mix(0xFF3A4055, MenuFrame.mix(this.accent, WHITE, 0.10F), t), 1.0F), h * 0.5F);
      this.dl.addCircleFilled(x + h * 0.5F + (w - h) * t, y + h * 0.5F, h * 0.5F - 3.0F * this.k, this.col(0xFFFFFFFF, 1.0F), 24);
   }

   private void monogram(ClientModule m, float x, float y, float size, float t) {
      this.dl.addRectFilled(x, y, x + size, y + size, this.col(MenuFrame.mix(0xFF262D42, this.accent, 0.15F + 0.75F * t), 1.0F), 11.0F * this.k);
      String[] words = m.name().split("[ &]+");
      String sign = words.length > 1 && !words[1].isEmpty() ? words[0].substring(0, 1) + words[1].charAt(0) : m.name().substring(0, Math.min(2, m.name().length()));
      this.centred(this.bold(), 18.0F, x + size * 0.5F, y + size * 0.5F - 9.5F * this.k, 0xFFFFFFFF, sign.toUpperCase(Locale.ROOT));
   }

   private void emblem(float x, float y, float r) {
      this.dl.addRectFilled(x - r, y - r, x + r, y + r, this.col(this.accent, 1.0F), 11.0F * this.k);
      float q = r * 0.52F;
      this.dl.addLine(x - q, y - q * 0.8F, x, y + q, this.col(0xFFFFFFFF, 1.0F), 4.0F * this.k);
      this.dl.addLine(x, y + q, x + q, y - q * 0.8F, this.col(0xFFFFFFFF, 1.0F), 4.0F * this.k);
   }

   private void icon(Page item, float x, float y, int argb) {
      int color = MenuFrame.col(argb, 1.0F);
      float r = 7.5F * this.k;
      switch (item) {
         case HOME -> VexorWidgets.house(this.dl, x, y, r, color);
         case PERFORMANCE -> {
            int ink = this.col(argb, 1.0F);
            this.dl.addTriangleFilled(x + r * 0.45F, y - r * 1.1F, x - r * 0.75F, y + r * 0.25F, x + r * 0.15F, y + r * 0.25F, ink);
            this.dl.addTriangleFilled(x - r * 0.45F, y + r * 1.1F, x + r * 0.75F, y - r * 0.25F, x - r * 0.15F, y - r * 0.25F, ink);
         }
         case VISUALS -> VexorWidgets.eye(this.dl, x, y, r, color);
         case TOOLS -> VexorWidgets.grid(this.dl, x, y, r, color);
         case HUD -> VexorWidgets.monitor(this.dl, x, y, r, color);
         case FRIENDS -> {
            int ink = this.col(argb, 1.0F);
            this.dl.addCircleFilled(x, y - r * 0.5F, r * 0.45F, ink, 20);
            this.dl.addRectFilled(x - r * 0.85F, y + r * 0.2F, x + r * 0.85F, y + r, ink, r * 0.6F, 0x30);
         }
         case THEMES -> {
            this.dl.addCircleFilled(x - r * 0.35F, y, r * 0.65F, this.col(this.accent, 1.0F), 20);
            this.dl.addCircleFilled(x + r * 0.45F, y, r * 0.65F, this.col(this.second, 1.0F), 20);
         }
         case CONFIG -> VexorWidgets.papyrus(this.dl, x, y, r, color);
      }
   }
}
