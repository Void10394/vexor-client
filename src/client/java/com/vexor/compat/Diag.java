package com.vexor.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Diag {
   private static final Set<String> DONE = ConcurrentHashMap.newKeySet();
   private static final Pattern METHOD = Pattern.compile("'(?:\\S+ )?([\\w.$]+)\\.(\\w+)\\(");
   private static final Pattern FIELD = Pattern.compile("Class ([\\w.$]+) does not have member field '(?:\\S+ )?(\\w+)'");
   private static final Set<String> HITS = ConcurrentHashMap.newKeySet();

   private Diag() {
   }

   public static void report(Throwable error, String where) {
      if (Q.DEBUG) {
         try {
            describe(error);
         } catch (Throwable ignored) {
         }
      }

      Guard.report(error, where);
   }

   private static void describe(Throwable error) {
      String message = error.getMessage();
      if (message == null) {
         return;
      }

      String owner = null;
      String member = null;
      boolean field = false;
      if (error instanceof NoSuchMethodError) {
         Matcher m = METHOD.matcher(message);
         if (m.find()) {
            owner = m.group(1);
            member = m.group(2);
         }
      } else if (error instanceof NoSuchFieldError) {
         Matcher m = FIELD.matcher(message);
         if (m.find()) {
            owner = m.group(1);
            member = m.group(2);
            field = true;
         }
      }

      if (owner == null || !DONE.add(owner + "#" + member)) {
         return;
      }

      try {
         Class<?> type = Class.forName(owner, false, Diag.class.getClassLoader());
         StringBuilder found = new StringBuilder();
         if (field) {
            for (Field f : type.getDeclaredFields()) {
               found.append(f.getType().getSimpleName()).append(' ').append(f.getName()).append("; ");
            }
         } else {
            for (Method m : type.getDeclaredMethods()) {
               if (m.getName().equals(member)) {
                  found.append(m.toGenericString()).append(" | ");
               }
            }

            if (found.isEmpty()) {
               int shown = 0;

               for (Method m : type.getDeclaredMethods()) {
                  if (shown++ > 80) {
                     break;
                  }

                  found.append(m.getName()).append(' ');
               }
            }
         }

         Q.p("[Vexor 26.3] API " + owner + (field ? " Felder: " : " Methoden '" + member + "': ") + found);
      } catch (Throwable e) {
         Q.p("[Vexor 26.3] API " + owner + " nicht lesbar: " + e);
      }
   }

   /** Wird aus sehr heissen Mixins gerufen (Bloecke, Entities, Pakete). Ohne Debug-Datei kostet es nichts. */
   public static void hit(String hook) {
      if (Q.DEBUG && HITS.add(hook)) {
         Q.p("[Vexor 26.3] Hook aktiv: " + hook);
      }
   }
}
