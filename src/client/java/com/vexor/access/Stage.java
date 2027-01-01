package com.vexor.access;

import com.vexor.compat.Keys;
import com.vexor.vk.VkImGui;
import imgui.ImDrawList;
import imgui.ImFont;
import imgui.ImGui;
import imgui.ImGuiIO;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.vexor.client.gui.VexSpotify;
import net.vexor.client.gui.mainmenu.MenuFrame;
import net.vexor.client.imgui.ImGuiManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** Gemeinsame Buehne fuer Setup und Kristall: Hintergrund, Schrift, Knoepfe, Schalter. Mit Maus und Tastatur bedienbar. */
abstract class Stage extends Screen {
   static final int WHITE = 0xFFFFFFFF;
   static final int GREY = 0xFF9296A5;
   static final int DARK = 0xFF08090D;
   static final int CARD = 0xFF101525;
   static final int GOLD = 0xFFE3C27A;
   static final int GREEN = 0xFF4ADE80;
   protected final Screen parent;
   protected final MenuFrame c = new MenuFrame();
   protected ImDrawList dl;
   protected float w;
   protected float h;
   protected float s;
   protected float time;
   protected float dt;
   private final long openedAt = System.nanoTime();
   private final Map<String, Float> eased = new HashMap<>();
   private final List<String> order = new ArrayList<>();
   private List<String> lastOrder = List.of();
   private String focus = "";
   private boolean press;

   Stage(String title, Screen parent) {
      super(Component.literal(title));
      this.parent = parent;
   }

   abstract void draw(int accent, int second);

   /** Einfache Fassung mit normalen Minecraft-Knoepfen, falls die Vexor-Oberflaeche nicht laeuft. */
   abstract void plain();

   abstract boolean closable();

   @Override
   protected void init() {
      super.init();
      if (VkImGui.usable()) {
         ImGuiManager.getInstance().activate(this::render);
      } else {
         this.plain();
      }
   }

   private void render() {
      ImGuiIO io = ImGui.getIO();
      this.dl = ImGui.getForegroundDrawList();
      this.w = io.getDisplaySizeX();
      this.h = io.getDisplaySizeY();
      this.time = (System.nanoTime() - this.openedAt) / 1.0E9F;
      this.dt = Math.max(0.001F, io.getDeltaTime());
      // Passt immer ganz auf den Bildschirm, auch auf kleine Notebooks.
      this.s = Math.min(ImGuiManager.getInstance().uiScale(), Math.min(this.w / 1280.0F, this.h / 860.0F));
      this.c.begin(this.dl, this.dl, this.w, this.h, this.s, this.time, this.dt, io.getMousePosX(), io.getMousePosY(), this.time > 0.15F && ImGui.isMouseClicked(0));
      this.order.clear();
      Themes theme = this.theme();
      this.backdrop(theme.accent(), theme.second());
      this.draw(theme.accent(), theme.second());
      this.lastOrder = new ArrayList<>(this.order);
      this.press = false;
   }

   Themes theme() {
      return Themes.current();
   }

   private void backdrop(int accent, int second) {
      boolean world = Minecraft.getInstance().level != null;
      this.dl.addRectFilled(0.0F, 0.0F, this.w, this.h, col(DARK, world ? 0.94F : 1.0F));
      int clear = col(second, 0.0F);
      this.dl.addRectFilledMultiColor(0.0F, 0.0F, this.w * 0.62F, this.h * 0.8F, col(second, 0.20F), clear, clear, clear);
      clear = col(accent, 0.0F);
      this.dl.addRectFilledMultiColor(this.w * 0.35F, this.h * 0.2F, this.w, this.h, clear, clear, col(accent, 0.20F), clear);
      for (int i = 0; i < 34; i++) {
         float speed = 5.0F + i % 5 * 3.0F;
         float x = (i * 173.3F * this.s + (float)Math.sin(this.time * 0.2F + i) * 14.0F * this.s) % this.w;
         float y = this.h - (i * 97.7F * this.s + this.time * speed * this.s) % this.h;
         float a = 0.10F + 0.22F * (0.5F + 0.5F * (float)Math.sin(this.time * (0.5F + i % 4 * 0.2F) + i));
         this.dl.addCircleFilled(x, y, (1.0F + i % 3 * 0.6F) * this.s, col(i % 2 == 0 ? accent : second, a), 8);
      }
   }

   void glow(float x, float y, float r, int color, float alpha) {
      for (int i = 0; i < 18; i++) {
         this.dl.addCircleFilled(x, y, r * (1.0F - i / 18.0F), col(color, alpha / 18.0F), 48);
      }
   }

   static int col(int argb, float alpha) {
      return MenuFrame.col(argb, Math.max(0.0F, Math.min(1.0F, alpha)));
   }

   float ease(String id, float target, float speed) {
      float v = this.eased.getOrDefault(id, target > 0.5F && this.time < 0.1F ? target : 0.0F);
      v += (target - v) * Math.min(1.0F, this.dt * speed);
      this.eased.put(id, v);
      return v;
   }

   float intro(float delay) {
      float k = Math.max(0.0F, Math.min(1.0F, (this.time - delay) / 0.45F));
      return 1.0F - (1.0F - k) * (1.0F - k) * (1.0F - k);
   }

   // ---- Schrift: Groessen in Punkten bei 1080 Zeilen

   static ImFont big() {
      ImFont f = VexSpotify.bigFont;
      return f != null ? f : ImGuiManager.getInstance().menuItemFont();
   }

   static ImFont bold() {
      return ImGuiManager.getInstance().menuItemFont();
   }

   static ImFont body() {
      return ImGuiManager.getInstance().menuBodyFont();
   }

   float width(ImFont font, float size, String text) {
      return this.c.textWidth(font, text) * size * this.s / font.getFontSize();
   }

   void text(ImFont font, float size, float x, float y, int argb, float alpha, String text) {
      this.dl.addText(font, Math.max(8, Math.round(size * this.s)), Math.round(x), Math.round(y), col(argb, alpha), text);
   }

   void centred(ImFont font, float size, float cx, float y, int argb, float alpha, String text) {
      this.text(font, size, cx - this.width(font, size, text) * 0.5F, y, argb, alpha, text);
   }

   /** Mittiger Text mit Farbverlauf von Buchstabe zu Buchstabe. */
   void gradient(ImFont font, float size, float cx, float y, int from, int to, float alpha, String text) {
      float x = cx - this.width(font, size, text) * 0.5F;
      for (int i = 0; i < text.length(); i++) {
         String g = text.substring(i, i + 1);
         float k = 0.5F + 0.5F * (float)Math.sin(i * 0.28F - this.time * 1.1F);
         this.text(font, size, x, y, MenuFrame.mix(from, to, k), alpha, g);
         x += this.width(font, size, g);
      }
   }

   float wrapped(ImFont font, float size, float x, float y, float max, int argb, float alpha, String text) {
      StringBuilder line = new StringBuilder();
      for (String word : text.split(" ")) {
         String next = line.isEmpty() ? word : line + " " + word;
         if (!line.isEmpty() && this.width(font, size, next) > max) {
            this.text(font, size, x, y, argb, alpha, line.toString());
            y += size * 1.4F * this.s;
            line = new StringBuilder(word);
         } else {
            line = new StringBuilder(next);
         }
      }

      this.text(font, size, x, y, argb, alpha, line.toString());
      return y + size * 1.4F * this.s;
   }

   // ---- Bedienung

   boolean focused(String id) {
      return id.equals(this.focus);
   }

   /** Bedienbare Flaeche: true, wenn sie angeklickt oder mit Enter/Leertaste ausgeloest wurde. */
   boolean hit(String id, float x, float y, float width, float height) {
      this.order.add(id);
      boolean over = this.c.inside(x, y, width, height);
      this.ease(id, over || this.focused(id) ? 1.0F : 0.0F, 14.0F);
      if (over) {
         ImGui.setMouseCursor(7);
      }

      return over && this.c.clicked() || this.press && this.focused(id);
   }

   float hover(String id) {
      return this.eased.getOrDefault(id, 0.0F);
   }

   boolean button(String id, float x, float y, float width, float height, String label, float size, int from, int to, boolean strong, float a) {
      boolean hit = a > 0.6F && this.hit(id, x, y, width, height);
      float k = this.hover(id);
      float r = Math.min(height * 0.5F, 14.0F * this.s);
      if (strong) {
         for (int i = 3; i >= 1; i--) {
            float g = i * 5.0F * this.s * (0.7F + 0.6F * k);
            this.dl.addRectFilled(x - g, y - g, x + width + g, y + height + g, col(from, 0.05F * a), r + g);
         }

         this.dl.addRectFilled(x, y, x + width, y + height, col(MenuFrame.mix(from, WHITE, 0.12F * k), a), r);
         this.dl.addRectFilled(x + width * 0.5F, y, x + width, y + height, col(MenuFrame.mix(to, WHITE, 0.12F * k), a), r, 0xA0);
         this.dl.addRectFilledMultiColor(x + r, y, x + width - r, y + height, col(MenuFrame.mix(from, WHITE, 0.12F * k), a), col(MenuFrame.mix(to, WHITE, 0.12F * k), a),
            col(MenuFrame.mix(to, WHITE, 0.12F * k), a), col(MenuFrame.mix(from, WHITE, 0.12F * k), a));
      } else {
         this.dl.addRectFilled(x, y, x + width, y + height, col(WHITE, (0.045F + 0.06F * k) * a), r);
         this.dl.addRect(x, y, x + width, y + height, col(MenuFrame.mix(WHITE, from, k), (0.14F + 0.5F * k) * a), r, 0, Math.max(1.0F, this.s));
      }

      this.ring(id, x, y, width, height, r, a);
      this.centred(bold(), size, x + width * 0.5F, y + (height - size * this.s) * 0.5F, WHITE, a, label);
      return hit;
   }

   void ring(String id, float x, float y, float width, float height, float r, float a) {
      if (this.focused(id)) {
         float g = 4.0F * this.s;
         this.dl.addRect(x - g, y - g, x + width + g, y + height + g, col(WHITE, 0.85F * a), r + g, 0, 2.0F * this.s);
      }
   }

   void toggle(String id, float x, float y, boolean on, int from, int to, float a) {
      float k = this.ease(id + "#on", on ? 1.0F : 0.0F, 13.0F);
      float tw = 58.0F * this.s;
      float th = 30.0F * this.s;
      this.dl.addRectFilled(x, y, x + tw, y + th, col(MenuFrame.mix(0xFF2A3044, MenuFrame.mix(from, to, 0.35F), k), a), th * 0.5F);
      if (k > 0.02F) {
         this.dl.addRect(x - 3.0F * this.s, y - 3.0F * this.s, x + tw + 3.0F * this.s, y + th + 3.0F * this.s, col(from, 0.30F * k * a), th * 0.6F, 0, 2.0F * this.s);
      }

      float kr = 11.0F * this.s;
      this.dl.addCircleFilled(x + th * 0.5F + (tw - th) * k, y + th * 0.5F, kr, col(WHITE, a), 24);
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if (!VkImGui.usable()) {
         return super.keyPressed(event);
      }

      int key = Keys.key(event);
      if (key == 256) {
         if (this.closable()) {
            this.onClose();
         }

         return true;
      }

      if (key == 257 || key == 335 || key == 32) {
         this.press = !this.focus.isEmpty();
         return true;
      }

      boolean back = key == 263 || key == 265 || key == 258 && (Keys.modifiers(event) & 1) != 0;
      if (back || key == 258 || key == 262 || key == 264) {
         int n = this.lastOrder.size();
         if (n > 0) {
            int at = this.lastOrder.indexOf(this.focus);
            this.focus = this.lastOrder.get(at < 0 ? back ? n - 1 : 0 : Math.floorMod(at + (back ? -1 : 1), n));
         }

         return true;
      }

      return true;
   }

   @Override
   public void onClose() {
      com.vexor.compat.Compat.setScreen(Minecraft.getInstance(), this.parent);
   }

   @Override
   public void removed() {
      super.removed();
      ImGuiManager.getInstance().deactivate();
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      if (!VkImGui.usable()) {
         graphics.fill(0, 0, this.width, this.height, DARK);
      }
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      if (VkImGui.usable()) {
         ImGuiManager.getInstance().requestCursor(graphics);
      } else {
         super.extractRenderState(graphics, mouseX, mouseY, partialTick);
      }
   }

   @Override
   public boolean shouldCloseOnEsc() {
      return this.closable();
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
