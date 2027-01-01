package org.lwjgl.glfw;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFWImage.Buffer;

public final class GLFW {
   public static final int GLFW_PRESS = 1;
   public static final int GLFW_RELEASE = 0;
   public static final int GLFW_REPEAT = 2;
   public static final int GLFW_PLATFORM_NULL = 393221;
   private static final long START = System.nanoTime();
   private static final int[] SDL_TO_GLFW = new int[512];
   private static final int[] GLFW_TO_SDL = new int[512];
   private static GLFWKeyCallbackI keyCb;
   private static GLFWCharCallbackI charCb;
   private static GLFWMouseButtonCallbackI mouseCb;
   private static GLFWScrollCallbackI scrollCb;
   private static GLFWCursorPosCallbackI cursorCb;
   private static GLFWCursorEnterCallbackI enterCb;
   private static GLFWWindowFocusCallbackI focusCb;
   private static GLFWWindowCloseCallbackI closeCb;
   private static GLFWWindowPosCallbackI posCb;
   private static GLFWWindowSizeCallbackI sizeCb;
   private static GLFWMonitorCallbackI monitorCb;
   private static GLFWErrorCallbackI errorCb;

   private GLFW() {
   }

   private static void map(int var0, int var1) {
      if (var0 >= 0 && var0 < 512) {
         SDL_TO_GLFW[var0] = var1;
      }

      if (var1 >= 0 && var1 < 512) {
         GLFW_TO_SDL[var1] = var0;
      }
   }

   public static int vexorSdlToGlfwKey(int var0) {
      return var0 >= 0 && var0 < 512 ? SDL_TO_GLFW[var0] : -1;
   }

   public static int vexorGlfwToSdlKey(int var0) {
      return var0 >= 0 && var0 < 512 ? GLFW_TO_SDL[var0] : -1;
   }

   public static int vexorSdlToGlfwButton(int var0) {
      return var0 == 1 ? 0 : (var0 == 2 ? 2 : (var0 == 3 ? 1 : var0 - 1));
   }

   public static int vexorGlfwToSdlButton(int var0) {
      return var0 == 0 ? 1 : (var0 == 1 ? 3 : (var0 == 2 ? 2 : var0 + 1));
   }

   private static Minecraft mc() {
      return Minecraft.getInstance();
   }

   public static int glfwGetKey(long var0, int var2) {
      try {
         int var3 = vexorGlfwToSdlKey(var2);
         return var3 >= 0 && InputConstants.isKeyDown(var3) ? 1 : 0;
      } catch (Throwable var4) {
         return 0;
      }
   }

   public static int glfwGetMouseButton(long var0, int var2) {
      try {
         MouseHandler var3 = mc().mouseHandler;
         return (var2 != 0 || !var3.isLeftPressed()) && (var2 != 1 || !var3.isRightPressed()) && (var2 != 2 || !var3.isMiddlePressed()) ? 0 : 1;
      } catch (Throwable var4) {
         return 0;
      }
   }

   public static void glfwGetCursorPos(long var0, double[] var2, double[] var3) {
      try {
         MouseHandler var4 = mc().mouseHandler;
         if (var2 != null && var2.length > 0) {
            var2[0] = var4.xpos();
         }

         if (var3 != null && var3.length > 0) {
            var3[0] = var4.ypos();
         }
      } catch (Throwable var5) {
         if (var2 != null && var2.length > 0) {
            var2[0] = 0.0;
         }

         if (var3 != null && var3.length > 0) {
            var3[0] = 0.0;
         }
      }
   }

   public static String glfwGetKeyName(int var0, int var1) {
      if (var0 >= 65 && var0 <= 90) {
         return String.valueOf((char)(var0 + 32));
      } else {
         return var0 >= 48 && var0 <= 57 ? String.valueOf((char)var0) : null;
      }
   }

   public static int glfwGetPlatform() {
      return 393221;
   }

   public static int glfwGetWindowAttrib(long var0, int var2) {
      try {
         Window var3 = mc().getWindow();
         switch (var2) {
            case 131073:
               return var3.isFocused() ? 1 : 0;
            case 131074:
               return var3.isIconified() ? 1 : 0;
            case 131075:
            default:
               return 0;
            case 131076:
               return 1;
         }
      } catch (Throwable var4) {
         return 0;
      }
   }

   public static int glfwGetInputMode(long var0, int var2) {
      if (var2 == 208897) {
         try {
            return mc().mouseHandler.isMouseGrabbed() ? 212995 : 212993;
         } catch (Throwable var4) {
            return 212993;
         }
      } else {
         return 0;
      }
   }

   public static void glfwGetWindowSize(long var0, int[] var2, int[] var3) {
      Window var4 = mc().getWindow();
      if (var2 != null && var2.length > 0) {
         var2[0] = var4.getScreenWidth();
      }

      if (var3 != null && var3.length > 0) {
         var3[0] = var4.getScreenHeight();
      }
   }

   public static void glfwGetFramebufferSize(long var0, int[] var2, int[] var3) {
      Window var4 = mc().getWindow();
      if (var2 != null && var2.length > 0) {
         var2[0] = var4.getWidth();
      }

      if (var3 != null && var3.length > 0) {
         var3[0] = var4.getHeight();
      }
   }

   public static void glfwGetWindowPos(long var0, int[] var2, int[] var3) {
      Window var4 = mc().getWindow();
      if (var2 != null && var2.length > 0) {
         var2[0] = var4.getX();
      }

      if (var3 != null && var3.length > 0) {
         var3[0] = var4.getY();
      }
   }

   public static double glfwGetTime() {
      return (System.nanoTime() - START) / 1.0E9;
   }

   public static String glfwGetClipboardString(long var0) {
      try {
         return mc().keyboardHandler.getClipboard();
      } catch (Throwable var3) {
         return "";
      }
   }

   public static void glfwSetClipboardString(long var0, CharSequence var2) {
      try {
         mc().keyboardHandler.setClipboard(var2 == null ? "" : var2.toString());
      } catch (Throwable var4) {
      }
   }

   public static void glfwSetWindowTitle(long var0, CharSequence var2) {
      try {
         mc().getWindow().setTitle(var2 == null ? "" : var2.toString());
      } catch (Throwable var4) {
      }
   }

   public static void glfwSetWindowIcon(long var0, Buffer var2) {
   }

   public static PointerBuffer glfwGetMonitors() {
      try {
         return PointerBuffer.allocateDirect(0);
      } catch (Throwable var1) {
         return null;
      }
   }

   public static GLFWVidMode glfwGetVideoMode(long var0) {
      Window var2 = mc().getWindow();
      return new GLFWVidMode(var2.getScreenWidth(), var2.getScreenHeight());
   }

   public static void glfwGetMonitorContentScale(long var0, float[] var2, float[] var3) {
      if (var2 != null && var2.length > 0) {
         var2[0] = 1.0F;
      }

      if (var3 != null && var3.length > 0) {
         var3[0] = 1.0F;
      }
   }

   public static void glfwGetMonitorPos(long var0, int[] var2, int[] var3) {
      if (var2 != null && var2.length > 0) {
         var2[0] = 0;
      }

      if (var3 != null && var3.length > 0) {
         var3[0] = 0;
      }
   }

   public static void glfwGetMonitorWorkarea(long var0, int[] var2, int[] var3, int[] var4, int[] var5) {
      Window var6 = mc().getWindow();
      if (var2 != null && var2.length > 0) {
         var2[0] = 0;
      }

      if (var3 != null && var3.length > 0) {
         var3[0] = 0;
      }

      if (var4 != null && var4.length > 0) {
         var4[0] = var6.getScreenWidth();
      }

      if (var5 != null && var5.length > 0) {
         var5[0] = var6.getScreenHeight();
      }
   }

   public static boolean glfwGetGamepadState(int var0, GLFWGamepadState var1) {
      return false;
   }

   public static int glfwGetError(PointerBuffer var0) {
      return 0;
   }

   public static long glfwCreateStandardCursor(int var0) {
      return 1L;
   }

   public static void glfwDestroyCursor(long var0) {
   }

   public static void glfwSetCursor(long var0, long var2) {
   }

   public static void glfwSetCursorPos(long var0, double var2, double var4) {
   }

   public static void glfwSetInputMode(long var0, int var2, int var3) {
   }

   public static void glfwSetWindowAttrib(long var0, int var2, int var3) {
   }

   public static void glfwSetWindowOpacity(long var0, float var2) {
   }

   public static void glfwSetWindowPos(long var0, int var2, int var3) {
   }

   public static void glfwSetWindowSize(long var0, int var2, int var3) {
   }

   public static void glfwFocusWindow(long var0) {
   }

   public static void glfwShowWindow(long var0) {
   }

   public static void glfwSwapBuffers(long var0) {
   }

   public static void glfwSwapInterval(int var0) {
   }

   public static void glfwMakeContextCurrent(long var0) {
   }

   public static void glfwWindowHint(int var0, int var1) {
   }

   public static void glfwDestroyWindow(long var0) {
   }

   public static long glfwCreateWindow(int var0, int var1, CharSequence var2, long var3, long var5) {
      return 0L;
   }

   public static GLFWKeyCallback glfwSetKeyCallback(long var0, GLFWKeyCallbackI var2) {
      GLFWKeyCallbackI var3 = keyCb;
      keyCb = var2;
      return var3 == null ? null : GLFWKeyCallback.create(var3);
   }

   public static GLFWCharCallback glfwSetCharCallback(long var0, GLFWCharCallbackI var2) {
      GLFWCharCallbackI var3 = charCb;
      charCb = var2;
      return var3 == null ? null : GLFWCharCallback.create(var3);
   }

   public static GLFWMouseButtonCallback glfwSetMouseButtonCallback(long var0, GLFWMouseButtonCallbackI var2) {
      GLFWMouseButtonCallbackI var3 = mouseCb;
      mouseCb = var2;
      return var3 == null ? null : GLFWMouseButtonCallback.create(var3);
   }

   public static GLFWScrollCallback glfwSetScrollCallback(long var0, GLFWScrollCallbackI var2) {
      GLFWScrollCallbackI var3 = scrollCb;
      scrollCb = var2;
      return var3 == null ? null : GLFWScrollCallback.create(var3);
   }

   public static GLFWCursorPosCallback glfwSetCursorPosCallback(long var0, GLFWCursorPosCallbackI var2) {
      GLFWCursorPosCallbackI var3 = cursorCb;
      cursorCb = var2;
      return var3 == null ? null : GLFWCursorPosCallback.create(var3);
   }

   public static GLFWCursorEnterCallback glfwSetCursorEnterCallback(long var0, GLFWCursorEnterCallbackI var2) {
      GLFWCursorEnterCallbackI var3 = enterCb;
      enterCb = var2;
      return var3 == null ? null : GLFWCursorEnterCallback.create(var3);
   }

   public static GLFWWindowFocusCallback glfwSetWindowFocusCallback(long var0, GLFWWindowFocusCallbackI var2) {
      GLFWWindowFocusCallbackI var3 = focusCb;
      focusCb = var2;
      return var3 == null ? null : GLFWWindowFocusCallback.create(var3);
   }

   public static GLFWWindowCloseCallback glfwSetWindowCloseCallback(long var0, GLFWWindowCloseCallbackI var2) {
      GLFWWindowCloseCallbackI var3 = closeCb;
      closeCb = var2;
      return var3 == null ? null : GLFWWindowCloseCallback.create(var3);
   }

   public static GLFWWindowPosCallback glfwSetWindowPosCallback(long var0, GLFWWindowPosCallbackI var2) {
      GLFWWindowPosCallbackI var3 = posCb;
      posCb = var2;
      return var3 == null ? null : GLFWWindowPosCallback.create(var3);
   }

   public static GLFWWindowSizeCallback glfwSetWindowSizeCallback(long var0, GLFWWindowSizeCallbackI var2) {
      GLFWWindowSizeCallbackI var3 = sizeCb;
      sizeCb = var2;
      return var3 == null ? null : GLFWWindowSizeCallback.create(var3);
   }

   public static GLFWMonitorCallback glfwSetMonitorCallback(GLFWMonitorCallbackI var0) {
      GLFWMonitorCallbackI var1 = monitorCb;
      monitorCb = var0;
      return var1 == null ? null : GLFWMonitorCallback.create(var1);
   }

   public static GLFWErrorCallback glfwSetErrorCallback(GLFWErrorCallbackI var0) {
      GLFWErrorCallbackI var1 = errorCb;
      errorCb = var0;
      return var1 == null ? null : GLFWErrorCallback.create(var1);
   }

   public static void vexorClearCallbacks() {
      keyCb = null;
      charCb = null;
      mouseCb = null;
      scrollCb = null;
      cursorCb = null;
      enterCb = null;
      focusCb = null;
      closeCb = null;
      posCb = null;
      sizeCb = null;
   }

   public static boolean vexorDispatchKey(long var0, int var2, int var3, int var4, int var5) {
      if (keyCb == null) {
         return false;
      }

      keyCb.invoke(var0, var2, var3, var4, var5);
      return true;
   }

   public static boolean vexorDispatchChar(long var0, int var2) {
      if (charCb == null) {
         return false;
      }

      charCb.invoke(var0, var2);
      return true;
   }

   public static boolean vexorDispatchMouseButton(long var0, int var2, int var3, int var4) {
      if (mouseCb == null) {
         return false;
      }

      mouseCb.invoke(var0, var2, var3, var4);
      return true;
   }

   public static boolean vexorDispatchScroll(long var0, double var2, double var4) {
      if (scrollCb == null) {
         return false;
      }

      scrollCb.invoke(var0, var2, var4);
      return true;
   }

   public static boolean vexorDispatchCursorPos(long var0, double var2, double var4) {
      if (cursorCb == null) {
         return false;
      }

      cursorCb.invoke(var0, var2, var4);
      return true;
   }

   public static boolean vexorDispatchFocus(long var0, boolean var2) {
      if (focusCb == null) {
         return false;
      }

      focusCb.invoke(var0, var2);
      return true;
   }

   static {
      Arrays.fill(SDL_TO_GLFW, -1);
      Arrays.fill(GLFW_TO_SDL, -1);

      for (int var0 = 0; var0 < 26; var0++) {
         map(4 + var0, 65 + var0);
      }

      for (int var1 = 0; var1 < 9; var1++) {
         map(30 + var1, 49 + var1);
      }

      map(39, 48);
      map(40, 257);
      map(41, 256);
      map(42, 259);
      map(43, 258);
      map(44, 32);
      map(45, 45);
      map(46, 61);
      map(47, 91);
      map(48, 93);
      map(49, 92);
      map(51, 59);
      map(52, 39);
      map(53, 96);
      map(54, 44);
      map(55, 46);
      map(56, 47);
      map(57, 280);

      for (int var2 = 0; var2 < 12; var2++) {
         map(58 + var2, 290 + var2);
      }

      map(70, 283);
      map(71, 281);
      map(72, 284);
      map(73, 260);
      map(74, 268);
      map(75, 266);
      map(76, 261);
      map(77, 269);
      map(78, 267);
      map(79, 262);
      map(80, 263);
      map(81, 264);
      map(82, 265);
      map(83, 282);
      map(84, 331);
      map(85, 332);
      map(86, 333);
      map(87, 334);
      map(88, 335);

      for (int var3 = 0; var3 < 9; var3++) {
         map(89 + var3, 321 + var3);
      }

      map(98, 320);
      map(99, 330);

      for (int var4 = 0; var4 < 12; var4++) {
         map(104 + var4, 302 + var4);
      }

      map(224, 341);
      map(225, 340);
      map(226, 342);
      map(227, 343);
      map(228, 345);
      map(229, 344);
      map(230, 346);
      map(231, 347);
   }
}
