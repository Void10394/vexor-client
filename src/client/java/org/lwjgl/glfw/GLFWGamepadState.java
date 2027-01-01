package org.lwjgl.glfw;

public class GLFWGamepadState implements AutoCloseable {
   public static org.lwjgl.glfw.GLFWGamepadState create() {
      return new org.lwjgl.glfw.GLFWGamepadState();
   }

   public float axes(int var1) {
      return 0.0F;
   }

   public byte buttons(int var1) {
      return 0;
   }

   @Override
   public void close() {
   }

   public void free() {
   }
}
