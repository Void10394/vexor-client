package com.vexor.compat;

import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDLError;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryUtil;

/**
 * Datei-Fenster fuer Profile und Hintergrundbilder.
 *
 * Bis 26.2 kamen sie von TinyFileDialogs, das nicht mehr zum Spiel gehoert. Diese Klasse bietet dieselben beiden Aufrufe
 * ueber SDL an, tools/GlRedirect lenkt sie beim Bauen hierher um. Wie vorher warten sie, bis das Fenster zu ist, und
 * duerfen deshalb nie auf dem Render-Thread laufen.
 */
public final class FileDialogBridge {
   /** Lebt fuer immer: SDL meldet sich aus einem eigenen Thread, der Rueckruf darf nie vorher verschwinden. */
   private static final SDL_DialogFileCallback ANSWER = SDL_DialogFileCallback.create(FileDialogBridge::answered);
   private static volatile CompletableFuture<String> waiting;

   private FileDialogBridge() {
   }

   public static String tinyfd_openFileDialog(CharSequence title, CharSequence start, PointerBuffer patterns, CharSequence description, boolean many) {
      return ask(start, patterns, description, false);
   }

   public static String tinyfd_saveFileDialog(CharSequence title, CharSequence start, PointerBuffer patterns, CharSequence description) {
      return ask(start, patterns, description, true);
   }

   /** Der gewaehlte Pfad oder null, wenn abgebrochen wurde. */
   private static synchronized String ask(CharSequence start, PointerBuffer patterns, CharSequence description, boolean save) {
      if (Minecraft.getInstance().isSameThread()) {
         throw new IllegalStateException("Datei-Fenster vom Render-Thread aus wuerde das Spiel anhalten");
      }

      // Muss gueltig bleiben, bis das Fenster zu ist.
      ByteBuffer name = MemoryUtil.memUTF8(description);
      ByteBuffer extensions = MemoryUtil.memUTF8(extensions(patterns));
      SDL_DialogFileFilter.Buffer filters = SDL_DialogFileFilter.calloc(1);
      filters.get(0).name(name).pattern(extensions);
      CompletableFuture<String> answer = new CompletableFuture<>();
      waiting = answer;

      try {
         Minecraft.getInstance().execute(() -> {
            try {
               // Ohne Elternfenster: sonst verschwindet der Dialog mit, sobald sich das Spiel im Vollbild minimiert.
               if (save) {
                  SDLDialog.SDL_ShowSaveFileDialog(ANSWER, 0L, 0L, filters, start);
               } else {
                  SDLDialog.SDL_ShowOpenFileDialog(ANSWER, 0L, 0L, filters, start, false);
               }
            } catch (Throwable failure) {
               answer.completeExceptionally(failure);
            }
         });
         return answer.join();
      } finally {
         waiting = null;
         filters.free();
         MemoryUtil.memFree(extensions);
         MemoryUtil.memFree(name);
      }
   }

   /** Aus "*.png", "*.jpg" wird "png;jpg", so erwartet es SDL. */
   private static String extensions(PointerBuffer patterns) {
      StringBuilder all = new StringBuilder();

      for (int i = patterns.position(); i < patterns.limit(); i++) {
         String pattern = MemoryUtil.memUTF8(patterns.get(i));
         all.append(all.isEmpty() ? "" : ";").append(pattern.startsWith("*.") ? pattern.substring(2) : pattern);
      }

      return all.isEmpty() ? "*" : all.toString();
   }

   private static void answered(long userdata, long files, int filter) {
      CompletableFuture<String> answer = waiting;
      if (answer == null) {
         return;
      }

      if (files == MemoryUtil.NULL) {
         answer.completeExceptionally(new IllegalStateException("SDL: " + SDLError.SDL_GetError()));
         return;
      }

      long first = MemoryUtil.memGetAddress(files);
      answer.complete(first == MemoryUtil.NULL ? null : MemoryUtil.memUTF8(first));
   }
}
