package net.vexor.client.imgui;

import imgui.glfw.ImGuiImplGlfw;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

public final class VexorInput {
   private static final ConcurrentLinkedQueue<VexorInput.Event> QUEUE = new ConcurrentLinkedQueue<>();
   private static final AtomicInteger SIZE = new AtomicInteger();
   private static final ConcurrentHashMap<String, Method> METHODS = new ConcurrentHashMap<>();
   private static final int MAX_EVENTS = 2048;
   private static volatile Thread renderThread;
   private static volatile boolean alive;
   private static boolean warned;

   private VexorInput() {
   }

   public static void enterRender() {
      renderThread = Thread.currentThread();
   }

   public static void afterInit() {
      alive = true;
      drain();
   }

   public static void shutdown() {
      alive = false;
      clear();
   }

   public static void clear() {
      QUEUE.clear();
      SIZE.set(0);
   }

   public static boolean intercept(Object var0, String var1, Object[] var2) {
      Thread var3 = renderThread;
      if (var3 == null) {
         return false;
      }

      if (!alive) {
         return true;
      }

      if (Thread.currentThread() == var3) {
         return false;
      }

      if (SIZE.get() < 2048) {
         SIZE.incrementAndGet();
         QUEUE.add(new VexorInput.Event(var0, var1, var2));
      }

      return true;
   }

   private static Method resolve(String var0, Object[] var1) throws Exception {
      String var2 = var0 + "/" + var1.length;
      Method var3 = METHODS.get(var2);
      if (var3 != null) {
         return var3;
      }

      Class[] var4 = new Class[var1.length];

      for (int var5 = 0; var5 < var1.length; var5++) {
         Object var6 = var1[var5];
         if (var6 instanceof Long) {
            var4[var5] = long.class;
         } else if (var6 instanceof Integer) {
            var4[var5] = int.class;
         } else if (var6 instanceof Double) {
            var4[var5] = double.class;
         } else if (var6 instanceof Boolean) {
            var4[var5] = boolean.class;
         } else {
            var4[var5] = var6.getClass();
         }
      }

      var3 = ImGuiImplGlfw.class.getMethod(var0, var4);
      METHODS.put(var2, var3);
      return var3;
   }

   public static void drain() {
      if (Thread.currentThread() == renderThread && alive) {
         int var1 = 2112;

         VexorInput.Event var0;
         while (var1-- > 0 && (var0 = QUEUE.poll()) != null) {
            SIZE.decrementAndGet();

            try {
               resolve(var0.name, var0.args).invoke(var0.target, var0.args);
            } catch (Throwable var3) {
               if (!warned) {
                  warned = true;
               }
            }
         }
      }
   }

   private static final class Event {
      final Object target;
      final String name;
      final Object[] args;

      Event(Object var1, String var2, Object[] var3) {
         this.target = var1;
         this.name = var2;
         this.args = var3;
      }
   }
}
