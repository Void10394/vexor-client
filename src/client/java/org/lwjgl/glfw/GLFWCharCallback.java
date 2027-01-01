package org.lwjgl.glfw;

public abstract class GLFWCharCallback extends org.lwjgl.glfw.VexorCallback implements org.lwjgl.glfw.GLFWCharCallbackI {
   public static org.lwjgl.glfw.GLFWCharCallback create(final org.lwjgl.glfw.GLFWCharCallbackI var0) {
      return var0 instanceof org.lwjgl.glfw.GLFWCharCallback var1 ? var1 : new org.lwjgl.glfw.GLFWCharCallback() {
         @Override
         public void invoke(long var1, int var3) {
            var0.invoke(var1, var3);
         }
      };
   }
}
