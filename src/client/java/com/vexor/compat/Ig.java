package com.vexor.compat;

import imgui.ImFont;
import imgui.ImGui;
import imgui.ImVec4;
import imgui.type.ImBoolean;
import java.util.Arrays;

public final class Ig {
   private static final int WINDOW = 0;
   private static final int CHILD = 1;
   private static final int POPUP = 2;
   private static final int TOOLTIP = 3;
   private static int[] kinds = new int[256];
   private static int[] idAt = new int[256];
   private static int[] colAt = new int[256];
   private static int[] varAt = new int[256];
   private static int[] fontAt = new int[256];
   private static int ids = 0;
   private static int cols = 0;
   private static int vars = 0;
   private static int fonts = 0;
   private static int size = 0;
   private static int disabled = 0;

   private Ig() {
   }

   private static void push(int var0) {
      if (size == kinds.length) {
         kinds = Arrays.copyOf(kinds, size * 2);
         idAt = Arrays.copyOf(idAt, size * 2);
         colAt = Arrays.copyOf(colAt, size * 2);
         varAt = Arrays.copyOf(varAt, size * 2);
         fontAt = Arrays.copyOf(fontAt, size * 2);
      }

      idAt[size] = ids;
      colAt[size] = cols;
      varAt[size] = vars;
      fontAt[size] = fonts;
      kinds[size++] = var0;
   }

   private static void pop() {
      if (size > 0) {
         size--;
      }
   }

   public static void reset() {
      size = 0;
      disabled = 0;
      ids = 0;
      cols = 0;
      vars = 0;
      fonts = 0;
   }

   public static void pushID(String var0) {
      ImGui.pushID(var0);
      ids++;
   }

   public static void pushID(int var0) {
      ImGui.pushID(var0);
      ids++;
   }

   public static void popID() {
      if (ids > 0) {
         ids--;
      }

      ImGui.popID();
   }

   public static void pushStyleColor(int var0, int var1) {
      ImGui.pushStyleColor(var0, var1);
      cols++;
   }

   public static void pushStyleColor(int var0, ImVec4 var1) {
      ImGui.pushStyleColor(var0, var1);
      cols++;
   }

   public static void popStyleColor() {
      if (cols > 0) {
         cols--;
         ImGui.popStyleColor();
      }
   }

   public static void popStyleColor(int var0) {
      var0 = Math.min(var0, cols);
      if (var0 > 0) {
         cols -= var0;
         ImGui.popStyleColor(var0);
      }
   }

   public static void pushStyleVar(int var0, float var1) {
      ImGui.pushStyleVar(var0, var1);
      vars++;
   }

   public static void pushStyleVar(int var0, float var1, float var2) {
      ImGui.pushStyleVar(var0, var1, var2);
      vars++;
   }

   public static void popStyleVar() {
      if (vars > 0) {
         vars--;
         ImGui.popStyleVar();
      }
   }

   public static void popStyleVar(int var0) {
      var0 = Math.min(var0, vars);
      if (var0 > 0) {
         vars -= var0;
         ImGui.popStyleVar(var0);
      }
   }

   public static void pushFont(ImFont var0) {
      ImGui.pushFont(var0);
      fonts++;
   }

   public static void popFont() {
      if (fonts > 0) {
         fonts--;
         ImGui.popFont();
      }
   }

   private static void popStylesTo(int var0, int var1, int var2) {
      int var3 = 0;

      while (fonts > var2 && var3++ < 1024) {
         fonts--;
         ImGui.popFont();
      }

      while (vars > var1 && var3++ < 4096) {
         vars--;
         ImGui.popStyleVar();
      }

      while (cols > var0 && var3++ < 8192) {
         cols--;
         ImGui.popStyleColor();
      }
   }

   private static void popIdsTo(int var0) {
      int var1 = 0;

      while (ids > var0 && var1++ < 4096) {
         ids--;
         ImGui.popID();
      }
   }

   public static boolean begin(String var0, int var1) {
      boolean var2 = ImGui.begin(var0, var1);
      push(0);
      return var2;
   }

   public static boolean begin(String var0, ImBoolean var1, int var2) {
      boolean var3 = ImGui.begin(var0, var1, var2);
      push(0);
      return var3;
   }

   public static boolean beginChild(String var0, float var1, float var2, boolean var3, int var4) {
      boolean var5 = ImGui.beginChild(var0, var1, var2, var3, var4);
      push(1);
      return var5;
   }

   public static boolean beginChild(String var0, float var1, float var2, boolean var3) {
      boolean var4 = ImGui.beginChild(var0, var1, var2, var3);
      push(1);
      return var4;
   }

   public static boolean beginPopup(String var0) {
      boolean var1 = ImGui.beginPopup(var0);
      if (var1) {
         push(2);
      }

      return var1;
   }

   public static boolean beginPopup(String var0, int var1) {
      boolean var2 = ImGui.beginPopup(var0, var1);
      if (var2) {
         push(2);
      }

      return var2;
   }

   public static void beginTooltip() {
      ImGui.beginTooltip();
      push(3);
   }

   public static void beginDisabled() {
      ImGui.beginDisabled();
      disabled++;
   }

   public static void beginDisabled(boolean var0) {
      ImGui.beginDisabled(var0);
      disabled++;
   }

   public static void endDisabled() {
      if (disabled > 0) {
         disabled--;
      }

      ImGui.endDisabled();
   }

   public static void end() {
      pop();
      ImGui.end();
   }

   public static void endChild() {
      pop();
      ImGui.endChild();
   }

   public static void endPopup() {
      pop();
      ImGui.endPopup();
   }

   public static void endTooltip() {
      pop();
      ImGui.endTooltip();
   }

   public static void unwind() {
      try {
         while (disabled > 0) {
            disabled--;
            ImGui.endDisabled();
         }

         int var0 = 0;

         while (size > 0 && var0++ < 512) {
            int var1 = kinds[--size];
            popStylesTo(colAt[size], varAt[size], fontAt[size]);
            popIdsTo(idAt[size]);
            switch (var1) {
               case 1:
                  ImGui.endChild();
                  break;
               case 2:
                  ImGui.endPopup();
                  break;
               case 3:
                  ImGui.endTooltip();
                  break;
               default:
                  ImGui.end();
            }
         }
      } catch (Throwable var2) {
         size = 0;
         disabled = 0;
         ids = 0;
         cols = 0;
         vars = 0;
         fonts = 0;
         Guard.report(var2, "Ig.unwind");
      }
   }

   private static void unwindTo(int var0, int var1) {
      try {
         while (disabled > var1) {
            disabled--;
            ImGui.endDisabled();
         }

         int var2 = 0;

         while (size > var0 && var2++ < 512) {
            int var3 = kinds[--size];
            popStylesTo(colAt[size], varAt[size], fontAt[size]);
            popIdsTo(idAt[size]);
            switch (var3) {
               case 1:
                  ImGui.endChild();
                  break;
               case 2:
                  ImGui.endPopup();
                  break;
               case 3:
                  ImGui.endTooltip();
                  break;
               default:
                  ImGui.end();
            }
         }
      } catch (Throwable var4) {
         size = Math.min(size, var0);
         disabled = Math.min(disabled, var1);
         Guard.report(var4, "Ig.unwindTo");
      }
   }

   public static void run(Runnable var0) {
      int var1 = size;
      int var2 = disabled;
      int var3 = cols;
      int var4 = vars;
      int var5 = fonts;
      int var6 = ids;

      try {
         var0.run();
      } catch (Throwable var10) {
         Diag.report(var10, "ImGui-Renderer " + var0.getClass().getName());
         unwindTo(var1, var2);

         try {
            popStylesTo(var3, var4, var5);
            popIdsTo(var6);
         } catch (Throwable var9) {
            cols = var3;
            vars = var4;
            fonts = var5;
            ids = var6;
         }
      }
   }

   public static void recoverAndEndFrame() {
      unwind();
      ImGui.endFrame();
   }
}
