package net.vexor.client.gui.mainmenu;

import imgui.ImDrawList;
import imgui.ImFont;
import java.util.List;
import net.vexor.client.gui.EgyptDraw;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Main menu, rebuilt for 2.0: a dark stage with a perspective grid and a left-aligned command list.
 * The actions are the same as before (MenuAction / MenuContext.activate), only the layout and drawing changed.
 * Layout() stays as it was, because other menu parts (greeting, info line) position themselves with it.
 */
@Environment(EnvType.CLIENT)
public final class DuskMenu {
   private static final List<MenuAction> ICONS = List.of(
      MenuAction.ACCOUNTS, MenuAction.LANGUAGE, MenuAction.ACCESSIBILITY, MenuAction.VEXOR, MenuAction.MODS, MenuAction.CREDITS
   );
   private static final List<MenuAction> ICONS_WITHOUT_ACCOUNTS = ICONS.subList(1, ICONS.size());
   private static final int STAGE_TOP = 0xFF05070C;
   private static final int STAGE_BOTTOM = 0xFF0B1020;
   private static final int TEXT = 0xFFE6E8F0;
   private static final int TEXT_DIM = 0xFF555A6B;
   private static final int ICON = -4676216;

   private DuskMenu() {
   }

   public static DuskMenu.Layout layout(float width, float height, float s) {
      float sunR = 150.0F * s;
      float nameH = 20.0F * s;
      float items = MenuAction.MAIN.size() * 56.0F * s + 12.0F * s;
      float column = 2.0F * sunR + 26.0F * s + nameH + 34.0F * s + items;
      float top = Math.max(48.0F * s, DuskScene.horizon(height) - column);
      float sunY = top + sunR;
      float nameY = sunY + sunR + 26.0F * s;
      return new DuskMenu.Layout(width * 0.5F, sunY, sunR, nameY, nameY + nameH + 34.0F * s);
   }

   public static void render(MenuContext c) {
      if (VipMenu.intro(c)) {
         return;
      }

      ImDrawList dl = c.bg();
      float sw = c.width();
      float sh = c.height();
      float s = c.scale();
      int accent = MenuTint.accentArgb();
      stage(c, dl, sw, sh, c.time(), accent);
      vignette(dl, sw, sh, c.intro(0.0F));
      float er = Math.min(sw, sh) * 0.17F;
      emblem(dl, sw * 0.5F, sh * 0.5F, er, s, c.time(), accent);
      if (c.clicked() && Math.hypot(c.mouseX() - sw * 0.5F, c.mouseY() - sh * 0.5F) < er * 0.9F) {
         com.vexor.access.Gate.openCrystal(true);
      }

      float x = sw * 0.08F;
      title(c, x, sh * 0.16F, accent, c.intro(0.0F));

      float rowH = 60.0F * s;
      float rowW = 380.0F * s;
      float y = sh * 0.42F;
      for (int i = 0; i < MenuAction.MAIN.size(); i++) {
         MenuAction action = MenuAction.MAIN.get(i);
         if (action == MenuAction.QUIT) {
            dl.addRectFilled(x, y - 6.0F * s, x + rowW, y - 5.0F * s, EgyptDraw.col(accent, 0.25F), 0.0F);
            y += 6.0F * s;
         }

         row(c, action, i, x, y, rowW, rowH, c.intro(0.3F + i * 0.07F), accent);
         y += rowH;
      }

      goldFrame(dl, x, sh * 0.16F, rowW, y, s, c.intro(0.3F), accent);

      float a = c.intro(0.7F);
      float iconY = sh - 26.0F * s;
      List<MenuAction> icons = c.accountsAvailable() ? ICONS : ICONS_WITHOUT_ACCOUNTS;
      float iconX = sw - 26.0F * s - (icons.size() - 1) * 34.0F * s;
      for (int i = 0; i < icons.size(); i++) {
         icon(c, icons.get(i), iconX + i * 34.0F * s, iconY, a);
      }

      VipMenu.draw(c);
      chips(c, accent, c.intro(0.6F));
   }

   /** Oben rechts: Setup und Tageskiste. Ueber der Szene gezeichnet, damit sie immer erreichbar sind. */
   private static void chips(MenuContext c, int accent, float a) {
      ImDrawList dl = c.fg();
      float s = c.scale();
      float x = c.width() - 26.0F * s;
      String[] labels = {"VEXOR SETUP", "DAILY CHEST"};
      for (int i = 0; i < labels.length; i++) {
         float w = c.spacedWidth(c.tagFont(), labels[i], 2.0F * s) + 32.0F * s;
         float h = 34.0F * s;
         float y = 24.0F * s;
         x -= w;
         boolean over = c.inside(x, y, w, h);
         dl.addRectFilled(x, y, x + w, y + h, MenuFrame.col(0xFF0B0E18, 0.78F * a), 17.0F * s);
         dl.addRect(x, y, x + w, y + h, MenuFrame.col(accent, (over ? 1.0F : 0.5F) * a), 17.0F * s, 0, 1.5F * s);
         c.spacedText(dl, c.tagFont(), x + 16.0F * s, y + (h - c.textHeight(c.tagFont())) * 0.5F, 2.0F * s, over ? 0xFFFFFFFF : TEXT, a, labels[i]);
         if (over && a > 0.5F && c.clicked()) {
            if (i == 0) {
               com.vexor.access.Gate.openSetup();
            } else {
               com.vexor.access.Gate.openCrystal(true);
            }
         }

         x -= 12.0F * s;
      }
   }

   /** Background: dark gradient, horizon glow, perspective floor grid that drifts towards the viewer. */
   private static void stage(MenuFrame c, ImDrawList dl, float w, float h, float t, int accent) {
      dl.addRectFilledMultiColor(
         0.0F, 0.0F, w, h, MenuFrame.col(STAGE_TOP), MenuFrame.col(STAGE_TOP), MenuFrame.col(STAGE_BOTTOM), MenuFrame.col(STAGE_BOTTOM)
      );

      float hz = h * 0.72F;
      float thin = Math.max(1.0F, c.scale());
      float vx = w * 0.5F;
      float glow = 0.10F + 0.03F * (float)Math.sin(t * 0.9F);
      dl.addRectFilledMultiColor(0.0F, hz, w, h, MenuFrame.col(accent, 0.0F), MenuFrame.col(accent, 0.0F), MenuFrame.col(accent, glow), MenuFrame.col(accent, glow));

      for (int i = -10; i <= 10; i++) {
         float bx = vx + i * w * 0.14F;
         dl.addLine(vx, hz, bx, h, MenuFrame.col(accent, 0.10F), thin);
      }

      for (int j = 0; j < 10; j++) {
         float f = frac(t * 0.12F + j / 10.0F);
         float y = hz + (h - hz) * f * f;
         dl.addLine(0.0F, y, w, y, MenuFrame.col(accent, 0.12F * f), thin);
      }

      dl.addLine(0.0F, hz, w, hz, MenuFrame.col(accent, 0.35F), thin);
   }

   /** Centre piece: a halo, three counter-rotating rings with ticks, a sweeping arc, orbiting sparks and a pulsing core. */
   private static void emblem(ImDrawList dl, float cx, float cy, float r, float s, float t, int accent) {
      float thin = Math.max(1.0F, s);
      float pulse = 0.5F + 0.5F * (float)Math.sin(t * 1.4F);

      for (int i = 0; i < 6; i++) {
         float rad = r * (1.35F - i * 0.1F);
         dl.addCircleFilled(cx, cy, rad, MenuFrame.col(accent, 0.012F + i * 0.006F + 0.01F * pulse), 64);
      }

      dl.addCircle(cx, cy, r, MenuFrame.col(accent, 0.30F), 96, thin);

      for (int i = 0; i < 48; i++) {
         float a0 = (float)(i * Math.PI / 24.0) + t * 0.15F;
         float len = i % 4 == 0 ? 14.0F * s : 6.0F * s;
         float ca = (float)Math.cos(a0);
         float sa = (float)Math.sin(a0);
         dl.addLine(cx + ca * r, cy + sa * r, cx + ca * (r + len), cy + sa * (r + len), MenuFrame.col(accent, i % 4 == 0 ? 0.8F : 0.35F), thin);
      }

      float r2 = r * 0.78F;
      dl.addCircle(cx, cy, r2, MenuFrame.col(accent, 0.2F), 96, thin);
      float start = -t * 0.9F;
      int seg = 28;
      for (int i = 0; i < seg; i++) {
         float a0 = start + i * 1.1F / seg;
         float a1 = start + (i + 1) * 1.1F / seg;
         float fade = (float)i / seg;
         dl.addLine(cx + (float)Math.cos(a0) * r2, cy + (float)Math.sin(a0) * r2, cx + (float)Math.cos(a1) * r2, cy + (float)Math.sin(a1) * r2,
            MenuFrame.col(accent, 0.15F + 0.85F * fade), thin * 2.5F);
      }

      float r3 = r * 0.58F;
      for (int i = 0; i < 12; i++) {
         float a0 = t * -0.25F + i * (float)(Math.PI / 6.0);
         float a1 = a0 + (float)(Math.PI / 12.0);
         dl.addLine(cx + (float)Math.cos(a0) * r3, cy + (float)Math.sin(a0) * r3, cx + (float)Math.cos(a1) * r3, cy + (float)Math.sin(a1) * r3,
            MenuFrame.col(accent, 0.45F), thin * 1.5F);
      }

      for (int k = 0; k < 3; k++) {
         float a = t * 0.5F + k * (float)(Math.PI * 2.0 / 3.0);
         float ox = cx + (float)Math.cos(a) * r2;
         float oy = cy + (float)Math.sin(a) * r2;
         dl.addCircleFilled(ox, oy, 3.0F * s, MenuFrame.col(0xFFFFE6B8, 0.95F), 12);
         dl.addCircleFilled(ox, oy, 8.0F * s, MenuFrame.col(accent, 0.25F), 16);
      }

      float core = r * (0.20F + 0.02F * pulse);
      dl.addCircleFilled(cx, cy, core * 1.8F, MenuFrame.col(accent, 0.10F + 0.08F * pulse), 48);
      dl.addCircleFilled(cx, cy, core, MenuFrame.col(accent, 0.55F), 48);
      dl.addCircleFilled(cx, cy, core * 0.45F, MenuFrame.col(0xFFFFE6B8, 0.9F), 24);

      // VEXOR mark: a thick V in the theme accent with a light inner stroke. Follows Theme -> Accent.
      float k = r * 0.34F;
      int mark = MenuFrame.col(accent, 1.0F);
      float tipX = cx;
      float tipY = cy + k * 0.9F;
      dl.addLine(cx - k, cy - k * 0.8F, tipX, tipY, mark, k * 0.42F);
      dl.addLine(cx + k, cy - k * 0.8F, tipX, tipY, mark, k * 0.42F);
      dl.addCircleFilled(tipX, tipY, k * 0.21F, mark, 16);
      int shine = MenuFrame.col(0xFFFFFFFF, 0.30F + 0.15F * pulse);
      dl.addLine(cx - k * 0.95F, cy - k * 0.95F, cx - k * 0.1F, cy + k * 0.75F, shine, k * 0.08F);
      dl.addLine(cx + k * 0.95F, cy - k * 0.95F, cx + k * 0.1F, cy + k * 0.75F, shine, k * 0.08F);
   }

   private static void title(MenuContext c, float x, float y, int accent, float a) {
      ImDrawList dl = c.bg();
      float s = c.scale();
      ImFont big = c.menuFont();
      c.spacedText(dl, big, x, y, 18.0F * s, 0xFFFFFFFF, a, "VEXOR");
      float ty = y + c.textHeight(big) + 12.0F * s;
      dl.addRectFilled(x, ty, x + 260.0F * s, ty + 3.0F * s, MenuFrame.col(accent, a), 0.0F);
      dl.addRectFilled(x, ty + 3.0F * s, x + 60.0F * s, ty + 4.0F * s, MenuFrame.col(0xFFE6B8, a), 0.0F);

      // WoW-style light sweep: a pale band crosses the title every few seconds.
      float p = frac(c.time() * 0.18F);
      float th = c.textHeight(big);
      float cx = x + (-0.2F + 1.4F * p) * 260.0F * s;
      float bw = 36.0F * s;
      float top = y - 6.0F * s;
      float bottom = y + th + 6.0F * s;
      dl.addQuadFilled(cx - bw, top, cx + bw, top, cx + bw - 30.0F * s, bottom, cx - bw - 30.0F * s, bottom, MenuFrame.col(0xFFFFFFFF, 0.28F * a));
      c.spacedText(dl, c.tagFont(), x, ty + 10.0F * s, 4.0F * s, accent, 0.85F * a, "VEXOR  ·  DOMINIERE  ·  26.3");
      float gy = ty + 10.0F * s + c.textHeight(c.tagFont()) + 14.0F * s;
      c.spacedText(dl, c.tagFont(), x, gy, 2.0F * s, TEXT, 0.8F * a, "WELCOME BACK, " + c.displayName().toUpperCase());
   }

   /** Dark edges around the screen, so the centre and the menu column stand out. */
   private static void vignette(ImDrawList dl, float w, float h, float a) {
      int dark = MenuFrame.col(0xFF000000, 0.6F * a);
      int clear = MenuFrame.col(0xFF000000, 0.0F);
      float e = Math.min(w, h) * 0.25F;
      dl.addRectFilledMultiColor(0.0F, 0.0F, w, e, dark, dark, clear, clear);
      dl.addRectFilledMultiColor(0.0F, h - e, w, h, clear, clear, dark, dark);
      dl.addRectFilledMultiColor(0.0F, 0.0F, e, h, dark, clear, clear, dark);
      dl.addRectFilledMultiColor(w - e, 0.0F, w, h, clear, dark, dark, clear);
   }

   private static void row(MenuContext c, MenuAction action, int index, float x, float y, float w, float h, float a, int accent) {
      ImDrawList dl = c.bg();
      float s = c.scale();
      boolean enabled = c.enabled(action);
      float k = a > 0.5F ? c.control(action, x, y, w, h) : c.hover(action, false);
      float slide = (1.0F - a) * 40.0F * s;
      float rx = x - slide;

      // Tile look: a dark panel behind every entry, lit with the accent on hover.
      dl.addRectFilled(rx, y + 3.0F * s, rx + w, y + h - 3.0F * s, MenuFrame.col(0x880C1424, a), 6.0F * s);
      dl.addRectFilled(rx, y + 3.0F * s, rx + w, y + h - 3.0F * s, MenuFrame.col(0x33FFFFFF, a * 0.5F), 6.0F * s);

      if (k > 0.01F) {
         dl.addRectFilled(rx, y + 3.0F * s, rx + w, y + h - 3.0F * s, MenuFrame.col(accent, 0.14F * k * a), 6.0F * s);
         dl.addRectFilled(rx, y + 3.0F * s, rx + 4.0F * s, y + h - 3.0F * s, MenuFrame.col(accent, k * a), 0.0F);
      }

      ImFont font = c.itemFont();
      float ty = y + (h - c.textHeight(font)) * 0.5F;
      String num = String.format("%02d", index + 1);
      c.spacedText(dl, c.tagFont(), rx + 4.0F * s, ty + 2.0F * s, 2.0F * s, accent, 0.7F * a, num);

      int color = enabled ? EgyptDraw.mix(TEXT, accent, k) : TEXT_DIM;
      float labelX = rx + 60.0F * s + k * 10.0F * s;
      c.spacedText(dl, font, labelX, ty, 3.0F * s, color, a, action.label());
   }

   private static void icon(MenuContext c, MenuAction action, float cx, float cy, float a) {
      float s = c.scale();
      float r = 9.0F * s;
      float reach = 34.0F * s * 0.5F;
      float k = a > 0.5F ? c.control(action, cx - reach, cy - reach, reach * 2.0F, reach * 2.0F) : c.hover(action, false);
      MenuIcons.draw(c.bg(), action, cx, cy, r, EgyptDraw.col(EgyptDraw.mix(ICON, -11654, k), a), Math.max(1.2F, 1.5F * s));
      if (k > 0.5F) {
         String name = action == MenuAction.ACCOUNTS ? action.label() + "  ·  " + c.displayName() : action.label();
         c.tooltip(name, Math.min(cx, c.width() - c.textWidth(c.tagFont(), name) * 0.5F - 18.0F * s), cy - reach - c.textHeight(c.tagFont()) - 14.0F * s);
      }
   }

   /** Gold frame around the menu column with corner studs, in the style of a fantasy game window. */
   private static void goldFrame(ImDrawList dl, float x, float top, float w, float bottom, float s, float a, int accent) {
      float x0 = x - 18.0F * s;
      float x1 = x + w + 18.0F * s;
      float y0 = top - 18.0F * s;
      float y1 = bottom + 10.0F * s;
      float th = Math.max(1.0F, 1.5F * s);
      int gold = MenuFrame.col(0xFFE6B8, 0.45F * a);
      dl.addRectFilled(x0, y0, x1, y0 + th, gold, 0.0F);
      dl.addRectFilled(x0, y1 - th, x1, y1, gold, 0.0F);
      dl.addRectFilled(x0, y0, x0 + th, y1, gold, 0.0F);
      dl.addRectFilled(x1 - th, y0, x1, y1, gold, 0.0F);
      int stud = MenuFrame.col(0xFFE6B8, 0.9F * a);
      int glow = MenuFrame.col(accent, 0.35F * a);
      float[] cxs = {x0, x1, x0, x1};
      float[] cys = {y0, y0, y1, y1};
      for (int i = 0; i < 4; i++) {
         dl.addCircleFilled(cxs[i], cys[i], 6.0F * s, glow, 16);
         dl.addCircleFilled(cxs[i], cys[i], 3.0F * s, stud, 12);
      }
   }

   private static float frac(float v) {
      return v - (float)Math.floor(v);
   }

   @Environment(EnvType.CLIENT)
   public record Layout(float cx, float sunY, float sunR, float nameY, float itemsY) {
   }
}
