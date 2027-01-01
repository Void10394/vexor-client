package com.vexor.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.ByteBuffer;

public final class Fmt {
   private static Object rgba8;
   private static boolean tried;
   private static boolean wImgWarned;
   private static boolean wBbWarned;
   private static Method clearM;
   private static boolean clearFailed;
   private static Class<?> v4;
   private static Method clearRM;
   private static boolean clearRFailed;

   private Fmt() {
   }

   public static Object depth32() {
      try {
         Class var0 = Class.forName("com.mojang.renderpearl.api.GpuFormat");

         for (String var4 : new String[]{"DEPTH32", "D32_FLOAT", "D32"}) {
            try {
               Field var5 = var0.getDeclaredField(var4);
               var5.setAccessible(true);
               return var5.get(null);
            } catch (NoSuchFieldException var6) {
            }
         }
      } catch (Throwable var7) {
         throw new IllegalStateException(var7);
      }

      throw new IllegalStateException("GpuFormat Tiefenformat nicht gefunden");
   }

   public static synchronized Object rgba8() {
      if (rgba8 != null) {
         return rgba8;
      }

      if (!tried) {
         tried = true;

         try {
            Class var0 = Class.forName("com.mojang.renderpearl.api.GpuFormat");
            Object var1 = null;
            String var2 = null;
            StringBuilder var3 = new StringBuilder();

            for (Field var7 : var0.getDeclaredFields()) {
               if (Modifier.isStatic(var7.getModifiers()) && var7.getType() == var0) {
                  var7.setAccessible(true);
                  String var8 = var7.getName();
                  var3.append(var8).append(' ');
                  if (var8.equals("RGBA8")) {
                     var1 = var7.get(null);
                     var2 = var8;
                     break;
                  }

                  if (var8.startsWith("RGBA8") && (var2 == null || var8.contains("UNORM") && !var2.contains("UNORM"))) {
                     var1 = var7.get(null);
                     var2 = var8;
                  }
               }
            }

            Q.p("[Vexor 26.3] GpuFormat-Felder: " + var3 + " -> benutzt: " + var2);
            rgba8 = var1;
         } catch (Throwable var9) {
            Q.p("[Vexor 26.3] GpuFormat-Lookup fehlgeschlagen: " + var9);
         }
      }

      if (rgba8 == null) {
         throw new IllegalStateException("GpuFormat RGBA8 nicht gefunden (siehe Log)");
      } else {
         return rgba8;
      }
   }

   private static Method findWrite(Class<?> var0, Class<?> var1, int var2) {
      for (Method var6 : var0.getMethods()) {
         if (var6.getName().equals("writeToTexture")) {
            Class[] var7 = var6.getParameterTypes();
            if (var7.length == 2 + var2 && var7[1] == var1) {
               boolean var8 = true;

               for (int var9 = 2; var9 < var7.length; var9++) {
                  if (var7[var9] != int.class) {
                     var8 = false;
                  }
               }

               if (var8) {
                  return var6;
               }
            }
         }
      }

      return null;
   }

   public static void writeImg(Object var0, Object var1, Object var2, int var3, int var4, int var5, int var6, int var7, int var8, int var9, int var10) {
      try {
         Class var11 = var0.getClass();
         Class var12 = var2.getClass();
         if (var3 == 0 && var4 == 0 && var5 == 0 && var6 == 0) {
            for (Method var16 : var11.getMethods()) {
               if (var16.getName().equals("writeToTexture") && var16.getParameterCount() == 2 && var16.getParameterTypes()[1] == var12) {
                  var16.invoke(var0, var1, var2);
                  return;
               }
            }
         }

         Method var18 = findWrite(var11, var12, 4);
         if (var18 != null) {
            var18.invoke(var0, var1, var2, var3, var4, var5, var6);
         } else {
            throw new NoSuchMethodError("writeToTexture(GpuTexture, NativeImage, ...) passende Variante fehlt");
         }
      } catch (Throwable var17) {
         if (!wImgWarned) {
            wImgWarned = true;
            Q.p("[Vexor 26.3] writeToTexture(NativeImage) fehlgeschlagen (wird uebersprungen): " + var17);
         }
      }
   }

   public static void writeBB(Object var0, Object var1, Object var2, Object var3, int var4, int var5, int var6, int var7, int var8, int var9) {
      try {
         Method var10 = findWrite(var0.getClass(), ByteBuffer.class, 6);
         if (var10 == null) {
            throw new NoSuchMethodError("writeToTexture(GpuTexture, ByteBuffer, 6 ints) fehlt");
         }

         var10.invoke(var0, var1, var2, var4, var5, var6, var7, var8, var9);
      } catch (Throwable var11) {
         if (!wBbWarned) {
            wBbWarned = true;
            Q.p("[Vexor 26.3] writeToTexture(ByteBuffer) fehlgeschlagen (wird uebersprungen): " + var11);
         }
      }
   }

   public static void clear(Object var0, Object var1, int var2, Object var3, double var4) {
      try {
         if (clearM == null) {
            if (clearFailed) {
               return;
            }

            v4 = Class.forName("org.joml.Vector4f");
            Method[] var6 = var0.getClass().getMethods();
            int var7 = var6.length;
            int var8 = 0;

            while (true) {
               if (var8 < var7) {
                  Method var9 = var6[var8];
                  Class[] var10 = var9.getParameterTypes();
                  if (!var9.getName().equals("clearColorAndDepthTextures") || var10.length != 4 || !var10[1].isAssignableFrom(v4) || var10[3] != double.class) {
                     var8++;
                     continue;
                  }

                  clearM = var9;
               }

               if (clearM == null) {
                  clearFailed = true;
                  Q.p("[Vexor 26.3] clearColorAndDepthTextures(…,Vector4fc,…) nicht gefunden");
                  return;
               }

               clearM.setAccessible(true);
               break;
            }
         }

         float var12 = (var2 >>> 24 & 0xFF) / 255.0F;
         float var13 = (var2 >>> 16 & 0xFF) / 255.0F;
         float var14 = (var2 >>> 8 & 0xFF) / 255.0F;
         float var15 = (var2 & 0xFF) / 255.0F;
         Object var16 = v4.getConstructor(float.class, float.class, float.class, float.class).newInstance(var13, var14, var15, var12);
         clearM.invoke(var0, var1, var16, var3, var4);
      } catch (Throwable var11) {
         if (!clearFailed) {
            clearFailed = true;
            Q.p("[Vexor 26.3] clear fehlgeschlagen: " + var11);
         }
      }
   }

   public static void clearR(Object var0, Object var1, int var2, Object var3, double var4, int var6, int var7, int var8, int var9) {
      try {
         if (clearRM == null) {
            if (clearRFailed) {
               clear(var0, var1, var2, var3, var4);
               return;
            }

            Class var10 = Class.forName("org.joml.Vector4f");
            Method[] var11 = var0.getClass().getMethods();
            int var12 = var11.length;
            int var13 = 0;

            while (true) {
               if (var13 < var12) {
                  Method var14 = var11[var13];
                  Class[] var15 = var14.getParameterTypes();
                  if (!var14.getName().equals("clearColorAndDepthTextures")
                     || var15.length != 9
                     || !var15[1].isAssignableFrom(var10)
                     || var15[3] != double.class) {
                     var13++;
                     continue;
                  }

                  clearRM = var14;
               }

               if (clearRM == null) {
                  clearRFailed = true;
                  Q.p("[Vexor 26.3] clearColorAndDepthTextures mit Region nicht gefunden, nutze Voll-Clear");
                  clear(var0, var1, var2, var3, var4);
                  return;
               }

               clearRM.setAccessible(true);
               Q.p("[Vexor 26.3] clearColorAndDepthTextures-Region: " + clearRM);
               break;
            }
         }

         float var17 = (var2 >>> 24 & 0xFF) / 255.0F;
         float var18 = (var2 >>> 16 & 0xFF) / 255.0F;
         float var19 = (var2 >>> 8 & 0xFF) / 255.0F;
         float var20 = (var2 & 0xFF) / 255.0F;
         Object var21 = Class.forName("org.joml.Vector4f")
            .getConstructor(float.class, float.class, float.class, float.class)
            .newInstance(var18, var19, var20, var17);
         clearRM.invoke(var0, var1, var21, var3, var4, var6, var7, var8, var9, 0);
      } catch (Throwable var16) {
         if (!clearRFailed) {
            clearRFailed = true;
            Q.p("[Vexor 26.3] clearR fehlgeschlagen: " + var16);
         }
      }
   }
}
