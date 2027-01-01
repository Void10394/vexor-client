package com.vexor.phone.ui;

import com.vexor.phone.gfx.Tex;
import java.util.function.Supplier;

/** Eine Mitteilung: kurz oben eingeblendet, danach auf Sperrbildschirm und in der Liste. */
public final class Note {
   public final String app;
   /** Gleiche Quelle ersetzt die alte Mitteilung, zum Beispiel ein Chat. */
   public final String key;
   public final String title;
   public final String text;
   public final long at = System.currentTimeMillis();
   /** Gesicht des Absenders oder null. */
   public final Supplier<Tex> face;
   public final Runnable open;
   /** Bleibt eingeblendet, bis jemand sie wegnimmt (klingelnder Anruf). */
   public boolean sticky;
   /** Annehmen und Ablehnen direkt auf der Karte; null = keine Knoepfe. */
   public Runnable yes;
   public Runnable no;

   public Note(String app, String key, String title, String text, Supplier<Tex> face, Runnable open) {
      this.app = app;
      this.key = key;
      this.title = title;
      this.text = text;
      this.face = face;
      this.open = open;
   }
}
