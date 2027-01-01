package com.vexor.brain;

import java.lang.Thread.UncaughtExceptionHandler;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public final class BrainCore {
   static final Pattern NAME = Pattern.compile("^[A-Za-z0-9_]{3,16}$");
   static final String[] OWN = new String[]{"net.vexor.", "com.vexor.", "com.papack."};
   static final int RING = 4096;
   static final int MAX_PENDING = 50;
   private final BrainCore.Env env;
   private final long periodSec;
   private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4L)).build();
   private final String session = Long.toHexString(System.nanoTime() ^ System.currentTimeMillis()).replaceAll("[^a-f0-9]", "0");
   private final Object lock = new Object();
   private final long[] ring = new long[4096];
   private int count;
   private long lastTick;
   private final Map<String, BrainCore.Pending> errors = new LinkedHashMap<>();
   private ScheduledExecutorService exec;
   private UncaughtExceptionHandler previous;
   private UncaughtExceptionHandler installed;
   private int failures;
   private long skipUntil;
   volatile String lastStatus = "idle";

   public BrainCore(BrainCore.Env var1, long var2) {
      this.env = var1;
      this.periodSec = var2;
   }

   public synchronized void start() {
      if (this.exec == null) {
         this.exec = Executors.newSingleThreadScheduledExecutor(var0 -> {
            Thread var1 = new Thread(var0, "vexor-brain-reporter");
            var1.setDaemon(true);
            return var1;
         });
         this.exec.scheduleWithFixedDelay(this::safeFlush, this.periodSec, this.periodSec, TimeUnit.SECONDS);
         this.previous = Thread.getDefaultUncaughtExceptionHandler();
         this.installed = (var1, var2) -> {
            try {
               this.recordError(var2);
            } catch (Throwable var4) {
            }

            if (this.previous != null) {
               this.previous.uncaughtException(var1, var2);
            }
         };
         Thread.setDefaultUncaughtExceptionHandler(this.installed);
      }
   }

   public synchronized void stop() {
      if (this.exec != null) {
         this.exec.shutdownNow();
         this.exec = null;
         if (Thread.getDefaultUncaughtExceptionHandler() == this.installed) {
            Thread.setDefaultUncaughtExceptionHandler(this.previous);
         }

         synchronized (this.lock) {
            this.count = 0;
            this.lastTick = 0L;
            this.errors.clear();
         }
      }
   }

   public void tick() {
      long var1 = System.nanoTime();
      synchronized (this.lock) {
         if (this.lastTick != 0L && this.count < 4096) {
            this.ring[this.count++] = var1 - this.lastTick;
         }

         this.lastTick = var1;
      }
   }

   public void recordError(Throwable var1) {
      ArrayList var2 = new ArrayList();

      for (StackTraceElement var6 : var1.getStackTrace()) {
         if (isOwn(var6.getClassName())) {
            var2.add(var6.getClassName() + "." + var6.getMethodName());
            if (var2.size() >= 5) {
               break;
            }
         }
      }

      if (!var2.isEmpty()) {
         String var9 = var1.getClass().getName();
         String var10 = sha256(var9 + "|" + String.join("|", var2.subList(0, Math.min(3, var2.size())))).substring(0, 12);
         synchronized (this.lock) {
            BrainCore.Pending var12 = this.errors.get(var10);
            if (var12 == null) {
               if (this.errors.size() >= 50) {
                  return;
               }

               var12 = new BrainCore.Pending();
               var12.type = var9;
               var12.frames = var2;
               this.errors.put(var10, var12);
            }

            var12.count++;
         }
      }
   }

   static boolean isOwn(String var0) {
      for (String var4 : OWN) {
         if (var0.startsWith(var4)) {
            return true;
         }
      }

      return false;
   }

   private void safeFlush() {
      try {
         this.flush();
      } catch (Throwable var2) {
         this.lastStatus = "error: " + var2.getClass().getSimpleName();
      }
   }

   public int flush() throws Exception {
      if (System.currentTimeMillis() < this.skipUntil) {
         return -1;
      }

      String var1 = this.buildReport();
      if (var1 == null) {
         this.lastStatus = "nothing to send";
         return -1;
      }

      String var2 = this.env.server();
      if (var2 != null && !var2.isBlank() && this.env.key() != null && !this.env.key().isBlank()) {
         HttpRequest var3 = HttpRequest.newBuilder(URI.create(var2.replaceAll("/+$", "") + "/v1/report"))
            .timeout(Duration.ofSeconds(5L))
            .header("content-type", "application/json")
            .header("x-vexor-key", this.env.key())
            .POST(BodyPublishers.ofString(var1, StandardCharsets.UTF_8))
            .build();

         try {
            HttpResponse var4 = this.http.send(var3, BodyHandlers.ofString());
            if (var4.statusCode() == 200) {
               this.failures = 0;
               this.lastStatus = "sent";
            } else {
               this.backoff("http " + var4.statusCode());
            }

            return var4.statusCode();
         } catch (Exception var5) {
            this.backoff(var5.getClass().getSimpleName());
            return -1;
         }
      } else {
         this.lastStatus = "not configured";
         return -1;
      }
   }

   private void backoff(String var1) {
      this.failures++;
      this.skipUntil = System.currentTimeMillis() + Math.min(600000L, 30000L << Math.min(this.failures, 5));
      this.lastStatus = "failed (" + var1 + "), retrying later";
   }

   String buildReport() {
      String var1 = this.env.name();
      if (var1 != null && NAME.matcher(var1).matches()) {
         long[] var2;
         LinkedHashMap var3;
         synchronized (this.lock) {
            var2 = Arrays.copyOf(this.ring, this.count);
            this.count = 0;
            var3 = new LinkedHashMap<>(this.errors);
            this.errors.clear();
         }

         if (var2.length < 20 && var3.isEmpty()) {
            return null;
         }

         StringBuilder var14 = new StringBuilder(512);
         var14.append("{\"name\":").append(q(var1));
         String var5 = this.env.uuid();
         if (var5 != null && !var5.isBlank()) {
            var14.append(",\"uuidHash\":").append(q(sha256(var5).substring(0, 16)));
         }

         var14.append(",\"clientVersion\":").append(q(this.env.version())).append(",\"session\":").append(q(this.session));
         if (var2.length >= 20) {
            Arrays.sort(var2);
            double var6 = 0.0;

            for (long var11 : var2) {
               var6 += var11;
            }

            Runtime var16 = Runtime.getRuntime();
            var14.append(",\"perf\":{\"windowSec\":")
               .append(this.periodSec)
               .append(",\"ticks\":")
               .append(var2.length)
               .append(",\"avgMs\":")
               .append(ms(var6 / var2.length))
               .append(",\"p99Ms\":")
               .append(ms(var2[Math.min(var2.length - 1, (int)(var2.length * 0.99))]))
               .append(",\"maxMs\":")
               .append(ms(var2[var2.length - 1]))
               .append(",\"heapUsedMb\":")
               .append((var16.totalMemory() - var16.freeMemory()) / 1048576L)
               .append(",\"heapMaxMb\":")
               .append(var16.maxMemory() / 1048576L)
               .append('}');
         }

         if (!var3.isEmpty()) {
            var14.append(",\"errors\":[");
            boolean var15 = true;

            for (Entry<?, ?> var17 : ((Map<?, ?>)var3).entrySet()) {
               if (!var15) {
                  var14.append(',');
               }

               var15 = false;
               var14.append("{\"sig\":")
                  .append(q((String)var17.getKey()))
                  .append(",\"type\":")
                  .append(q(((BrainCore.Pending)var17.getValue()).type))
                  .append(",\"frames\":[");

               for (int var18 = 0; var18 < ((BrainCore.Pending)var17.getValue()).frames.size(); var18++) {
                  var14.append(var18 > 0 ? "," : "").append(q(((BrainCore.Pending)var17.getValue()).frames.get(var18)));
               }

               var14.append("],\"count\":").append(((BrainCore.Pending)var17.getValue()).count).append('}');
            }

            var14.append(']');
         }

         return var14.append('}').toString();
      } else {
         return null;
      }
   }

   public boolean deleteMyData() {
      try {
         String var1 = this.env.name();
         if (var1 != null && NAME.matcher(var1).matches() && this.env.server() != null && !this.env.server().isBlank()) {
            HttpRequest var2 = HttpRequest.newBuilder(URI.create(this.env.server().replaceAll("/+$", "") + "/v1/profile"))
               .timeout(Duration.ofSeconds(5L))
               .header("content-type", "application/json")
               .header("x-vexor-key", this.env.key() == null ? "" : this.env.key())
               .method("DELETE", BodyPublishers.ofString("{\"name\":" + q(var1) + "}"))
               .build();
            boolean var3 = this.http.send(var2, BodyHandlers.ofString()).statusCode() == 200;
            this.lastStatus = var3 ? "data deleted" : "delete failed";
            return var3;
         } else {
            return false;
         }
      } catch (Exception var4) {
         this.lastStatus = "delete failed";
         return false;
      }
   }

   public String status() {
      return this.lastStatus;
   }

   private static String ms(double var0) {
      return String.format(Locale.ROOT, "%.2f", var0 / 1000000.0);
   }

   static String q(String var0) {
      if (var0 == null) {
         return "null";
      }

      StringBuilder var1 = new StringBuilder("\"");

      for (char var5 : var0.toCharArray()) {
         if (var5 == '"' || var5 == '\\') {
            var1.append('\\').append(var5);
         } else if (var5 < ' ') {
            var1.append(String.format("\\u%04x", Integer.valueOf(var5)));
         } else {
            var1.append(var5);
         }
      }

      return var1.append('"').toString();
   }

   static String sha256(String var0) {
      try {
         byte[] var1 = MessageDigest.getInstance("SHA-256").digest(var0.getBytes(StandardCharsets.UTF_8));
         StringBuilder var2 = new StringBuilder();

         for (byte var6 : var1) {
            var2.append(String.format("%02x", var6));
         }

         return var2.toString();
      } catch (Exception var7) {
         throw new IllegalStateException(var7);
      }
   }

   public interface Env {
      String server();

      String key();

      String name();

      String uuid();

      String version();
   }

   private static final class Pending {
      String type;
      List<String> frames;
      int count;
   }
}
