package org.lwjgl.glfw;

public abstract class GLFWWindowPosCallback extends org.lwjgl.glfw.VexorCallback implements org.lwjgl.glfw.GLFWWindowPosCallbackI {
   public static org.lwjgl.glfw.GLFWWindowPosCallback create(final org.lwjgl.glfw.GLFWWindowPosCallbackI var0) {
      return var0 instanceof org.lwjgl.glfw.GLFWWindowPosCallback var1 ? var1 : new org.lwjgl.glfw.GLFWWindowPosCallback() {
         @Override
         public void invoke(long var1, int var3, int var4) {
            var0.invoke(var1, var3, var4);
         }
      };
   }
}
