package org.lwjgl.glfw;

public class GLFWVidMode {
   private final int w;
   private final int h;

   public GLFWVidMode(int var1, int var2) {
      this.w = var1;
      this.h = var2;
   }

   public int width() {
      return this.w;
   }

   public int height() {
      return this.h;
   }

   public int refreshRate() {
      return 60;
   }
}
