package org.lwjgl.glfw;

public abstract class GLFWCursorPosCallback extends org.lwjgl.glfw.VexorCallback implements org.lwjgl.glfw.GLFWCursorPosCallbackI {
   public static org.lwjgl.glfw.GLFWCursorPosCallback create(final org.lwjgl.glfw.GLFWCursorPosCallbackI var0) {
      return var0 instanceof org.lwjgl.glfw.GLFWCursorPosCallback var1 ? var1 : new org.lwjgl.glfw.GLFWCursorPosCallback() {
         @Override
         public void invoke(long var1, double var3, double var5) {
            var0.invoke(var1, var3, var5);
         }
      };
   }
}
