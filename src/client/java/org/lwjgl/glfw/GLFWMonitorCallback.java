package org.lwjgl.glfw;

public abstract class GLFWMonitorCallback extends org.lwjgl.glfw.VexorCallback implements org.lwjgl.glfw.GLFWMonitorCallbackI {
   public static org.lwjgl.glfw.GLFWMonitorCallback create(final org.lwjgl.glfw.GLFWMonitorCallbackI var0) {
      return var0 instanceof org.lwjgl.glfw.GLFWMonitorCallback var1 ? var1 : new org.lwjgl.glfw.GLFWMonitorCallback() {
         @Override
         public void invoke(long var1, int var3) {
            var0.invoke(var1, var3);
         }
      };
   }
}
