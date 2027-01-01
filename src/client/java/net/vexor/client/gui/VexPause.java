package net.vexor.client.gui;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.vexor.client.gui.mainmenu.MenuTint;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractStringWidget;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;

/**
 * Vexor 2.0 pause menu. The vanilla PauseScreen keeps building its buttons (and every mod keeps adding its own), this
 * class only re-arranges whatever widgets are there and draws them in the Vexor style:
 * a centred glass card with header, all normal buttons in one column, every small square icon button in a dock.
 * Nothing is removed or re-wired, so all buttons keep their original action.
 */
@Environment(EnvType.CLIENT)
public final class VexPause {
   private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");
   private static final int CARD_W = 236;
   private static final int BTN_W = 204;
   private static final int BTN_H = 20;
   private static final int GAP = 4;
   private static final int HEADER_H = 54;
   private static final int ICON = 22;
   private static final Map<AbstractWidget, float[]> HOVER = new WeakHashMap<>();
   private static final Map<AbstractWidget, int[]> TARGET = new WeakHashMap<>();
   private static final Map<AbstractWidget, Boolean> STYLED = new WeakHashMap<>();
   private static final List<AbstractWidget> ORDER = new ArrayList<>();
   private static PauseScreen pending;
   private static PauseScreen laidOut;
   private static long openedAt = System.nanoTime();
   private static int cardX;
   private static int cardY;
   private static int cardH;
   private static int dockY = -1;
   private static int dockX0;
   private static int dockX1;

   private VexPause() {
   }

   public static boolean enabled() {
      return VexorTitleScreen.enabled();
   }

   /** PauseScreen.init TAIL: lay out on the next frame, after every mod has added its widgets. */
   public static void onInit(PauseScreen screen) {
      if (laidOut != screen) {
         openedAt = System.nanoTime();
      }

      pending = screen;
   }

   private static boolean active(Screen screen) {
      return enabled() && screen instanceof PauseScreen pause && pause.showsPauseMenu();
   }

   /** True while the given button sits on the Vexor pause menu (MixinAbstractButtonVex). */
   public static boolean styles(AbstractButton button) {
      Minecraft mc = Minecraft.getInstance();
      Screen screen = mc.gui.screen();
      return screen == laidOut && active(screen) && STYLED.containsKey(button);
   }

   /** PauseScreen.extractRenderState HEAD. */
   public static void frame(PauseScreen screen) {
      if (!active(screen)) {
         return;
      }

      if (pending == screen || laidOut != screen) {
         pending = null;
         layout(screen);
         laidOut = screen;
      }

      float since = (System.nanoTime() - openedAt) / 1.0E9F;
      for (int i = 0; i < ORDER.size(); i++) {
         AbstractWidget w = ORDER.get(i);
         int[] t = TARGET.get(w);
         if (t == null) {
            continue;
         }

         float k = clamp01((since - 0.08F - i * 0.035F) / 0.32F);
         float ease = 1.0F - (1.0F - k) * (1.0F - k) * (1.0F - k);
         int offset = Math.round((1.0F - ease) * (t[2] == 1 ? 0.0F : -26.0F));
         int lift = Math.round((1.0F - ease) * (t[2] == 1 ? 12.0F : 0.0F));
         w.setX(t[0] + offset);
         w.setY(t[1] + lift);
         w.setAlpha(ease);
      }
   }

   private static final java.util.Set<String> VANILLA = java.util.Set.of(
      "menu.returnToGame", "gui.advancements", "gui.stats", "menu.options", "options.worldOptions.button", "menu.disconnect",
      "menu.returnToMenu", "menu.reportBugs", "menu.sendFeedback", "menu.playerReporting"
   );

   private static String key(AbstractWidget w) {
      return w.getMessage() != null && w.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc ? tc.getKey() : "";
   }

   private static void layout(PauseScreen screen) {
      TARGET.clear();
      ORDER.clear();
      STYLED.clear();
      dockY = -1;
      List<AbstractWidget> buttons = new ArrayList<>();
      int gx0 = Integer.MAX_VALUE;
      int gy0 = Integer.MAX_VALUE;
      int gx1 = Integer.MIN_VALUE;
      int gy1 = Integer.MIN_VALUE;

      for (GuiEventListener child : screen.children()) {
         if (!(child instanceof AbstractWidget w) || !w.visible) {
            continue;
         }

         if (w instanceof AbstractStringWidget) {
            // the "Game Menu" title: the card draws its own header
            w.visible = false;
         } else if (w instanceof AbstractButton) {
            // every button on the pause screen gets the Vexor look, also the ones other mods put elsewhere
            STYLED.put(w, Boolean.TRUE);
            buttons.add(w);
            if (VANILLA.contains(key(w))) {
               gx0 = Math.min(gx0, w.getX());
               gy0 = Math.min(gy0, w.getY());
               gx1 = Math.max(gx1, w.getX() + w.getWidth());
               gy1 = Math.max(gy1, w.getY() + w.getHeight());
            }
         }
      }

      if (gx0 == Integer.MAX_VALUE) {
         cardH = 0;
         return;
      }

      // only what sits in the vanilla button grid is moved (vanilla buttons + what mods inserted there, e.g. Mod Menu);
      // buttons other mods place elsewhere (Essential side bar, ...) keep their place
      List<List<AbstractWidget>> rows = new ArrayList<>();
      List<AbstractWidget> icons = new ArrayList<>();
      Comparator<AbstractWidget> reading = Comparator.<AbstractWidget>comparingInt(AbstractWidget::getY).thenComparingInt(AbstractWidget::getX);
      buttons.sort(reading);

      for (AbstractWidget w : buttons) {
         int cx = w.getX() + w.getWidth() / 2;
         int cy = w.getY() + w.getHeight() / 2;
         if (cx < gx0 - 2 || cx > gx1 + 2 || cy < gy0 - 2 || cy > gy1 + 2) {
            continue;
         }

         if (w.getWidth() <= 24 && w.getHeight() <= 24) {
            icons.add(w);
         } else if (!rows.isEmpty() && Math.abs(rows.get(rows.size() - 1).get(0).getY() - w.getY()) <= 2) {
            rows.get(rows.size() - 1).add(w);
         } else {
            List<AbstractWidget> row = new ArrayList<>();
            row.add(w);
            rows.add(row);
         }
      }

      int sw = screen.width;
      int sh = screen.height;
      boolean dock = !icons.isEmpty();
      int bodyH = rows.size() * BTN_H + Math.max(0, rows.size() - 1) * GAP;
      cardH = HEADER_H + bodyH + (dock ? 14 + ICON : 0) + 14;
      cardX = sw / 2 - CARD_W / 2;
      cardY = Math.max(6, sh / 2 - cardH / 2);
      int bx = sw / 2 - BTN_W / 2;
      int y = cardY + HEADER_H;

      for (List<AbstractWidget> row : rows) {
         int n = row.size();
         int cellW = (BTN_W - (n - 1) * GAP) / n;
         for (int i = 0; i < n; i++) {
            AbstractWidget w = row.get(i);
            w.setWidth(i == n - 1 ? BTN_W - (n - 1) * (cellW + GAP) : cellW);
            w.setHeight(BTN_H);
            put(w, bx + i * (cellW + GAP), y, 0);
         }

         y += BTN_H + GAP;
      }

      if (dock) {
         int n = icons.size();
         int dockW = n * ICON + (n - 1) * GAP;
         dockY = y + 8;
         dockX0 = sw / 2 - dockW / 2;
         dockX1 = dockX0 + dockW;
         for (int i = 0; i < n; i++) {
            AbstractWidget w = icons.get(i);
            w.setSize(ICON, ICON);
            put(w, dockX0 + i * (ICON + GAP), dockY, 1);
         }
      }
   }

   private static void put(AbstractWidget w, int x, int y, int kind) {
      TARGET.put(w, new int[]{x, y, kind});
      ORDER.add(w);
      w.setX(x);
      w.setY(y);
   }

   /** PauseScreen.extractBackground TAIL: the card behind the buttons. */
   public static void drawCard(PauseScreen screen, GuiGraphicsExtractor g) {
      if (!active(screen) || laidOut != screen || cardH <= 0) {
         return;
      }

      MenuTint.refresh();
      int accent = MenuTint.accentArgb() | 0xFF000000;
      float since = (System.nanoTime() - openedAt) / 1.0E9F;
      float t = (System.nanoTime() % 600_000_000_000L) / 1.0E9F;
      float k = clamp01(since / 0.3F);
      float ease = 1.0F - (1.0F - k) * (1.0F - k);
      int sw = screen.width;
      int sh = screen.height;

      // darkened vignette + accent floor glow
      g.fillGradient(0, 0, sw, sh, argb(0x000000, 0.25F * ease), argb(0x000000, 0.55F * ease));
      g.fillGradient(0, sh * 2 / 3, sw, sh, argb(accent, 0.0F), argb(accent, 0.16F * ease));

      int x0 = cardX;
      int y0 = cardY + Math.round((1.0F - ease) * 14.0F);
      int x1 = x0 + CARD_W;
      int y1 = y0 + cardH;

      // soft outer glow
      for (int i = 4; i >= 1; i--) {
         g.fill(x0 - i * 2, y0 - i * 2, x1 + i * 2, y1 + i * 2, argb(accent, 0.035F * ease * (5 - i)));
      }

      // glass body
      g.fillGradient(x0, y0, x1, y1, argb(0x14161C, 0.92F * ease), argb(0x0B0C10, 0.94F * ease));
      g.outline(x0, y0, CARD_W, cardH, argb(accent, 0.55F * ease));

      // running light on the top edge
      float p = t * 0.35F % 1.0F;
      int lx = x0 + Math.round((CARD_W - 60) * p);
      g.fillGradient(lx, y0, lx + 60, y0 + 1, argb(0xFFFFFF, 0.9F * ease), argb(0xFFFFFF, 0.9F * ease));
      g.fill(lx + 10, y0 + 1, lx + 50, y0 + 6, argb(accent, 0.18F * ease));

      // corner brackets
      int c = argb(accent, ease);
      int len = 10;
      g.fill(x0 - 2, y0 - 2, x0 + len, y0 - 1, c);
      g.fill(x0 - 2, y0 - 2, x0 - 1, y0 + len, c);
      g.fill(x1 - len, y0 - 2, x1 + 2, y0 - 1, c);
      g.fill(x1 + 1, y0 - 2, x1 + 2, y0 + len, c);
      g.fill(x0 - 2, y1 + 1, x0 + len, y1 + 2, c);
      g.fill(x0 - 2, y1 - len, x0 - 1, y1 + 2, c);
      g.fill(x1 - len, y1 + 1, x1 + 2, y1 + 2, c);
      g.fill(x1 + 1, y1 - len, x1 + 2, y1 + 2, c);

      // header
      Minecraft mc = Minecraft.getInstance();
      Font font = mc.font;
      int cx = (x0 + x1) / 2;
      float pulse = 0.75F + 0.25F * (float)Math.sin(t * 2.4F);
      g.pose().pushMatrix();
      g.pose().translate(cx, y0 + 10);
      g.pose().scale(2.0F, 2.0F);
      String title = "VEXOR";
      g.text(font, title, -font.width(title) / 2, 0, argb(mix(accent, 0xFFFFFF, 0.15F), ease * pulse), true);
      g.pose().popMatrix();
      String sub = subtitle(mc) + "  \u2022  " + LocalTime.now().format(HM);
      g.text(font, sub, cx - font.width(sub) / 2, y0 + 31, argb(0xB8B8C2, ease), false);

      // separator with pulse
      int sy = y0 + HEADER_H - 9;
      int half = (CARD_W - 40) / 2;
      g.fillGradient(cx - half, sy, cx, sy + 1, argb(accent, 0.0F), argb(accent, 0.8F * ease * pulse));
      g.fill(cx - half, sy, cx + half, sy + 1, argb(accent, 0.25F * ease));
      g.fill(cx - 2, sy - 1, cx + 2, sy + 2, argb(accent, ease));

      // dock tray
      if (dockY >= 0) {
         int dy = dockY + Math.round((1.0F - ease) * 14.0F);
         g.fill(dockX0 - 6, dy - 4, dockX1 + 6, dy + ICON + 4, argb(0x000000, 0.35F * ease));
         g.outline(dockX0 - 6, dy - 4, dockX1 - dockX0 + 12, ICON + 8, argb(accent, 0.3F * ease));
      }
   }

   private static String subtitle(Minecraft mc) {
      ServerData server = mc.getCurrentServer();
      if (server != null && server.name != null && !server.name.isBlank()) {
         return server.name;
      }

      return mc.isLocalServer() ? "Singleplayer" : "Multiplayer";
   }

   /** Replaces the vanilla button sprite (MixinAbstractButtonVex). The label/icon is still drawn by the button. */
   public static void drawButton(AbstractButton b, GuiGraphicsExtractor g) {
      int accent = MenuTint.accentArgb() | 0xFF000000;
      float alpha = b.getAlpha();
      boolean hot = b.active && b.isHoveredOrFocused();
      float[] h = HOVER.computeIfAbsent(b, key -> new float[1]);
      h[0] += ((hot ? 1.0F : 0.0F) - h[0]) * 0.25F;
      float hv = h[0];
      int x0 = b.getX();
      int y0 = b.getY();
      int x1 = x0 + b.getWidth();
      int y1 = y0 + b.getHeight();
      if (!b.active) {
         g.fill(x0, y0, x1, y1, argb(0x101114, 0.75F * alpha));
         g.outline(x0, y0, b.getWidth(), b.getHeight(), argb(0x2A2B31, alpha));
         return;
      }

      g.fillGradient(x0, y0, x1, y1, argb(mix(0x1B1D24, accent, 0.18F * hv), 0.92F * alpha), argb(mix(0x101116, accent, 0.32F * hv), 0.94F * alpha));
      g.outline(x0, y0, b.getWidth(), b.getHeight(), argb(mix(0x34363F, accent, 0.4F + 0.6F * hv), alpha));
      if (hv > 0.02F) {
         // accent bar grows in from the left, light sweep follows the mouse hover
         int bar = Math.max(1, Math.round(2.0F * hv));
         g.fill(x0, y0 + 2, x0 + bar, y1 - 2, argb(accent, alpha * hv));
         int glowW = Math.round((x1 - x0) * 0.45F * hv);
         g.fillGradient(x0 + 1, y0 + 1, x0 + 1 + glowW, y0 + 2, argb(0xFFFFFF, 0.55F * hv * alpha), argb(0xFFFFFF, 0.55F * hv * alpha));
      }
   }

   private static int argb(int rgb, float alpha) {
      int a = Math.max(0, Math.min(255, Math.round(255.0F * alpha)));
      return a << 24 | rgb & 0xFFFFFF;
   }

   private static int mix(int a, int b, float t) {
      t = clamp01(t);
      int r = Math.round((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * t);
      int gg = Math.round((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * t);
      int bb = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
      return r << 16 | gg << 8 | bb;
   }

   private static float clamp01(float v) {
      return Math.max(0.0F, Math.min(1.0F, v));
   }
}
