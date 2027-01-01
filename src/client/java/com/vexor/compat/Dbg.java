package com.vexor.compat;

import imgui.ImGui;
import imgui.ImGuiIO;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class Dbg {
   private static final boolean[] LAST = new boolean[3];
   private static int callbacks = 0;
   private static long lastLog = 0L;
   private static Method mcGet;
   private static Method mcWindow;
   private static Method winHandle;
   private static Method getMouseButton;
   private static Method getInputMode;
   private static Field activeField;
   private static boolean failed;
   private static final boolean[] CONSUMED = new boolean[3];
   private static int mcClicks = 0;
   private static Object mgrObj;
   private static Field mcMouseField;
   private static Method[] mhPressed;
   private static boolean mhFailed;
   private static int cLeft = 0;
   private static int cRight = 1;
   private static int cMiddle = 2;
   private static boolean cInit;
   private static final long[] PRESS_AT = new long[3];
   private static final boolean[] RAWDOWN = new boolean[8];

   private Dbg() {
   }

   private static void initConsts() {
      if (!cInit) {
         cInit = true;

         try {
            Class var0 = Class.forName("com.mojang.blaze3d.platform.InputConstants");
            cLeft = var0.getField("MOUSE_BUTTON_LEFT").getInt(null);
            cRight = var0.getField("MOUSE_BUTTON_RIGHT").getInt(null);
            cMiddle = var0.getField("MOUSE_BUTTON_MIDDLE").getInt(null);
            Q.p("[Vexor 26.3] Maus-Tasten: LEFT=" + cLeft + " RIGHT=" + cRight + " MIDDLE=" + cMiddle);
         } catch (Throwable var1) {
            Q.p("[Vexor 26.3] InputConstants-Maustasten nicht lesbar (" + var1 + "), nehme 0/1/2");
         }
      }
   }

   private static int imguiButton(int var0) {
      initConsts();
      if (var0 == cLeft) {
         return 0;
      } else if (var0 == cRight) {
         return 1;
      } else {
         return var0 == cMiddle ? 2 : -1;
      }
   }

   private static Object manager() throws Exception {
      if (mgrObj == null) {
         Class var0 = Class.forName("net.vexor.client.imgui.ImGuiManager", true, Dbg.class.getClassLoader());
         mgrObj = var0.getMethod("getInstance").invoke(null);
      }

      return mgrObj;
   }

   public static boolean active() {
      try {
         return menuActive();
      } catch (Throwable var1) {
         return false;
      }
   }

   public static boolean mouseDown(int var0) {
      return var0 >= 0 && var0 < 8 && RAWDOWN[var0];
   }

   public static int mouseScan() {
      for (int var0 = 0; var0 < 8; var0++) {
         if (RAWDOWN[var0]) {
            return var0;
         }
      }

      return -1;
   }

   public static int glfwIdx(int var0) {
      initConsts();
      return var0 == cLeft ? 0 : (var0 == cRight ? 1 : (var0 == cMiddle ? 2 : Math.max(3, Math.min(7, var0 - 1))));
   }

   private static boolean menuActive() throws Exception {
      Object var0 = manager();
      if (activeField == null) {
         init(var0);
      }

      return activeField.get(var0) != null;
   }

   private static void cancel(Object var0) {
      try {
         var0.getClass().getMethod("cancel").invoke(var0);
      } catch (Throwable var2) {
      }
   }

   public static void mouse(int var0, int var1, Object var2) {
      try {
         boolean var3 = menuActive();
         int var4 = imguiButton(var0);
         RAWDOWN[glfwIdx(var0)] = var1 != 0;
         if (mcClicks < 200) {
            mcClicks++;
            Q.p("[Vexor 26.3] MC-Mausklick button=" + var0 + " (ImGui " + var4 + ") action=" + var1 + " menueOffen=" + var3);
         }

         if (var4 < 0) {
            return;
         }

         boolean var5 = var1 != 0;
         ImGuiIO var6 = ImGui.getIO();
         if (var5) {
            if (!var3) {
               CONSUMED[var4] = false;
               return;
            }

            CONSUMED[var4] = var6.getWantCaptureMouse();
            var6.addMouseButtonEvent(var4, true);
            LAST[var4] = true;
            PRESS_AT[var4] = System.currentTimeMillis();
            if (CONSUMED[var4]) {
               cancel(var2);
            }
         } else {
            boolean var7 = CONSUMED[var4];
            if (LAST[var4]) {
               var6.addMouseButtonEvent(var4, false);
               LAST[var4] = false;
            }

            CONSUMED[var4] = false;
            if (var7) {
               cancel(var2);
            }
         }
      } catch (Throwable var8) {
         if (mcClicks < 201) {
            mcClicks = 201;
            Q.p("[Vexor 26.3] Maus-Weiterleitung fehlgeschlagen: " + var8);
         }
      }
   }

   public static void scroll(double var0, double var2, Object var4) {
      try {
         if (!menuActive()) {
            return;
         }

         ImGuiIO var5 = ImGui.getIO();
         var5.addMouseWheelEvent((float)var0, (float)var2);
         if (var5.getWantCaptureMouse()) {
            cancel(var4);
         }
      } catch (Throwable var6) {
      }
   }

   private static boolean[] mcPoll() {
      if (mhFailed) {
         return null;
      }

      try {
         Class var0 = Class.forName("net.minecraft.client.Minecraft");
         Object var1 = var0.getMethod("getInstance").invoke(null);
         if (mcMouseField == null) {
            mcMouseField = var0.getField("mouseHandler");
            Class var2 = mcMouseField.getType();
            mhPressed = new Method[]{var2.getMethod("isLeftPressed"), var2.getMethod("isRightPressed"), var2.getMethod("isMiddlePressed")};
         }

         Object var6 = mcMouseField.get(var1);
         boolean[] var3 = new boolean[3];

         for (int var4 = 0; var4 < 3; var4++) {
            var3[var4] = (Boolean)mhPressed[var4].invoke(var6);
         }

         return var3;
      } catch (Throwable var5) {
         mhFailed = true;
         Q.p("[Vexor 26.3] MouseHandler-Abfrage nicht moeglich: " + var5);
         return null;
      }
   }

   private static void init(Object var0) throws Exception {
      Class var1 = Class.forName("net.minecraft.client.Minecraft");
      mcGet = var1.getMethod("getInstance");
      mcWindow = var1.getMethod("getWindow");
      winHandle = mcWindow.getReturnType().getMethod("handle");
      Class var2 = Class.forName("org.lwjgl.glfw.GLFW");
      getMouseButton = var2.getMethod("glfwGetMouseButton", long.class, int.class);
      getInputMode = var2.getMethod("glfwGetInputMode", long.class, int.class);
      activeField = var0.getClass().getDeclaredField("activeRenderer");
      activeField.setAccessible(true);
   }

   public static void cb(int var0, int var1) {
      callbacks++;
   }

   public static void frame(Object var0) {
      if (!failed) {
         try {
            if (activeField == null) {
               init(var0);
            }

            if (activeField.get(var0) == null) {
               return;
            }

            long var1 = (Long)winHandle.invoke(mcWindow.invoke(mcGet.invoke(null)));
            ImGuiIO var3 = ImGui.getIO();
            boolean[] var4 = new boolean[3];
            long var5 = System.currentTimeMillis();

            for (int var7 = 0; var7 < 3; var7++) {
               var4[var7] = LAST[var7];
               if (LAST[var7] && var5 - PRESS_AT[var7] > 15000L) {
                  var3.addMouseButtonEvent(var7, false);
                  LAST[var7] = false;
                  var4[var7] = false;
               }
            }

            long var11 = System.currentTimeMillis();
            if (var11 - lastLog > 2000L) {
               lastLog = var11;
               int var9 = (Integer)getInputMode.invoke(null, var1, 208897);
               Q.p(
                  "[Vexor 26.3] Maus: callbacks="
                     + callbacks
                     + " glfw="
                     + var4[0]
                     + "/"
                     + var4[1]
                     + "/"
                     + var4[2]
                     + " imguiDown="
                     + var3.getMouseDown(0)
                     + " pos="
                     + var3.getMousePosX()
                     + ","
                     + var3.getMousePosY()
                     + " wantCapture="
                     + var3.getWantCaptureMouse()
                     + " cursorMode="
                     + Integer.toHexString(var9)
               );
            }
         } catch (Throwable var10) {
            failed = true;
            Q.p("[Vexor 26.3] Mausabsicherung deaktiviert: " + var10);
         }
      }
   }
}
