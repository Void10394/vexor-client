package org.lwjgl.glfw;

public abstract class GLFWErrorCallback extends org.lwjgl.glfw.VexorCallback implements org.lwjgl.glfw.GLFWErrorCallbackI {
   public static org.lwjgl.glfw.GLFWErrorCallback create(final org.lwjgl.glfw.GLFWErrorCallbackI var0) {
      return var0 instanceof org.lwjgl.glfw.GLFWErrorCallback var1 ? var1 : new org.lwjgl.glfw.GLFWErrorCallback() {
         @Override
         public void invoke(int var1, long var2) {
            var0.invoke(var1, var2);
         }
      };
   }
}
