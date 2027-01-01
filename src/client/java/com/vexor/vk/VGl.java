package com.vexor.vk;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.opengl.GlStateManager;
import com.mojang.renderpearl.backend.opengl.GlTexture;
import com.vexor.compat.Backend;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;

/**
 * Weiche fuer alle OpenGL-Aufrufe der Vexor-Oberflaeche.
 *
 * tools/GlRedirect lenkt die Aufrufe beim Bauen hierher um. Texturen landen in {@link VkTextures} und laufen ueber die
 * Grafik-API des Spiels, reine Zustandsaufrufe entfallen. Unter Vulkan gibt es keinen GL-Kontext, dort wuerde ein
 * direkter Aufruf die ganze JVM beenden. Nur mit -Dvexor.oldgl=true geht unter OpenGL alles direkt an LWJGL.
 */
public final class VGl {
   private VGl() {
   }

   public static int glId(GpuTexture texture) {
      if (Backend.device()) {
         return VkTextures.idOf(texture);
      }

      return texture instanceof GlTexture gl ? gl.glId() : 0;
   }

   /** Wie {@link #glId}, fuer selbst gezeichnete Symbole: ihre Farben sind schon mit der Deckkraft verrechnet. */
   public static int premultipliedId(GpuTexture texture) {
      return Backend.device() ? VkTextures.premultipliedIdOf(texture) : glId(texture);
   }

   public static int glGenTextures() {
      return Backend.device() ? VkTextures.create() : GL11.glGenTextures();
   }

   public static void glDeleteTextures(int id) {
      if (Backend.device()) {
         VkTextures.delete(id);
      } else {
         GL11.glDeleteTextures(id);
      }
   }

   public static boolean glIsTexture(int id) {
      return Backend.device() ? VkTextures.exists(id) : GL11.glIsTexture(id);
   }

   public static void glBindTexture(int target, int id) {
      if (Backend.device()) {
         VkTextures.bind(id);
      } else {
         GL11.glBindTexture(target, id);
      }
   }

   public static void glTexImage2D(int target, int level, int internal, int width, int height, int border, int format, int type, ByteBuffer pixels) {
      if (!Backend.device()) {
         GL11.glTexImage2D(target, level, internal, width, height, border, format, type, pixels);
      } else if (level == 0 && format == 6408 && type == 5121) {
         VkTextures.upload(width, height, pixels);
      }
   }

   public static void glTexParameteri(int target, int name, int value) {
      if (!Backend.device()) {
         GL11.glTexParameteri(target, name, value);
      } else if (name == 10241) {
         VkTextures.minFilter(value);
      } else if (name == 10240) {
         VkTextures.magFilter(value);
      }
   }

   public static int glGetTexLevelParameteri(int target, int level, int name) {
      if (!Backend.device()) {
         return GL11.glGetTexLevelParameteri(target, level, name);
      }

      return name == 4096 ? VkTextures.width() : name == 4097 ? VkTextures.height() : 0;
   }

   public static void glGenerateMipmap(int target) {
      if (!Backend.device()) {
         GL30.glGenerateMipmap(target);
      }
   }

   public static int glGetInteger(int name) {
      if (!Backend.device()) {
         return GL11.glGetInteger(name);
      }

      return switch (name) {
         case 32873 -> VkTextures.bound();
         case 34016 -> 33984;
         case 3379 -> 16384;
         case 3317 -> 4;
         default -> 0;
      };
   }

   public static void glGetIntegerv(int name, int[] out) {
      if (!Backend.device()) {
         GL11.glGetIntegerv(name, out);
      } else if (name == 2978 && out.length >= 4) {
         Window window = Minecraft.getInstance().getWindow();
         out[0] = 0;
         out[1] = 0;
         out[2] = window.getWidth();
         out[3] = window.getHeight();
      }
   }

   public static String glGetString(int name) {
      return Backend.vulkan() ? "Vulkan" : GL11.glGetString(name);
   }

   public static void glPixelStorei(int name, int value) {
      if (!Backend.device()) {
         GL11.glPixelStorei(name, value);
      }
   }

   /** Unter Vulkan muss der laufende Befehlspuffer abgeschickt sein, bevor jemand auf einen Fence daraus wartet. */
   public static void glFlush() {
      if (Backend.vulkan()) {
         RenderSystem.getDevice().createCommandEncoder().submit();
      } else {
         GL11.glFlush();
      }
   }

   public static void glViewport(int x, int y, int width, int height) {
      if (!Backend.device()) {
         GL11.glViewport(x, y, width, height);
      }
   }

   public static void glBindBuffer(int target, int buffer) {
      if (!Backend.device()) {
         GL15.glBindBuffer(target, buffer);
      }
   }

   public static void glBindFramebuffer(int target, int framebuffer) {
      if (!Backend.device()) {
         GL30.glBindFramebuffer(target, framebuffer);
      }
   }

   public static void _activeTexture(int unit) {
      if (!Backend.device()) {
         GlStateManager._activeTexture(unit);
      }
   }

   public static void _bindTexture(int id) {
      if (!Backend.device()) {
         GlStateManager._bindTexture(id);
      }
   }

   public static void _pixelStore(int name, int value) {
      if (!Backend.device()) {
         GlStateManager._pixelStore(name, value);
      }
   }

   public static void _viewport(int x, int y, int width, int height) {
      if (!Backend.device()) {
         GlStateManager._viewport(x, y, width, height);
      }
   }

   public static void clearGlErrors() {
      if (!Backend.device()) {
         GlStateManager.clearGlErrors();
      }
   }
}
