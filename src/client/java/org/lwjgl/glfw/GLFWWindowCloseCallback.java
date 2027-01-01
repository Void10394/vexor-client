package org.lwjgl.glfw;

public abstract class GLFWWindowCloseCallback extends org.lwjgl.glfw.VexorCallback implements org.lwjgl.glfw.GLFWWindowCloseCallbackI {
   public static org.lwjgl.glfw.GLFWWindowCloseCallback create(final org.lwjgl.glfw.GLFWWindowCloseCallbackI var0) {
      return var0 instanceof org.lwjgl.glfw.GLFWWindowCloseCallback var1 ? var1 : new org.lwjgl.glfw.GLFWWindowCloseCallback() {
         @Override
         public void invoke(long var1) {
            var0.invoke(var1);
         }
      };
   }
}
