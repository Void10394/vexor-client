package com.vexor.compat;

import com.vexor.phone.cam.Lens;
import net.vexor.client.event.impl.Render3DEvent;
import net.vexor.client.util.TracerEngine;
import net.vexor.client.util.WorldQuads;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3fc;

/**
 * Ruft bei jedem Weltbild die 3D-Module auf (Fabric-Ereignis COLLECT_SUBMITS) und reicht ihre Quads an Vanilla weiter.
 *
 * Frueher lief das ueber Reflection: rund 30 Suchen und mehrere Exceptions pro Bild, etwa 0,15 ms, auch ohne ein einziges Quad.
 */
public final class World3D {
   private static final float NEAR = 0.05F;
   private static final float FAR = 1024.0F;
   private static final Matrix4f VIEW = new Matrix4f();
   private static final Matrix4f PROJECTION = new Matrix4f();
   private static LevelRenderContext collecting;
   private static Vec3 origin = Vec3.ZERO;
   private static boolean installed;
   private static int errors;

   private World3D() {
   }

   public static void install() {
      if (!installed) {
         installed = true;

         try {
            LevelRenderEvents.COLLECT_SUBMITS.register(World3D::onCollect);
         } catch (Throwable e) {
            report("install", e);
         }
      }
   }

   private static void onCollect(LevelRenderContext context) {
      try {
         collect(context);
      } catch (Throwable e) {
         report("collect", e);
      }
   }

   private static void collect(LevelRenderContext context) {
      Minecraft mc = Minecraft.getInstance();
      // Auf Bildern der Handykamera ist nur die Welt, keine Anzeigen von Modulen.
      if (mc.player == null || mc.level == null || Lens.big()) {
         return;
      }

      Camera camera = mc.gameRenderer.mainCamera();
      if (camera == null || !camera.isInitialized()) {
         return;
      }

      CameraRenderState state = context.levelState().cameraRenderState;
      Vector3fc forward = camera.forwardVector();
      Vector3fc up = camera.upVector();
      VIEW.identity().lookAt(0.0F, 0.0F, 0.0F, forward.x(), forward.y(), forward.z(), up.x(), up.y(), up.z());
      PROJECTION.identity()
         .perspective(
            (float)Math.toRadians(camera.getFov()), (float)mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight()), NEAR, FAR
         );
      TracerEngine.beginFrame(VIEW, PROJECTION);
      WorldQuads.beginFrame(state.pos);
      collecting = context;
      origin = state.pos;

      try {
         Render3DEvent.dispatch(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false), state.cullFrustum);
      } finally {
         collecting = null;
      }

      WorldQuads.submit(context.submitNodeCollector(), context.poseStack());
   }

   /** Kamerapunkt dieses Bildes. Geometrie fuer submit wird relativ dazu angegeben. */
   public static Vec3 origin() {
      return origin;
   }

   /** Eigene Geometrie eines Moduls; nur waehrend Render3DEvent. Hoehere Lagen werden nach niedrigeren gezeichnet. */
   public static void submit(int layer, RenderType type, SubmitNodeCollector.CustomGeometryRenderer geometry) {
      LevelRenderContext context = collecting;
      if (context != null) {
         SubmitNodeCollector into = context.submitNodeCollector();
         if (layer > 0) {
            into.order(layer).submitCustomGeometry(context.poseStack(), type, geometry);
         } else {
            into.submitCustomGeometry(context.poseStack(), type, geometry);
         }
      }
   }

   private static void report(String where, Throwable error) {
      if (++errors <= 5 || errors == 100 || errors == 1000) {
         Q.p("[Vexor 26.3] World3D " + where + " (" + errors + "x): " + error);
         if (Q.DEBUG) {
            error.printStackTrace();
         }
      }
   }
}
