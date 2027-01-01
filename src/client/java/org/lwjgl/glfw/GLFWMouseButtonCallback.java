package org.lwjgl.glfw;

public abstract class GLFWMouseButtonCallback extends org.lwjgl.glfw.VexorCallback implements org.lwjgl.glfw.GLFWMouseButtonCallbackI {
   public static org.lwjgl.glfw.GLFWMouseButtonCallback create(final org.lwjgl.glfw.GLFWMouseButtonCallbackI var0) {
      return var0 instanceof org.lwjgl.glfw.GLFWMouseButtonCallback var1 ? var1 : new org.lwjgl.glfw.GLFWMouseButtonCallback() {
         @Override
         public void invoke(long var1, int var3, int var4, int var5) {
            var0.invoke(var1, var3, var4, var5);
         }
      };
   }
}
