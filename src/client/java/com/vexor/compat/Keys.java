package com.vexor.compat;

import imgui.ImGui;
import imgui.ImGuiIO;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class Keys {
   private static final Method SCAN = find("scancode", "scanCode", "scan_code", "scanconde");
   private static final Method MODS = find("modifiers", "modifier", "mods");
   private static final Map<Integer, Integer> TO_GLFW = new HashMap<>();
   private static final Map<Integer, Integer> REV = new HashMap<>();
   private static final Map<Integer, String> REMEMBERED = new ConcurrentHashMap<>();
   private static final Map<Integer, String> LABELS = new ConcurrentHashMap<>();
   private static boolean mapInit;
   private static boolean identity = true;
   private static Method KEYM;
   private static Method KEYCODEM;
   private static final boolean[] DOWN = new boolean[512];
   private static int lastKey = -1;
   private static final Map<Integer, String> EXTRA = new ConcurrentHashMap<>();
   private static final Set<Integer> EXTRA_DOWN = ConcurrentHashMap.newKeySet();
   private static int lastExtra = -1;
   private static int logged = 0;
   private static int menuKeyLog;
   private static int keyErr;
   private static final StringBuilder TYPED = new StringBuilder();
   private static int charLogged;
   private static Object lastChar;
   private static long lastScan;
   private static boolean armed;
   private static Method IS_KEY_DOWN;
   private static Method GLFW_TO_SDL;
   private static boolean pollInit;
   private static Method SDL_KEY_FROM_SC;
   private static boolean sdlInit;

   private Keys() {
   }

   private static Method find(String... var0) {
      try {
         Class var1 = Class.forName("net.minecraft.client.input.KeyEvent");

         for (String var5 : var0) {
            try {
               Method var6 = var1.getMethod(var5);
               if (var6.getReturnType() == int.class) {
                  return var6;
               }
            } catch (NoSuchMethodException var7) {
            }
         }

         StringBuilder var9 = new StringBuilder();

         for (Method var13 : var1.getMethods()) {
            if (var13.getParameterCount() == 0 && var13.getReturnType() == int.class) {
               var9.append(var13.getName()).append(' ');
            }
         }

         Q.p("[Vexor 26.3] KeyEvent: keine Methode " + Arrays.toString(var0) + " gefunden. Verfuegbare int-Methoden: " + var9);
      } catch (Throwable var8) {
         Q.p("[Vexor 26.3] KeyEvent-Lookup fehlgeschlagen: " + var8);
      }

      return null;
   }

   private static int call(Method var0, Object var1) {
      if (var0 != null && var1 != null) {
         try {
            return (Integer)var0.invoke(var1);
         } catch (Throwable var3) {
            return 0;
         }
      } else {
         return 0;
      }
   }

   public static int scancode(Object var0) {
      return call(SCAN, var0);
   }

   public static int modifiers(Object var0) {
      return call(MODS, var0);
   }

   public static String name(int var0) {
      String var1 = scancodeName(var0 - 400);
      if (var1 == null) {
         var1 = EXTRA.get(var0);
      }

      return var1 != null ? var1 : "Key " + (var0 - 400);
   }

   /** SDL knows the names of all special keys (Pause, PrintScreen, ScrollLock, ...). */
   private static String scancodeName(int var0) {
      try {
         String var1 = var0 < 0 || var0 >= 512 ? null : org.lwjgl.sdl.SDLKeyboard.SDL_GetScancodeName(var0);
         return var1 == null || var1.isBlank() ? null : var1;
      } catch (Throwable var2) {
         return null;
      }
   }

   private static Map<String, Integer> glfwNames() {
      HashMap var0 = new HashMap();

      for (int var1 = 0; var1 < 26; var1++) {
         var0.put("KEY_" + (char)(65 + var1), 65 + var1);
      }

      for (int var3 = 0; var3 < 10; var3++) {
         var0.put("KEY_" + var3, 48 + var3);
         var0.put("KEY_NUMPAD" + var3, 320 + var3);
         var0.put("KEY_KP_" + var3, 320 + var3);
      }

      for (int var4 = 1; var4 <= 25; var4++) {
         var0.put("KEY_F" + var4, 289 + var4);
      }

      Object[] var5 = new Object[]{
         "SPACE",
         32,
         "APOSTROPHE",
         39,
         "COMMA",
         44,
         "MINUS",
         45,
         "PERIOD",
         46,
         "SLASH",
         47,
         "SEMICOLON",
         59,
         "EQUAL",
         61,
         "LBRACKET",
         91,
         "BACKSLASH",
         92,
         "RBRACKET",
         93,
         "GRAVE",
         96,
         "ESCAPE",
         256,
         "RETURN",
         257,
         "ENTER",
         257,
         "TAB",
         258,
         "BACKSPACE",
         259,
         "INSERT",
         260,
         "DELETE",
         261,
         "RIGHT",
         262,
         "LEFT",
         263,
         "DOWN",
         264,
         "UP",
         265,
         "PAGEUP",
         266,
         "PAGEDOWN",
         267,
         "HOME",
         268,
         "END",
         269,
         "CAPSLOCK",
         280,
         "LSHIFT",
         340,
         "LCONTROL",
         341,
         "LALT",
         342,
         "RSHIFT",
         344,
         "RCONTROL",
         345,
         "RALT",
         346,
         "WORLD_1",
         161,
         "WORLD_2",
         162
      };

      for (byte var2 = 0; var2 < var5.length; var2 += 2) {
         var0.put("KEY_" + var5[var2], (Integer)var5[var2 + 1]);
      }

      return var0;
   }

   private static void initMap() {
      if (!mapInit) {
         mapInit = true;

         try {
            Class var0 = Class.forName("com.mojang.blaze3d.platform.InputConstants");
            Map var1 = glfwNames();
            int var2 = 0;
            int var3 = 0;

            for (Field var7 : var0.getFields()) {
               if (var7.getType() == int.class && Modifier.isStatic(var7.getModifiers())) {
                  Integer var8 = (Integer)var1.get(var7.getName());
                  if (var8 != null) {
                     int var9 = var7.getInt(null);
                     var2++;
                     REV.putIfAbsent(var8, var9);
                     if (var9 != var8) {
                        var3++;
                        TO_GLFW.put(var9, var8);
                     }
                  }
               }
            }

            identity = var3 == 0;
            Q.p(
               "[Vexor 26.3] Tastencodes: "
                  + var2
                  + " Konstanten geprueft, "
                  + (identity ? "identisch mit GLFW" : var3 + " weichen von GLFW ab (werden umgerechnet)")
            );
         } catch (Throwable var12) {
            Q.p("[Vexor 26.3] Tastencode-Pruefung fehlgeschlagen: " + var12);
         }

         try {
            KEYM = Class.forName("net.minecraft.client.input.KeyEvent").getMethod("key");
         } catch (Throwable var11) {
         }

         try {
            KEYCODEM = Class.forName("net.minecraft.client.input.KeyEvent").getMethod("keycode");
         } catch (Throwable var10) {
         }
      }
   }

   public static int key(Object var0) {
      initMap();
      int var1 = 0;

      try {
         var1 = (Integer)KEYM.invoke(var0);
      } catch (Throwable var3) {
      }

      if (identity) {
         return var1;
      }

      Integer var2 = TO_GLFW.get(var1);
      return var2 != null ? var2 : (var1 >= 0 && var1 < 600 ? 400 + var1 : 0);
   }

   private static int imKey(int var0) {
      if (var0 >= 65 && var0 <= 90) {
         return 546 + (var0 - 65);
      }

      if (var0 >= 48 && var0 <= 57) {
         return 536 + (var0 - 48);
      }

      if (var0 >= 290 && var0 <= 301) {
         return 572 + (var0 - 290);
      }

      switch (var0) {
         case 32:
            return 524;
         case 256:
            return 526;
         case 257:
            return 525;
         case 258:
            return 512;
         case 259:
            return 523;
         case 260:
            return 521;
         case 261:
            return 522;
         case 262:
            return 514;
         case 263:
            return 513;
         case 264:
            return 516;
         case 265:
            return 515;
         case 266:
            return 517;
         case 267:
            return 518;
         case 268:
            return 519;
         case 269:
            return 520;
         case 335:
            return 627;
         case 340:
            return 528;
         case 341:
            return 527;
         case 342:
            return 529;
         case 344:
            return 532;
         case 345:
            return 531;
         case 346:
            return 533;
         default:
            return 0;
      }
   }

   public static void track(Object var0, int var1) {
      try {
         initMap();
         int var2 = key(var0);
         boolean var3 = var1 != 0;
         if (logged < 40) {
            logged++;
            int var4 = -1;

            try {
               var4 = (Integer)KEYCODEM.invoke(var0);
            } catch (Throwable var10) {
            }

            int var5 = 0;

            try {
               var5 = (Integer)KEYM.invoke(var0);
            } catch (Throwable var9) {
            }

            Q.p("[Vexor 26.3] Taste key=" + var5 + " keycode=" + var4 + " -> glfw=" + var2 + " action=" + var1);
         }

         if (var3 && var2 >= 32) {
            int var13 = -1;

            try {
               var13 = (Integer)KEYCODEM.invoke(var0);
            } catch (Throwable var8) {
            }

            if (var13 >= 33 && var13 < 127) {
               REMEMBERED.put(var2, String.valueOf((char)Character.toUpperCase(var13)));
            }
         }

         if (var2 >= 400 && var2 < 1000) {
            if (var3) {
               EXTRA.putIfAbsent(var2, REMEMBERED.getOrDefault(var2, "Key " + (var2 - 400)));
               EXTRA_DOWN.add(var2);
               lastExtra = var2;
            } else {
               EXTRA_DOWN.remove(var2);
            }
         }

         if (var2 >= 0 && var2 < 400) {
            DOWN[var2] = var3;
            if (var3) {
               lastKey = var2;
            } else if (lastKey == var2) {
               lastKey = -1;
            }
         }

         if (!Dbg.active()) {
            return;
         }

         ImGuiIO var14 = ImGui.getIO();
         if (menuKeyLog++ < 8) {
            Q.p("[Vexor 26.3] Menue-Taste glfw=" + var2 + " down=" + var3 + " wantText=" + var14.getWantTextInput());
         }

         if (var3 && var2 == 259) {
            typed("\b");
         }

         if (var3 && var2 == 86 && (DOWN[341] || DOWN[345])) {
            try {
               String var16 = ImGui.getClipboardText();
               if (var16 != null) {
                  typed(var16.replace('\n', ' ').replace('\r', ' '));
               }
            } catch (Throwable var7) {
            }
         }

         try {
            int var17 = imKey(var2);
            if (var17 != 0) {
               var14.addKeyEvent(var17, var3);
            }

            var14.addKeyEvent(4096, DOWN[341] || DOWN[345]);
            var14.addKeyEvent(8192, DOWN[340] || DOWN[344]);
            var14.addKeyEvent(16384, DOWN[342] || DOWN[346]);
         } catch (Throwable var11) {
            if (keyErr++ < 3) {
               Q.p("[Vexor 26.3] ImGui-Taste Fehler: " + var11);
            }
         }
      } catch (Throwable var12) {
         if (keyErr++ < 3) {
            Q.p("[Vexor 26.3] Keys.track Fehler: " + var12);
         }
      }
   }

   public static synchronized void typed(String var0) {
      if (TYPED.length() < 256) {
         TYPED.append(var0);
      }
   }

   public static synchronized String drainTyped() {
      if (TYPED.length() == 0) {
         return null;
      }

      String var0 = TYPED.toString();
      TYPED.setLength(0);
      return var0;
   }

   /** Dasselbe Ereignis kommt zweimal an: ueber den KeyboardHandler und ueber den Bildschirm. */
   public static void charTyped(Object var0) {
      try {
         if (var0 == lastChar || !Dbg.active()) {
            return;
         }

         lastChar = var0;
         int var1 = (Integer)var0.getClass().getMethod("codepoint").invoke(var0);
         ImGuiIO var2 = ImGui.getIO();
         if (var1 >= 32 && var1 != 127) {
            var2.addInputCharacter(var1);
            typed(new String(Character.toChars(var1)));
         }

         if (charLogged++ < 5) {
            Q.p("[Vexor 26.3] Zeichen cp=" + var1 + " wantText=" + var2.getWantTextInput());
         }
      } catch (Throwable var6) {
         if (charLogged++ < 5) {
            Q.p("[Vexor 26.3] charTyped Fehler " + var6);
         }
      }
   }

   public static int scan() {
      long var0 = System.currentTimeMillis();
      if (var0 - lastScan > 300L) {
         armed = false;
      }

      lastScan = var0;
      if (lastKey >= 32 && lastKey < 400 && DOWN[lastKey]) {
         return lastKey;
      }

      for (int var2 = 32; var2 <= 348; var2++) {
         if (DOWN[var2]) {
            return var2;
         }
      }

      if (lastExtra >= 0 && EXTRA_DOWN.contains(lastExtra)) {
         return lastExtra;
      } else {
         Iterator var4 = EXTRA_DOWN.iterator();
         if (var4.hasNext()) {
            return (Integer)var4.next();
         } else {
            int var5 = Dbg.mouseScan();
            if (var5 < 0) {
               armed = true;
               return -1;
            } else {
               return armed ? 1000 + var5 : -1;
            }
         }
      }
   }

   private static void initPoll() {
      if (!pollInit) {
         pollInit = true;
         initMap();

         try {
            IS_KEY_DOWN = Class.forName("com.mojang.blaze3d.platform.InputConstants").getMethod("isKeyDown", int.class);
         } catch (Throwable var2) {
            Q.p("[Vexor 26.3] InputConstants.isKeyDown fehlt: " + var2);
         }

         try {
            GLFW_TO_SDL = Class.forName("org.lwjgl.glfw.GLFW").getMethod("vexorGlfwToSdlKey", int.class);
         } catch (Throwable var1) {
         }
      }
   }

   private static boolean rawDown(int var0) {
      try {
         return IS_KEY_DOWN != null && (Boolean)IS_KEY_DOWN.invoke(null, var0);
      } catch (Throwable var2) {
         return false;
      }
   }

   public static boolean isDown(int var0) {
      try {
         initPoll();
         if (var0 >= 1000) {
            return Dbg.mouseDown(var0 - 1000);
         }

         if (var0 >= 400) {
            return rawDown(var0 - 400);
         }

         Integer var1 = REV.get(var0);
         if (var1 == null && GLFW_TO_SDL != null) {
            int var2 = (Integer)GLFW_TO_SDL.invoke(null, var0);
            if (var2 >= 0) {
               var1 = var2;
            }
         }

         return var1 != null && rawDown(var1);
      } catch (Throwable var3) {
         return false;
      }
   }

   private static Integer sdlKeycode(int var0) {
      try {
         if (!sdlInit) {
            sdlInit = true;

            for (Method var4 : Class.forName("org.lwjgl.sdl.SDLKeyboard").getMethods()) {
               if (var4.getName().equals("SDL_GetKeyFromScancode") && var4.getParameterTypes().length >= 1 && var4.getParameterTypes()[0] == int.class) {
                  SDL_KEY_FROM_SC = var4;
                  break;
               }
            }
         }

         if (SDL_KEY_FROM_SC == null) {
            return null;
         }

         Class[] var6 = SDL_KEY_FROM_SC.getParameterTypes();
         Object[] var7 = new Object[var6.length];

         for (int var8 = 0; var8 < var6.length; var8++) {
            if (var8 == 0) {
               var7[var8] = var0;
            } else if (var6[var8] == short.class) {
               var7[var8] = (short)0;
            } else if (var6[var8] == int.class) {
               var7[var8] = 0;
            } else if (var6[var8] == boolean.class) {
               var7[var8] = Boolean.FALSE;
            } else {
               var7[var8] = null;
            }
         }

         Object var9 = SDL_KEY_FROM_SC.invoke(null, var7);
         return var9 instanceof Integer ? (Integer)var9 : null;
      } catch (Throwable var5) {
         return null;
      }
   }

   public static String label(int var0) {
      try {
         if (var0 >= 32 && var0 < 1000 && (var0 <= 348 || var0 >= 400)) {
            String var1 = LABELS.get(var0);
            if (var1 != null) {
               return var1;
            }

            initPoll();
            int var2 = var0 >= 400 ? var0 - 400 : REV.getOrDefault(var0, -1);
            String var3 = null;
            if (var2 >= 0) {
               Integer var4 = sdlKeycode(var2);
               if (var4 != null && var4 >= 33 && var4 < 1114111 && (var4 & 1610612736) == 0 && var4 != 127) {
                  var3 = new String(Character.toChars(Character.toUpperCase(var4)));
               }
            }

            if (var3 != null) {
               LABELS.put(var0, var3);
               return var3;
            } else {
               var3 = REMEMBERED.get(var0);
               if (var3 != null) {
                  return var3;
               } else {
                  return var0 >= 400 ? name(var0) : null;
               }
            }
         } else {
            return null;
         }
      } catch (Throwable var5) {
         return null;
      }
   }
}
