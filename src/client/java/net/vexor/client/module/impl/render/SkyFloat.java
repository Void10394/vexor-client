package net.vexor.client.module.impl.render;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SkyFloat {
   private static final Logger LOG = LoggerFactory.getLogger(SkyFloat.class);
   private static SkyCanvas canvas;
   private static float opacity;
   private static boolean pending;
   private static boolean broken;
   private static Matrix4f override;
   private static ProjectionMatrixBuffer buffer;
   private static float viewV;
   private static long viewVAt;

   private SkyFloat() {
   }

   public static float elevate(float var0, float var1, long var2, float var4, boolean var5) {
      if (viewVAt != 0L && var2 - viewVAt <= 300000000L) {
         viewV = viewV + (var1 - viewV) * Math.min(1.0F, var4 * 2.4F);
      } else {
         viewV = var1;
      }

      viewVAt = var2;
      if (!var5) {
         return var0;
      }

      float var6 = Math.max(-45.0F, Math.min(60.0F, viewV));
      float var7 = (float)Math.sin(var2 % 3600000000000L * 1.15E-9) * 0.5F;
      return var0 + 3.0F + var6 + var7;
   }

   public static float sway(float var0, float var1, float var2) {
      return var0 + (float)Math.sin(var1 * 0.9F + var2) * 0.0011F;
   }

   public static void discard() {
      if (pending) {
         pending = false;
         if (canvas != null) {
            canvas.clear();
         }
      }
   }

   public static void queue(SkyCanvas var0, float var1) {
      if (broken) {
         var0.clear();
      } else {
         canvas = var0;
         opacity = var1;
         pending = true;
      }
   }

   static Matrix4f view() {
      Matrix4f var0 = override;
      return (Matrix4f)(var0 != null ? var0 : RenderSystem.getModelViewStack());
   }

   public static void flushOverlay(Matrix4f var0, Matrix4f var1) {
      if (pending && canvas != null) {
         pending = false;
         SkyCanvas var2 = canvas;
         boolean var3 = false;

         try {
            if (buffer == null) {
               buffer = new ProjectionMatrixBuffer("vexor sky lyrics");
            }

            RenderSystem.backupProjectionMatrix();
            var3 = true;
            RenderSystem.setProjectionMatrix(buffer.getBuffer(var1), ProjectionType.PERSPECTIVE);
            override = var0;
            var2.flush(opacity);
         } catch (RuntimeException var8) {
            broken = true;
            var2.clear();
            String var10001 = "[Fps Extra] Floating lyrics stopped drawing";
         } finally {
            override = null;
            if (var3) {
               RenderSystem.restoreProjectionMatrix();
            }
         }
      }
   }
}
