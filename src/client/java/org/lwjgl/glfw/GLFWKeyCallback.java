package org.lwjgl.glfw;

public abstract class GLFWKeyCallback extends org.lwjgl.glfw.VexorCallback implements org.lwjgl.glfw.GLFWKeyCallbackI {
   public static org.lwjgl.glfw.GLFWKeyCallback create(final org.lwjgl.glfw.GLFWKeyCallbackI var0) {
      return var0 instanceof org.lwjgl.glfw.GLFWKeyCallback var1 ? var1 : new org.lwjgl.glfw.GLFWKeyCallback() {
         @Override
         public void invoke(long var1, int var3, int var4, int var5, int var6) {
            var0.invoke(var1, var3, var4, var5, var6);
         }
      };
   }
}
