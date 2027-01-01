package org.lwjgl.glfw;

public abstract class GLFWWindowSizeCallback extends org.lwjgl.glfw.VexorCallback implements org.lwjgl.glfw.GLFWWindowSizeCallbackI {
   public static org.lwjgl.glfw.GLFWWindowSizeCallback create(final org.lwjgl.glfw.GLFWWindowSizeCallbackI var0) {
      return var0 instanceof org.lwjgl.glfw.GLFWWindowSizeCallback var1 ? var1 : new org.lwjgl.glfw.GLFWWindowSizeCallback() {
         @Override
         public void invoke(long var1, int var3, int var4) {
            var0.invoke(var1, var3, var4);
         }
      };
   }
}
