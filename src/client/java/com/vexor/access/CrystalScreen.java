package com.vexor.access;

import com.vexor.compat.Compat;
import net.vexor.client.gui.mainmenu.MenuFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Der versteckte Kristall im Free-Client (1 zu 50 auf VIP+, ein Versuch pro Person) und die Tageskiste im VIP+-Menue. Gewuerfelt wird nur auf
 * dem Server, hier wird das Ergebnis gezeigt.
 */
public final class CrystalScreen extends Stage {
   private final boolean chest;
   private Access.Result result;
   private boolean waiting;
   private float startedAt;
   private float shownAt;

   public CrystalScreen(Screen parent, boolean chest) {
      super(chest ? "Daily Chest" : "Vexor Crystal", parent);
      this.chest = chest;
   }

   @Override
   boolean closable() {
      return !this.waiting;
   }

   private void open() {
      if (!this.waiting && (this.result == null || !this.result.ok())) {
         this.waiting = true;
         this.result = null;
         this.startedAt = this.time;
         if (this.chest) {
            Access.openChest(this::done);
         } else {
            Access.openEgg(this::done);
         }
      }
   }

   private void done(Access.Result r) {
      this.waiting = false;
      this.result = r;
      this.shownAt = this.time;
      if (!com.vexor.vk.VkImGui.usable() && Compat.screen(Minecraft.getInstance()) == this) {
         this.rebuildWidgets();
      }
   }

   @Override
   void draw(int accent, int second) {
      float cx = this.w * 0.5F;
      float cy = this.h * 0.40F;
      // Mindestens 1,6 Sekunden Spannung, auch wenn der Server sofort antwortet.
      boolean reveal = this.result != null && (!this.result.ok() || this.time - this.startedAt > 1.6F);
      boolean won = reveal && this.result.won();
      float shake = this.waiting || this.result != null && !reveal ? (float)Math.sin(this.time * 46.0F) * 7.0F * this.s * Math.min(1.0F, this.time - this.startedAt) : 0.0F;
      float pulse = 0.5F + 0.5F * (float)Math.sin(this.time * 2.1F);
      int main = won ? GOLD : accent;
      this.glow(cx, cy, 300.0F * this.s * (1.0F + 0.08F * pulse), main, 0.35F);
      if (reveal && this.result.ok()) {
         this.shards(cx, cy, main, second, this.time - Math.max(this.shownAt, this.startedAt + 1.6F));
      }

      if (!(reveal && this.result.ok())) {
         this.crystal(cx + shake, cy + (float)Math.sin(this.time * 1.3F) * 8.0F * this.s, 130.0F * this.s, main, second);
      }

      float y = cy + 190.0F * this.s;
      String title;
      String text;
      if (reveal && this.result.ok() && this.chest) {
         title = !this.result.ready() ? "COME BACK LATER" : won ? "JACKPOT" : "EMPTY THIS TIME";
         text = !this.result.ready() ? "Your next chest is ready in " + clock(this.result.waitSec()) + "."
            : won ? "You won the admin prize. The owner has been told and will contact you on Discord." : "One in 1000 wins. Your next chest is ready in 24 hours.";
      } else if (reveal && this.result.ok()) {
         title = won ? "YOU WON VIP+" : "NOT THIS TIME";
         text = won ? this.result.granted() ? "The role is already on your Discord account. The client unlocks it in a moment."
               : "Your win is saved. The role follows as soon as the bot can hand it out."
            : "The crystal was empty. One in 50 wins, and everyone gets one try.";
      } else if (reveal) {
         title = "HOLD ON";
         text = this.result.text();
      } else if (this.waiting || this.result != null) {
         title = this.chest ? "OPENING..." : "SOMETHING IS MOVING...";
         text = "";
      } else if (this.chest) {
         title = "DAILY CHEST";
         text = "Open it once every 24 hours. One in 1000 wins the admin prize.";
      } else {
         title = "YOU FOUND THE CRYSTAL";
         text = Access.signedIn() ? "One in 50 hides VIP+. You can open exactly one, ever." : "One in 50 hides VIP+. Connect Discord first, so the prize can reach you.";
      }

      this.gradient(big(), 46.0F, cx, y, won ? GOLD : accent, won ? WHITE : second, this.intro(0.1F), title);
      this.centred(body(), 19.0F, cx, y + 70.0F * this.s, 0xFFC9CCDA, this.intro(0.18F), text);
      float by = y + 122.0F * this.s;
      if (this.waiting || this.result != null && !reveal) {
         return;
      }

      float a = this.intro(0.25F);
      boolean done = this.result != null && (this.result.ok() || !this.result.ready());
      if (!done) {
         boolean link = !Access.signedIn();
         if (this.button("open", cx - 170.0F * this.s, by, 340.0F * this.s, 58.0F * this.s, link ? "CONNECT DISCORD" : this.result != null ? "TRY AGAIN" : this.chest ? "OPEN CHEST" : "OPEN CRYSTAL", 24.0F,
            accent, second, true, a)) {
            if (link) {
               Compat.setScreen(Minecraft.getInstance(), new SetupScreen(this.parent));
               Access.connect();
            } else {
               this.open();
            }
         }

         by += 76.0F * this.s;
      }

      if (this.button("close", cx - 110.0F * this.s, by, 220.0F * this.s, 46.0F * this.s, "CLOSE", 19.0F, accent, second, false, a)) {
         this.onClose();
      }
   }

   private static String clock(long sec) {
      long min = Math.max(1L, (sec + 59L) / 60L);
      return min >= 60L ? min / 60L + " h " + min % 60L + " min" : min + " min";
   }

   private void crystal(float x, float y, float r, int accent, int second) {
      float t = this.time * 0.7F;
      int n = 6;
      float topY = y - r;
      float botY = y + r;
      for (int pass = 0; pass < 2; pass++) {
         for (int i = 0; i < n; i++) {
            double a0 = t + i * Math.PI * 2.0 / n;
            double a1 = t + (i + 1) * Math.PI * 2.0 / n;
            float z = (float)Math.sin((a0 + a1) * 0.5);
            if (z > 0.0F != (pass == 1)) {
               continue;
            }

            float x0 = x + (float)Math.cos(a0) * r * 0.62F;
            float x1 = x + (float)Math.cos(a1) * r * 0.62F;
            float y0 = y + (float)Math.sin(a0) * r * 0.14F;
            float y1 = y + (float)Math.sin(a1) * r * 0.14F;
            float light = 0.5F + 0.5F * (float)Math.cos((a0 + a1) * 0.5 + 0.8);
            int c0 = MenuFrame.mix(second, WHITE, 0.55F * light);
            int c1 = MenuFrame.mix(accent, 0xFF120C22, 0.55F * (1.0F - light));
            float alpha = pass == 0 ? 0.35F : 0.88F;
            this.dl.addTriangleFilled(x0, y0, x1, y1, x, topY, col(c0, alpha));
            this.dl.addTriangleFilled(x0, y0, x1, y1, x, botY, col(c1, alpha));
            if (pass == 1) {
               this.dl.addLine(x0, y0, x, topY, col(WHITE, 0.35F), 1.4F * this.s);
               this.dl.addLine(x0, y0, x, botY, col(WHITE, 0.2F), 1.4F * this.s);
               this.dl.addLine(x0, y0, x1, y1, col(WHITE, 0.4F), 1.4F * this.s);
            }
         }
      }
   }

   private void shards(float x, float y, int accent, int second, float t) {
      if (t < 0.0F) {
         return;
      }

      float flash = Math.max(0.0F, 1.0F - t * 2.6F);
      this.dl.addCircleFilled(x, y, (40.0F + t * 900.0F) * this.s, col(WHITE, 0.5F * flash), 64);
      for (int i = 0; i < 60; i++) {
         double a = i * 2.399963;
         float speed = 120.0F + i * 37 % 260;
         float d = speed * (1.0F - (float)Math.exp(-t * 1.9F)) * this.s;
         float px = x + (float)Math.cos(a) * d;
         float py = y + (float)Math.sin(a) * d * 0.75F + 26.0F * t * t * this.s;
         float fade = Math.max(0.0F, 1.0F - t / (2.2F + i % 5 * 0.5F));
         float r = (3.0F + i % 4 * 2.0F) * this.s;
         double b = a + t * (2.0 + i % 3);
         float dx = (float)Math.cos(b) * r;
         float dy = (float)Math.sin(b) * r;
         this.dl.addTriangleFilled(px + dx, py + dy, px - dy, py + dx, px - dx * 0.6F, py - dy * 0.6F, col(i % 3 == 0 ? WHITE : i % 2 == 0 ? accent : second, fade));
      }
   }

   @Override
   void plain() {
      int x = this.width / 2 - 100;
      int y = this.height / 2;
      String text = this.result == null ? this.chest ? "Daily chest: 1 in 1000" : "Vexor crystal: 1 in 50 hides VIP+"
         : !this.result.ok() ? this.result.text() : this.result.won() ? "You won!" : this.result.ready() ? "Empty this time." : "Next chest in " + clock(this.result.waitSec());
      this.addRenderableWidget(new net.minecraft.client.gui.components.StringWidget(0, y - 30, this.width, 12, Component.literal(text), this.font));
      Button open = Button.builder(Component.literal("Open"), b -> {
         b.active = false;
         this.open();
      }).bounds(x, y, 200, 20).build();
      open.active = Access.signedIn() && (this.result == null || !this.result.ok());
      this.addRenderableWidget(open);
      this.addRenderableWidget(Button.builder(Component.literal("Close"), b -> this.onClose()).bounds(x, y + 26, 200, 20).build());
   }
}
