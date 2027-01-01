package com.vexor.phone.ui;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Texte in Deutsch und Englisch, dazu Uhrzeit und Datum in der passenden Schreibweise. */
public final class Tx {
   private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
   public static boolean german;

   private Tx() {
   }

   public static String t(String english, String german) {
      return Tx.german ? german : english;
   }

   public static Locale locale() {
      return german ? Locale.GERMAN : Locale.ENGLISH;
   }

   public static String clock() {
      return LocalDateTime.now().format(TIME);
   }

   public static String today() {
      return LocalDate.now().format(DateTimeFormatter.ofPattern(german ? "EEEE, d. MMMM" : "EEEE, MMMM d", locale()));
   }

   public static String weekday() {
      return LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE", locale()));
   }

   public static String day() {
      return Integer.toString(LocalDate.now().getDayOfMonth());
   }

   public static String month() {
      return LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM yyyy", locale()));
   }

   public static String week() {
      return t("Week ", "Woche ") + LocalDate.now().get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR);
   }

   /** Nur die Uhrzeit. */
   public static String time(long millis) {
      return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault()).format(TIME);
   }

   /** Zwischenzeile in einem Gespraech: "14:05", "Gestern 14:05", "3. Dez. 14:05". */
   public static String moment(long millis) {
      String day = when(millis);
      String time = time(millis);
      return day.equals(time) ? time : day + " " + time;
   }

   /** Ganzes Datum, zum Beispiel "dabei seit". */
   public static String date(long millis) {
      return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(german ? "d. MMMM yyyy" : "MMMM d, yyyy", locale()));
   }

   /** Heute die Uhrzeit, sonst das Datum. */
   public static String when(long millis) {
      if (millis <= 0L) {
         return "";
      }

      LocalDateTime at = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault());
      LocalDate today = LocalDate.now();
      if (at.toLocalDate().equals(today)) {
         return at.format(TIME);
      }

      return at.toLocalDate().equals(today.minusDays(1L))
         ? t("Yesterday", "Gestern")
         : at.format(DateTimeFormatter.ofPattern(german ? "d. MMM" : "MMM d", locale()));
   }

   /** "vor 5 Min." */
   public static String ago(long millis) {
      long sec = Math.max(0L, (System.currentTimeMillis() - millis) / 1000L);
      if (sec < 60L) {
         return t("now", "jetzt");
      }

      if (sec < 3600L) {
         return sec / 60L + t("m", " Min.");
      }

      return sec < 86400L ? sec / 3600L + t("h", " Std.") : sec / 86400L + t("d", sec < 172800L ? " Tag" : " Tage");
   }

   public static String duration(long seconds) {
      return seconds >= 3600L
         ? String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600L, seconds / 60L % 60L, seconds % 60L)
         : String.format(Locale.ROOT, "%d:%02d", seconds / 60L, seconds % 60L);
   }

   /** 1234 -> 1.2K, passend zu Zaehlern unter Beitraegen. */
   public static String count(long n) {
      if (n < 1000L) {
         return Long.toString(n);
      }

      return n < 1000000L
         ? String.format(Locale.ROOT, n < 10000L ? "%.1fK" : "%.0fK", n / 1000.0)
         : String.format(Locale.ROOT, "%.1fM", n / 1000000.0);
   }

   public static String number(long n) {
      return String.format(locale(), "%,d", n);
   }
}
