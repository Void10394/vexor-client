package com.vexor.phone;

import com.vexor.phone.apps.Pick;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.ui.Field;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Vector3f;

/** Nimmt Maus und Tastatur fuer das Handy entgegen. Zu sehen ist hier nichts, das Handy zeichnet sich selbst. */
public final class PhoneScreen extends Screen {
   private static final int ESCAPE = 41;
   private static final int ENTER = 40;
   private static final int KEYPAD_ENTER = 88;
   private static final int BACKSPACE = 42;
   private static final int TAB = 43;
   private static final int DELETE = 76;
   private static final int LEFT = 80;
   private static final int RIGHT = 79;
   private static final int UP = 82;
   private static final int DOWN = 81;
   private static final int HOME = 74;
   private static final int END = 77;
   private static final int A = 4;
   private static final int C = 6;
   private static final int V = 25;
   private static final int X = 27;
   private boolean pressed;
   private boolean writing;
   private float lastX = 195.0F;
   private float lastY = 422.0F;

   PhoneScreen() {
      super(Component.literal("Vexor Phone"));
   }

   private static Ui ui() {
      return Phone.os.ui;
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
      // Text gehoert nur dann dem Handy, wenn ein Feld offen ist oder auf einer Webseite geschrieben wird.
      boolean want = ui().writing();
      if (want != this.writing) {
         this.writing = want;
         this.minecraft.textInputManager().onTextInputFocusChange(this, want);
      }
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
      // Kein Abdunkeln, kein Weichzeichnen: das Spiel laeuft sichtbar weiter.
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public boolean shouldCloseOnEsc() {
      return false;
   }

   @Override
   public void removed() {
      this.minecraft.textInputManager().stopTextInput(this);
      this.writing = false;
      Phone.screenGone();
   }

   // ------------------------------------------------------------ Maus

   /** @return true, wenn die Stelle auf dem Handy liegt; danach stehen die Punkte in lastX/lastY */
   private boolean aim(double x, double y) {
      float nx = (float)(x / Math.max(1, this.width)) * 2.0F - 1.0F;
      float ny = 1.0F - (float)(y / Math.max(1, this.height)) * 2.0F;
      Phone.view().mouse(nx, ny);
      Vector3f hit = Phone.view().hit(nx, ny);
      if (hit == null) {
         return false;
      }

      this.lastX = hit.x;
      this.lastY = hit.y;
      return true;
   }

   @Override
   public void mouseMoved(double x, double y) {
      this.aim(x, y);
      ui().move(this.lastX, this.lastY);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
      boolean on = this.aim(event.x(), event.y());
      if (event.button() == 3) {
         Phone.os.back();
         return true;
      }

      if (event.button() != 1) {
         return true;
      }

      if (!on) {
         // Neben das Handy geklickt: in der Hand behalten und weiterspielen.
         Phone.hold();
         return true;
      }

      this.pressed = true;
      ui().press(this.lastX, this.lastY);
      return true;
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      this.aim(event.x(), event.y());
      ui().move(this.lastX, this.lastY);
      return true;
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent event) {
      if (this.pressed && event.button() == 1) {
         this.pressed = false;
         this.aim(event.x(), event.y());
         ui().release(this.lastX, this.lastY);
      }

      return true;
   }

   @Override
   public boolean mouseScrolled(double x, double y, double sx, double sy) {
      if (this.aim(x, y)) {
         Phone.os.wheel((float)sy);
      }

      return true;
   }

   /** Bilder lassen sich aus jedem Ordner einfach ins Spiel ziehen. */
   @Override
   public void onFilesDrop(List<Path> files) {
      if (Phone.os.settingUp()) {
         ui().toast(Tx.t("Finish setting up your phone first.", "Richte zuerst dein Handy fertig ein."));
      } else if (!files.isEmpty() && !Phone.os.drop(files)) {
         Pick.offer(files);
      }
   }

   // ------------------------------------------------------------ Tastatur

   @Override
   public boolean keyPressed(KeyEvent event) {
      int key = event.key();
      Field f = ui().focus();
      if (key == ESCAPE) {
         Phone.putAway();
         return true;
      }

      if (f != null) {
         this.write(f, event, key);
         return true;
      }

      Ui.Typist t = ui().typist();
      if (t != null && t.writing()) {
         this.hand(t, event, true);
         return true;
      }

      int way = Phone.page(event);
      if (way != 0) {
         Phone.os.page(way, Phone.again());
         return true;
      }

      if (Phone.keyOpen().matches(event)) {
         if (event.hasShiftDown() && Phone.keyHold().isUnbound()) {
            Phone.hold();
         } else {
            Phone.putAway();
         }

         return true;
      }

      if (Phone.keyHold().matches(event)) {
         Phone.hold();
         return true;
      }

      // Eine gehaltene Taste wiederholt sich nur auf Webseiten; in den Apps und Spielen zaehlt das erste Druecken.
      if (t != null && this.hand(t, event, true) || Phone.again() || Phone.os.key(key, true)) {
         return true;
      }

      if (key == BACKSPACE) {
         Phone.os.back();
      }

      return true;
   }

   @Override
   public boolean keyReleased(KeyEvent event) {
      Ui.Typist t = ui().typist();
      return t != null && this.hand(t, event, false) || ui().focus() == null && Phone.os.key(event.key(), false);
   }

   /** Gibt die Taste an die Webseite weiter. */
   private boolean hand(Ui.Typist t, KeyEvent event, boolean down) {
      boolean again = down && Phone.again();
      if (event.isPaste()) {
         if (down && !again) {
            t.paste(this.minecraft.keyboardHandler.getClipboard());
         }

         return true;
      }

      int mods = (event.hasAltDown() ? 1 : 0) | (event.hasControlDown() ? 2 : 0) | (event.hasShiftDown() ? 8 : 0);
      return t.key(event.key(), event.shortcutKey(), mods, down, again);
   }

   private void write(Field f, KeyEvent event, int key) {
      boolean ctrl = event.hasControlDown();
      Minecraft mc = this.minecraft;
      switch (key) {
         case ENTER, KEYPAD_ENTER -> {
            if (event.hasShiftDown()) {
               f.insert("\n");
            } else if (!Phone.again()) {
               ui().enter();
            }
         }
         case TAB -> {
            if (f.next != null) {
               ui().focus(f.next);
            }
         }
         case UP -> f.line(-1);
         case DOWN -> f.line(1);
         case BACKSPACE -> f.backspace(ctrl);
         case DELETE -> f.delete();
         case LEFT -> f.move(-1, ctrl);
         case RIGHT -> f.move(1, ctrl);
         case HOME -> f.caret(0);
         case END -> f.caret(f.text().length());
         default -> {
            if (event.isSelectAll()) {
               f.selectAll();
            } else if (event.isPaste()) {
               ui().paste(mc.keyboardHandler.getClipboard());
            } else if ((event.isCopy() || event.isCut()) && !f.secret && f.all()) {
               mc.keyboardHandler.setClipboard(f.text());
               if (event.isCut()) {
                  f.set("");
               }
            }

            return;
         }
      }

      Sounds.play(Sounds.KEY);
   }

   @Override
   public boolean charTyped(CharacterEvent event) {
      if (ui().focus() != null) {
         ui().typed(event.codepoint());
         Sounds.play(Sounds.KEY);
         return true;
      }

      Ui.Typist t = ui().typist();
      if (t != null && t.writing()) {
         t.type(event.codepoint());
         return true;
      }

      return false;
   }
}
