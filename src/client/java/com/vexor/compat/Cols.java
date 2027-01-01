package com.vexor.compat;

import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.type.ImString;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import net.vexor.client.module.impl.render.PinkWater;
import net.vexor.client.module.setting.BooleanSetting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public final class Cols {
   private static Field swField;
   private static Method swMethod;
   private static boolean swInit;
   private static Field atkField;
   private static boolean atkInit;
   private static Method arM;
   private static boolean arInit;
   private static Method keyM;
   private static Field itemReg;
   private static Method pathM;
   private static boolean tkInit;
   private static Method pcM1;
   private static Method pcM2;
   private static boolean pcInit;
   private static boolean nuLogged;
   private static final int MAX_TRACERS = 256;
   private static final double[] TRACER_POS = new double[MAX_TRACERS * 3];
   private static final int[] TRACER_COLOR = new int[MAX_TRACERS];
   private static int tracers;
   private static int trErr;
   private static String focusedId;
   private static int focusedFrame = -1;

   private Cols() {
   }

   private static int c(float var0) {
      int var1 = Math.round(var0 * 255.0F);
      return var1 < 0 ? 0 : Math.min(var1, 255);
   }

   public static Vector3fc waterFog(Vector3fc var0) {
      try {
         if (var0 == null) {
            return null;
         }

         int var1 = c(var0.x()) << 16 | c(var0.y()) << 8 | c(var0.z());
         int var2 = PinkWater.waterFog(var1);
         return new Vector3f((var2 >> 16 & 0xFF) / 255.0F, (var2 >> 8 & 0xFF) / 255.0F, (var2 & 0xFF) / 255.0F);
      } catch (Throwable var3) {
         Guard.report(var3, "Cols.waterFog");
         return var0;
      }
   }

   public static boolean swinging(Object var0) {
      try {
         if (!swInit) {
            swInit = true;
            Class var1 = var0.getClass();

            for (Class var2 = var1; var2 != null && swField == null && swMethod == null; var2 = var2.getSuperclass()) {
               for (String var6 : new String[]{"swinging", "isSwinging"}) {
                  try {
                     if (var6.startsWith("is")) {
                        swMethod = var2.getDeclaredMethod(var6);
                        swMethod.setAccessible(true);
                     } else {
                        swField = var2.getDeclaredField(var6);
                        swField.setAccessible(true);
                     }
                     break;
                  } catch (Throwable var9) {
                  }
               }

               if (swField == null && swMethod == null) {
                  try {
                     swField = var2.getDeclaredField("swingTime");
                     swField.setAccessible(true);
                  } catch (Throwable var8) {
                  }
               }
            }

            Q.p(
               "[Vexor 26.3] swinging -> "
                  + (swMethod != null ? "Methode " + swMethod.getName() : (swField != null ? "Feld " + swField.getName() : "nicht gefunden"))
            );
         }

         if (swMethod != null) {
            return (Boolean)swMethod.invoke(var0);
         }

         if (swField != null) {
            Object var11 = swField.get(var0);
            return var11 instanceof Boolean ? (Boolean)var11 : ((Number)var11).intValue() > 0;
         }
      } catch (Throwable var10) {
      }

      return false;
   }

   public static float attackTime(Object var0) {
      try {
         if (!atkInit) {
            atkInit = true;
            StringBuilder var1 = new StringBuilder();

            for (Class var2 = var0.getClass(); var2 != null; var2 = var2.getSuperclass()) {
               for (Field var6 : var2.getDeclaredFields()) {
                  if (var6.getType() == float.class && !Modifier.isStatic(var6.getModifiers())) {
                     var1.append(var6.getName()).append(' ');
                     String var7 = var6.getName().toLowerCase();
                     if (atkField == null
                        && (
                           var7.equals("attacktime")
                              || var7.equals("attackanim")
                              || var7.equals("swingprogress")
                              || var7.equals("attackprogress")
                              || var7.equals("swingtime")
                              || var7.equals("swing")
                              || var7.equals("swinganimation")
                        )) {
                        atkField = var6;
                        var6.setAccessible(true);
                     }
                  }
               }
            }

            Q.p("[Vexor 26.3] attackTime -> " + (atkField != null ? "Feld " + atkField.getName() : "nicht gefunden") + "; float-Felder: " + var1);
         }

         if (atkField != null) {
            return atkField.getFloat(var0);
         }
      } catch (Throwable var8) {
      }

      return 0.0F;
   }

   public static float partialTick(Object camera) {
      return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
   }

   public static Object attackRange(Object var0) {
      try {
         if (!arInit) {
            arInit = true;
            StringBuilder var1 = new StringBuilder();

            for (Method var5 : var0.getClass().getMethods()) {
               if (var5.getParameterCount() == 0) {
                  String var6 = var5.getReturnType().getSimpleName();
                  if (var6.equals("AttackRange") && arM == null) {
                     arM = var5;
                  }

                  String var7 = var5.getName().toLowerCase();
                  if (var7.contains("attack") || var7.contains("range") || var7.contains("reach")) {
                     var1.append(var5.getName()).append(':').append(var6).append(' ');
                  }
               }
            }

            Q.p("[Vexor 26.3] attackRange -> " + (arM != null ? "Methode " + arM.getName() : "nicht gefunden") + "; Kandidaten: " + var1);
         }

         if (arM != null) {
            return arM.invoke(var0);
         }
      } catch (Throwable var8) {
      }

      return null;
   }

   public static boolean toolKind(Object var0, String var1) {
      if (var0 == null) {
         return false;
      }

      try {
         if (!tkInit) {
            tkInit = true;
            Class var2 = Class.forName("net.minecraft.core.registries.BuiltInRegistries");
            Object var3 = var2.getField("ITEM").get(null);

            for (Method var7 : var3.getClass().getMethods()) {
               if (var7.getName().equals("getKey") && var7.getParameterCount() == 1) {
                  keyM = var7;
                  break;
               }
            }

            itemReg = var2.getField("ITEM");
         }

         Object var9 = keyM.invoke(itemReg.get(null), var0);
         if (pathM == null) {
            pathM = var9.getClass().getMethod("getPath");
         }

         return ((String)pathM.invoke(var9)).endsWith(var1);
      } catch (Throwable var8) {
         return false;
      }
   }

   public static void openPath(Object var0, Path var1) {
      try {
         if (var1 == null) {
            return;
         }

         try {
            Files.createDirectories(var1);
         } catch (Throwable var4) {
         }

         String var2 = System.getProperty("os.name", "").toLowerCase();
         ProcessBuilder var3;
         if (var2.contains("win")) {
            var3 = new ProcessBuilder("explorer.exe", var1.toAbsolutePath().toString());
         } else if (var2.contains("mac")) {
            var3 = new ProcessBuilder("open", var1.toAbsolutePath().toString());
         } else {
            var3 = new ProcessBuilder("xdg-open", var1.toAbsolutePath().toString());
         }

         var3.start();
      } catch (Throwable var5) {
         Q.p("[Vexor 26.3] Ordner oeffnen fehlgeschlagen: " + var5);
      }
   }

   public static void openUri(Object var0, String var1) {
      try {
         String var2 = System.getProperty("os.name", "").toLowerCase();
         ProcessBuilder var3;
         if (var2.contains("win")) {
            var3 = new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", var1);
         } else if (var2.contains("mac")) {
            var3 = new ProcessBuilder("open", var1);
         } else {
            var3 = new ProcessBuilder("xdg-open", var1);
         }

         var3.start();
      } catch (Throwable var4) {
         Q.p("[Vexor 26.3] Link oeffnen fehlgeschlagen: " + var4);
      }
   }

   /** 26.3: Der Chat gehoert zum HUD (Gui.hud) und nicht mehr direkt zu Gui. */
   public static Object chat(Object gui) {
      return gui instanceof Gui found ? found.hud.getChat() : null;
   }

   public static void chatAdd(Object chat, Object text) {
      if (chat instanceof ChatComponent found && text instanceof Component line) {
         found.addClientSystemMessage(line);
      }
   }

   /** 26.3: Auch die Zeile ueber der Schnellleiste gehoert zum HUD. */
   public static void overlay(Object gui, Object text, boolean animate) {
      if (gui instanceof Gui found && text instanceof Component line) {
         found.hud.setOverlayMessage(line, animate);
      }
   }

   public static void piercing(Object var0, Object var1) {
      try {
         if (!pcInit) {
            pcInit = true;

            for (Method var5 : var0.getClass().getMethods()) {
               if (var5.getName().equals("piercingAttack")) {
                  if (var5.getParameterCount() == 1) {
                     pcM1 = var5;
                  } else if (var5.getParameterCount() == 2) {
                     pcM2 = var5;
                  }
               }
            }

            Q.p("[Vexor 26.3] piercingAttack -> " + (pcM1 != null ? pcM1 : pcM2));
         }

         if (pcM1 != null) {
            pcM1.invoke(var0, var1);
            return;
         }

         if (pcM2 != null) {
            Object var15 = null;

            try {
               Class var16 = Class.forName("net.minecraft.client.Minecraft");
               Object var17 = var16.getMethod("getInstance").invoke(null);
               Object var18 = var16.getField("player").get(var17);
               Object var6 = var18.getClass().getMethod("getMainHandItem").invoke(var18);
               Object var7 = Class.forName("net.minecraft.core.component.DataComponents").getField("SWING_ANIMATION").get(null);

               for (Method var11 : var6.getClass().getMethods()) {
                  if (var11.getName().equals("get") && var11.getParameterCount() == 1) {
                     var15 = var11.invoke(var6, var7);
                     break;
                  }
               }

               if (var15 == null) {
                  try {
                     var15 = pcM2.getParameterTypes()[0].getField("DEFAULT").get(null);
                  } catch (Throwable var12) {
                  }
               }
            } catch (Throwable var13) {
            }

            if (pcM2.getParameterTypes()[0].getSimpleName().equals("SwingAnimation")) {
               pcM2.invoke(var0, var15, var1);
            } else {
               pcM2.invoke(var0, var1, var15);
            }
         }
      } catch (Throwable var14) {
         Q.p("[Vexor 26.3] piercingAttack fehlgeschlagen: " + var14);
      }
   }

   public static void needsUpdate(Object var0) {
      try {
         if (var0 == null) {
            return;
         }

         for (Method var4 : var0.getClass().getMethods()) {
            if (var4.getParameterCount() == 0 && (var4.getName().equals("needsUpdate") || var4.getName().equals("allChanged"))) {
               var4.invoke(var0);
               return;
            }
         }

         for (Method var14 : var0.getClass().getMethods()) {
            if (var14.getParameterCount() == 0 && var14.getName().toLowerCase().contains("occlusiongraph")) {
               Object var5 = var14.invoke(var0);
               if (var5 != null) {
                  for (Method var9 : var5.getClass().getMethods()) {
                     if (var9.getParameterCount() == 0 && (var9.getName().equals("invalidate") || var9.getName().equals("needsFullUpdate"))) {
                        var9.invoke(var5);
                        return;
                     }
                  }
               }
            }
         }

         if (!nuLogged) {
            nuLogged = true;
            Q.p("[Vexor 26.3] LevelRenderer.needsUpdate: kein Ersatz gefunden");
         }
      } catch (Throwable var10) {
         if (!nuLogged) {
            nuLogged = true;
            Q.p("[Vexor 26.3] needsUpdate-Ersatz: " + var10);
         }
      }
   }

   public static boolean shouldOutline() {
      return !Compat.hideGui(null);
   }

   /** Linie, die an "near" beginnt und dreimal so lang ist wie die Strecke bis "far"; immer im Vordergrund. */
   public static void gizmoLine(Object far, Object near, Object from, int argb, float width) {
      if (far instanceof Vec3 a && near instanceof Vec3 b && from instanceof Vec3 start) {
         Vec3 end = new Vec3(b.x + (a.x - b.x) * 3.0, b.y + (a.y - b.y) * 3.0, b.z + (a.z - b.z) * 3.0);
         Gizmos.line(end, start, argb >>> 24 == 0 ? argb | 0xFF000000 : argb, width).setAlwaysOnTop();
      }
   }

   public static void gizmoLineIf(boolean draw, Object far, Object near, Object from, int argb, float width) {
      if (draw) {
         gizmoLine(far, near, from, argb, width);
      }
   }

   public static int vipColor(int color, Object entity, Object overlay) {
      return entity instanceof Player && overlay instanceof BooleanSetting on && on.get() ? -14276 : color;
   }

   public static void tracerFrame() {
      tracers = 0;
   }

   public static void queueTracer(boolean active, Object target, int argb) {
      if (active && tracers < MAX_TRACERS && target instanceof Vec3 at) {
         int p = tracers * 3;
         TRACER_POS[p] = at.x;
         TRACER_POS[p + 1] = at.y;
         TRACER_POS[p + 2] = at.z;
         TRACER_COLOR[tracers++] = argb >>> 24 == 0 ? argb | 0xFF000000 : argb;
      }
   }

   /** true, solange fuer dieses Bild Tracer-Linien vorgemerkt sind. */
   public static boolean hasTracers() {
      return tracers > 0;
   }

   public static void tracersHud(ImDrawList dl, float width, float height) {
      if (tracers == 0 || dl == null || width < 10.0F || height < 10.0F) {
         return;
      }

      Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
      if (camera == null || !camera.isInitialized()) {
         return;
      }

      double fov = camera.getFov();
      if (!(fov > 5.0) || !(fov < 170.0)) {
         fov = 70.0;
      }

      Vec3 eye = camera.position();
      Vector3fc forward = camera.forwardVector();
      Vector3fc left = camera.leftVector();
      Vector3fc up = camera.upVector();
      double midX = width / 2.0;
      double midY = height / 2.0;
      double tan = Math.tan(Math.toRadians(fov) / 2.0);
      double aspect = (double)width / height;
      double margin = 6.0;
      float thickness = (float)Math.max(1.0, height / 1080.0 * 1.5);

      for (int i = 0; i < tracers; i++) {
         double dx = TRACER_POS[i * 3] - eye.x;
         double dy = TRACER_POS[i * 3 + 1] - eye.y;
         double dz = TRACER_POS[i * 3 + 2] - eye.z;
         double depth = dx * forward.x() + dy * forward.y() + dz * forward.z();
         double side = dx * left.x() + dy * left.y() + dz * left.z();
         double rise = dx * up.x() + dy * up.y() + dz * up.z();
         boolean behind = depth < 0.05;
         double nx;
         double ny;
         if (!behind) {
            nx = -side / (depth * tan * aspect);
            ny = rise / (depth * tan);
         } else {
            double length = Math.hypot(side, rise);
            if (length < 1.0E-6) {
               nx = 0.0;
               ny = -1.0;
            } else {
               nx = -side / length;
               ny = rise / length;
            }
         }

         double px = nx * midX;
         double py = -ny * midY;
         double reach = Double.MAX_VALUE;
         if (px > 1.0E-9) {
            reach = Math.min(reach, (width - margin - midX) / px);
         } else if (px < -1.0E-9) {
            reach = Math.min(reach, (margin - midX) / px);
         }

         if (py > 1.0E-9) {
            reach = Math.min(reach, (height - margin - midY) / py);
         } else if (py < -1.0E-9) {
            reach = Math.min(reach, (margin - midY) / py);
         }

         if (reach != Double.MAX_VALUE) {
            double k = behind ? reach : Math.min(1.0, reach);
            int argb = TRACER_COLOR[i];
            int abgr = argb & 0xFF00FF00 | (argb & 0xFF) << 16 | argb >> 16 & 0xFF;
            dl.addLine((float)midX, (float)midY, (float)(midX + px * k), (float)(midY + py * k), abgr, thickness);
         }
      }
   }

   public static boolean textBox(String var0, ImString var1, int var2) {
      return enter(var2, box(var0, "", var1, (var2 & 1024) != 0), var0);
   }

   public static boolean textBox2(String var0, ImString var1) {
      return box(var0, "", var1, false);
   }

   public static boolean searchBoxF(String var0, String var1, ImString var2, int var3) {
      return enter(var3, box(var0, var1, var2, (var3 & 1024) != 0), var0);
   }

   private static boolean enter(int var0, boolean var1, String var2) {
      if ((var0 & 64) == 0) {
         return var1;
      }

      try {
         return var2.equals(focusedId) && (ImGui.isKeyPressed(525) || ImGui.isKeyPressed(627));
      } catch (Throwable var4) {
         return false;
      }
   }

   /** Ob in diesem Bild ein eigenes Textfeld mit Cursor gezeichnet wurde. */
   public static boolean textFocus() {
      return focusedId != null && focusedFrame == ImGui.getFrameCount();
   }

   public static boolean searchBox(String var0, String var1, ImString var2) {
      return box(var0, var1, var2, false);
   }

   private static boolean box(String var0, String var1, ImString var2, boolean var3) {
      boolean var4 = false;

      try {
         float var5 = Math.max(40.0F, ImGui.calcItemWidth());
         float var6 = ImGui.getFrameHeight();
         boolean var7 = ImGui.invisibleButton(var0, var5, var6);
         boolean var8 = ImGui.isItemHovered();
         if (var7) {
            focusedId = var0;
         } else if (ImGui.isMouseClicked(0) && !var8 && var0.equals(focusedId)) {
            focusedId = null;
         }

         boolean var9 = var0.equals(focusedId);
         String var10 = var2.get();
         if (var9) {
            focusedFrame = ImGui.getFrameCount();
         }

         if (!var9) {
            if (focusedId == null) {
               Keys.drainTyped();
            }
         } else {
            String var11 = Keys.drainTyped();
            if (var11 != null) {
               StringBuilder var12 = new StringBuilder(var10);

               for (int var13 = 0; var13 < var11.length(); var13++) {
                  char var14 = var11.charAt(var13);
                  if (var14 == '\b') {
                     if (var12.length() > 0) {
                        var12.setLength(var12.length() - 1);
                     }
                  } else if (var14 >= ' ' && var12.length() < 120) {
                     var12.append(var14);
                  }
               }

               String var25 = var12.toString();
               if (!var25.equals(var10)) {
                  var2.set(var25);
                  var10 = var25;
                  var4 = true;
               }
            }
         }

         ImVec2 var23 = ImGui.getItemRectMin();
         ImVec2 var24 = ImGui.getItemRectMax();
         ImDrawList var26 = ImGui.getWindowDrawList();
         float var27 = ImGui.getStyle().getFrameRounding();
         int var15 = ImGui.getColorU32(7);
         var26.addRectFilled(var23.x, var23.y, var24.x, var24.y, var15, var27);
         var26.addRect(var23.x, var23.y, var24.x, var24.y, var9 ? -631669 : 1442840575, var27, 0, var9 ? 1.6F : 1.0F);
         float var16 = 7.0F;
         float var17 = var24.x - var23.x - var16 * 2.0F;
         String var18 = var3 ? "*".repeat(var10.length()) : var10;

         while (var18.length() > 1 && ImGui.calcTextSize(var18).x > var17) {
            var18 = var18.substring(1);
         }

         float var19 = var23.y + (var6 - ImGui.getTextLineHeight()) / 2.0F;
         if (var10.isEmpty() && !var9) {
            var26.addText(var23.x + var16, var19, ImGui.getColorU32(1), var1);
         } else {
            int var20 = ImGui.getColorU32(0);
            var26.addText(var23.x + var16, var19, var20, var18);
            if (var9 && System.currentTimeMillis() / 500L % 2L == 0L) {
               float var21 = var23.x + var16 + ImGui.calcTextSize(var18).x + 1.0F;
               var26.addLine(var21, var23.y + 4.0F, var21, var24.y - 4.0F, var20, 1.3F);
            }
         }
      } catch (Throwable var22) {
         if (trErr++ < 3) {
            Q.p("[Vexor 26.3] searchBox Fehler: " + var22);
         }
      }

      return var4;
   }
}
