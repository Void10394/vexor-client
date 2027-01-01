package org.lwjgl.glfw;

public abstract class GLFWScrollCallback extends org.lwjgl.glfw.VexorCallback implements org.lwjgl.glfw.GLFWScrollCallbackI {
   public static org.lwjgl.glfw.GLFWScrollCallback create(final org.lwjgl.glfw.GLFWScrollCallbackI var0) {
      return var0 instanceof org.lwjgl.glfw.GLFWScrollCallback var1 ? var1 : new org.lwjgl.glfw.GLFWScrollCallback() {
         @Override
         public void invoke(long var1, double var3, double var5) {
            var0.invoke(var1, var3, var5);
         }
      };
   }
}
