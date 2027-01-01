package com.vexor.phone.net;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

/**
 * Eine offene Leitung zum Vexor-Server. Java erlaubt immer nur eine Sendung auf einmal, deshalb stehen alle weiteren hier an.
 * Alle Rueckrufe kommen von den Faeden des Netzes, nie vom Spielfaden.
 */
final class Line implements WebSocket.Listener {
   interface Ear {
      void text(String s);

      default void bytes(byte[] b) {
      }

      /**
       * Kommt genau einmal, ausser man hat selbst aufgelegt.
       *
       * @param code Schlusscode der Leitung, 0 = abgerissen oder nie zustande gekommen
       * @param status Antwort des Servers, wenn er gar nicht erst verbinden wollte, sonst 0
       */
      void closed(int code, String reason, int status);
   }

   private static final int BIGGEST = 1_000_000;
   private final Ear ear;
   private final ArrayDeque<Object> waiting = new ArrayDeque<>();
   private final StringBuilder text = new StringBuilder();
   private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
   private WebSocket socket;
   private boolean sending;
   private boolean over;

   private Line(Ear ear) {
      this.ear = ear;
   }

   static Line open(HttpClient http, URI to, String pass, Ear ear) {
      Line l = new Line(ear);
      http.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(10L)).header("Authorization", "Bearer " + pass).buildAsync(to, l).whenComplete((ws, e) -> {
         if (e != null) {
            Throwable t = e instanceof CompletionException && e.getCause() != null ? e.getCause() : e;
            int status = t instanceof WebSocketHandshakeException h && h.getResponse() != null ? h.getResponse().statusCode() : 0;
            l.end(0, String.valueOf(t.getMessage()), status);
         }
      });
      return l;
   }

   private void end(int code, String reason, int status) {
      synchronized (this) {
         if (this.over) {
            return;
         }

         this.over = true;
         this.waiting.clear();
      }

      this.ear.closed(code, reason, status);
   }

   // ------------------------------------------------------------ Senden

   /** @param message String oder byte[] */
   void send(Object message) {
      synchronized (this) {
         if (this.over) {
            return;
         }

         this.waiting.add(message);
      }

      this.pump();
   }

   /** So viele Sendungen sind noch nicht draussen; daran merkt ein Anruf, dass die Leitung zu langsam ist. */
   synchronized int backlog() {
      return this.waiting.size() + (this.sending ? 1 : 0);
   }

   private void pump() {
      CompletableFuture<WebSocket> sent;
      synchronized (this) {
         if (this.sending || this.socket == null || this.over || this.waiting.isEmpty()) {
            return;
         }

         this.sending = true;
         Object next = this.waiting.poll();

         try {
            sent = next instanceof String s ? this.socket.sendText(s, true) : this.socket.sendBinary(ByteBuffer.wrap((byte[])next), true);
         } catch (RuntimeException e) {
            sent = CompletableFuture.failedFuture(e);
         }
      }

      sent.whenComplete((ws, e) -> {
         synchronized (this) {
            this.sending = false;
         }

         if (e != null) {
            this.drop();
            this.end(0, String.valueOf(e.getMessage()), 0);
         } else {
            this.pump();
         }
      });
   }

   /** Wartet kurz, bis alles draussen ist; nur beim Beenden des Spiels. */
   void drain(long millis) {
      long until = System.currentTimeMillis() + millis;

      while (this.backlog() > 0 && System.currentTimeMillis() < until) {
         try {
            Thread.sleep(5L);
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
         }
      }
   }

   /** Legt von sich aus auf; danach kommt kein Rueckruf mehr. */
   void close() {
      WebSocket ws;
      synchronized (this) {
         this.over = true;
         this.waiting.clear();
         ws = this.socket;
      }

      if (ws != null) {
         try {
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "");
         } catch (RuntimeException ignored) {
            // Dann eben ohne Gruss.
         }

         // Meldet sich die andere Seite nicht mehr, faellt die Leitung nach zwei Sekunden von selbst.
         CompletableFuture.delayedExecutor(2L, TimeUnit.SECONDS).execute(ws::abort);
      }
   }

   private void drop() {
      WebSocket ws;
      synchronized (this) {
         ws = this.socket;
      }

      if (ws != null) {
         ws.abort();
      }
   }

   /** Haelt die Leitung fuer tot: weg damit, als waere sie abgerissen. */
   void cut(String why) {
      this.drop();
      this.end(0, why, 0);
   }

   // ------------------------------------------------------------ Hoeren

   @Override
   public void onOpen(WebSocket ws) {
      boolean late;
      synchronized (this) {
         this.socket = ws;
         late = this.over;
      }

      if (late) {
         ws.abort();
         return;
      }

      ws.request(1L);
      this.pump();
   }

   @Override
   public CompletionStage<?> onText(WebSocket ws, CharSequence part, boolean last) {
      if (this.text.length() + part.length() > BIGGEST) {
         this.cut("zu gross");
         return null;
      }

      this.text.append(part);
      if (last) {
         String s = this.text.toString();
         this.text.setLength(0);
         if (!this.done()) {
            this.ear.text(s);
         }
      }

      ws.request(1L);
      return null;
   }

   @Override
   public CompletionStage<?> onBinary(WebSocket ws, ByteBuffer part, boolean last) {
      if (this.bytes.size() + part.remaining() > BIGGEST) {
         this.cut("zu gross");
         return null;
      }

      byte[] b = new byte[part.remaining()];
      part.get(b);
      this.bytes.writeBytes(b);
      if (last) {
         byte[] all = this.bytes.toByteArray();
         this.bytes.reset();
         if (!this.done()) {
            this.ear.bytes(all);
         }
      }

      ws.request(1L);
      return null;
   }

   private synchronized boolean done() {
      return this.over;
   }

   @Override
   public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
      this.end(code, reason, 0);
      return null;
   }

   @Override
   public void onError(WebSocket ws, Throwable e) {
      this.end(0, String.valueOf(e.getMessage()), 0);
   }
}
