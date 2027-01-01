package com.vexor.phone.apps;

import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.PhoneApps;
import com.vexor.phone.cam.Shots;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Tx;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryUtil;

/** Holt Bilder vom PC auf das Handy: ueber das Dateifenster des Systems oder mit der Maus ins Spiel gezogen. */
public final class Pick {
   private static final Set<String> KINDS = Set.of("png", "jpg", "jpeg", "jfif", "webp", "bmp", "gif", "tif", "tiff", "heic", "heif", "avif");
   private static final long MOST = 200_000_000L;
   private static final int MANY = 10;
   /** Bleibt fuer immer bestehen: Der Faden des Systems steckt noch darin, wenn die Antwort schon da ist. */
   private static final SDL_DialogFileCallback ANSWER = SDL_DialogFileCallback.create(Pick::answered);
   /** Wer auf das offene Dateifenster wartet; sonst null. */
   private static Consumer<Path> waiting;
   private static SDL_DialogFileFilter.Buffer filter;
   private static ByteBuffer name;
   private static ByteBuffer kinds;

   private Pick() {
   }

   /** Oeffnet das Dateifenster; das Spiel laeuft dahinter weiter. */
   public static void choose(Consumer<Path> to) {
      if (waiting != null) {
         Phone.os.ui.toast(Tx.t("The file window is already open.", "Das Dateifenster ist schon offen."));
         return;
      }

      waiting = to;
      Path start = Path.of(System.getProperty("user.home", "."), "Pictures");
      name = MemoryUtil.memUTF8(Tx.t("Pictures", "Bilder"));
      kinds = MemoryUtil.memUTF8(String.join(";", KINDS));
      filter = SDL_DialogFileFilter.calloc(1);
      filter.get(0).set(name, kinds);
      var window = Minecraft.getInstance().getWindow();
      // Im echten Vollbild verkleinert sich das Spiel beim Fensterwechsel und naehme ein eigenes Kind mit.
      long parent = window.isExclusiveFullscreen() ? 0L : window.handle();
      SDLDialog.SDL_ShowOpenFileDialog(ANSWER, 0L, parent, filter, Files.isDirectory(start) ? start.toString() : null, false);
   }

   /** Kommt auf einem fremden Faden an: nur den Pfad abschreiben, alles andere macht das Spiel. */
   private static void answered(long user, long list, int chosen) {
      long first = list == 0L ? 0L : MemoryUtil.memGetAddress(list);
      String path = first == 0L ? null : MemoryUtil.memUTF8(first);
      Minecraft.getInstance().execute(() -> finish(path, list == 0L));
   }

   private static void finish(String path, boolean broken) {
      Consumer<Path> to = waiting;
      if (to == null) {
         return;
      }

      waiting = null;
      filter.free();
      MemoryUtil.memFree(name);
      MemoryUtil.memFree(kinds);
      if (broken) {
         Phone.os.ui.toast(Tx.t("The file window could not be opened.", "Das Dateifenster ging nicht auf."));
      } else if (path != null) {
         try {
            Path file = Path.of(path);
            if (picture(file)) {
               to.accept(file);
            }
         } catch (InvalidPathException e) {
            Data.LOG.warn("[Vexor] Handy: seltsamer Pfad: {}", e.getReason());
         }
      }
   }

   /** Ist das ein Bild, mit dem man etwas anfangen kann? Sonst sagt es gleich, warum nicht. */
   private static boolean picture(Path file) {
      String n = file.getFileName() == null ? "" : file.getFileName().toString().toLowerCase(Locale.ROOT);
      if (!KINDS.contains(n.substring(n.lastIndexOf('.') + 1))) {
         Phone.os.ui.toast(Tx.t("This is not a picture.", "Das ist kein Bild."));
         return false;
      }

      try {
         if (Files.size(file) > MOST) {
            Phone.os.ui.toast(Tx.t("This picture is too large.", "Dieses Bild ist zu groß."));
            return false;
         }
      } catch (IOException e) {
         Phone.os.ui.toast(Tx.t("This file cannot be read.", "Diese Datei lässt sich nicht lesen."));
         return false;
      }

      return true;
   }

   /** Was von diesen Dateien ein Bild ist, hoechstens zehn. */
   static List<Path> pictures(List<Path> files) {
      List<Path> good = new ArrayList<>();
      for (Path f : files) {
         if (good.size() < MANY && picture(f)) {
            good.add(f);
         }
      }

      return good;
   }

   /** Jemand hat Dateien auf das Spiel gezogen, und die offene App weiss nichts damit anzufangen. */
   public static void offer(List<Path> files) {
      List<Path> good = pictures(files);
      if (good.isEmpty()) {
         return;
      }

      if (good.size() > 1) {
         Phone.os.ask(
            Modal.sheet(good.size() + Tx.t(" pictures", " Bilder"))
               .add(Tx.t("Save to Photos", "In „Fotos“ sichern"), Icon.IMAGE, false, () -> Shots.keep(good))
         );
         return;
      }

      Path file = good.get(0);
      Modal m = Modal.sheet(Tx.t("What do you want to do with this picture?", "Was möchtest du mit dem Bild machen?"))
         .add(Tx.t("Use as wallpaper", "Als Hintergrund"), Icon.WALL, false, () -> PhoneApps.SETTINGS.wallpaper(file))
         .add(Tx.t("Save to Photos", "In „Fotos“ sichern"), Icon.IMAGE, false, () -> Shots.keep(good));
      for (PhotosApp.Target t : PhotosApp.TARGETS) {
         if (Phone.os.has(Phone.os.app(t.app()))) {
            m.add(Tx.t(t.english(), t.german()), t.icon(), false, () -> t.send().accept(file));
         }
      }

      Phone.os.ask(m);
   }
}
