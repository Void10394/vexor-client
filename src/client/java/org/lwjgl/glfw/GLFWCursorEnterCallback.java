package org.lwjgl.glfw;

public abstract class GLFWCursorEnterCallback extends org.lwjgl.glfw.VexorCallback implements org.lwjgl.glfw.GLFWCursorEnterCallbackI {
   public static org.lwjgl.glfw.GLFWCursorEnterCallback create(final org.lwjgl.glfw.GLFWCursorEnterCallbackI var0) {
      return var0 instanceof org.lwjgl.glfw.GLFWCursorEnterCallback var1 ? var1 : new org.lwjgl.glfw.GLFWCursorEnterCallback() {
         @Override
         public void invoke(long var1, boolean var3) {
            var0.invoke(var1, var3);
         }
      };
   }
}
