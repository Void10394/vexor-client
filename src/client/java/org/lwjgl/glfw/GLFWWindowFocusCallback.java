package org.lwjgl.glfw;

public abstract class GLFWWindowFocusCallback extends org.lwjgl.glfw.VexorCallback implements org.lwjgl.glfw.GLFWWindowFocusCallbackI {
   public static org.lwjgl.glfw.GLFWWindowFocusCallback create(final org.lwjgl.glfw.GLFWWindowFocusCallbackI var0) {
      return var0 instanceof org.lwjgl.glfw.GLFWWindowFocusCallback var1 ? var1 : new org.lwjgl.glfw.GLFWWindowFocusCallback() {
         @Override
         public void invoke(long var1, boolean var3) {
            var0.invoke(var1, var3);
         }
      };
   }
}
