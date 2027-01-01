package com.vexor.phone.cam;

import com.vexor.phone.Data;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.fabricmc.loader.api.FabricLoader;

/** Fragt Iris, ob gerade ein Shaderpack laeuft. Ohne Iris ist die Antwort immer nein. */
final class Shaders {
   private static final MethodHandle ASK = find();

   private Shaders() {
   }

   private static MethodHandle find() {
      if (!FabricLoader.getInstance().isModLoaded("iris")) {
         return null;
      }

      try {
         Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
         MethodHandles.Lookup lookup = MethodHandles.publicLookup();
         Object iris = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
         return lookup.findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(iris);
      } catch (Throwable e) {
         Data.LOG.info("[Vexor] Kamera: Iris antwortet nicht, {}", e.toString());
         return MethodHandles.constant(boolean.class, true);
      }
   }

   static boolean on() {
      if (ASK == null) {
         return false;
      }

      try {
         return (boolean)ASK.invokeExact();
      } catch (Throwable e) {
         return true;
      }
   }
}