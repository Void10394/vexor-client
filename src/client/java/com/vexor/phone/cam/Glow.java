package com.vexor.phone.cam;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.device.GpuDevice;
import net.minecraft.client.Minecraft;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;

/**
 * Das Licht fuer Selfies.
 *
 * Minecraft beleuchtet Figuren immer von Norden und Sueden her, egal wohin sie schauen: ein Gesicht nach Osten oder Westen
 * bekommt nur knapp die halbe Helligkeit. Im Bild der Selfie-Kamera kommt das Licht deshalb von vorn, etwas von oben und von
 * einer Seite, so wie man sich fuer ein Selfie zum Licht dreht.
 *
 * Es liegt in einem eigenen Puffer und gilt nur, solange das Handy sein eigenes Selfie zeichnet; die Ansicht des Spiels behaelt
 * ihr Licht.
 */
public final class Glow {
   /** Mehrere Plaetze im Wechsel: ein Platz, den die Grafikkarte vielleicht noch liest, wird nicht ueberschrieben. */
   private static final int SLOTS = 4;
   /** So hell scheint der Bildschirm des Handys im Dunkeln ins Gesicht (Blocklicht, 0 bis 15). */
   private static final int SCREEN = 7;
   private static GpuBuffer buffer;
   private static long step;
   private static int slot;
   private static GpuBufferSlice light;

   private Glow() {
   }

   /** Vor dem Zeichnen eines Selfies: richtet das Licht nach dem Gesicht. */
   static void aim(Minecraft mc, float partial) {
      Entity who = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
      if (who == null) {
         light = null;
         return;
      }

      float yaw = who.getViewYRot(partial) * (float)(Math.PI / 180.0);
      float pitch = who.getViewXRot(partial) * (float)(Math.PI / 180.0);
      float flat = (float)Math.cos(pitch);
      Vector3f look = new Vector3f((float)-Math.sin(yaw) * flat, (float)-Math.sin(pitch), (float)Math.cos(yaw) * flat);
      Vector3f side = new Vector3f((float)-Math.cos(yaw), 0.0F, (float)-Math.sin(yaw));
      // Vorn rund neun Zehntel, oben voll, die beiden Seiten verschieden dunkel: so bleibt der Kopf als Koerper zu erkennen.
      Vector3f key = new Vector3f(look).fma(0.35F, side).add(0.0F, 0.55F, 0.0F).normalize();
      Vector3f fill = new Vector3f(side).mul(-0.6F).add(0.0F, 1.0F, 0.0F).normalize();

      GpuDevice device = RenderSystem.getDevice();
      if (buffer == null || buffer.isClosed()) {
         step = Mth.roundToward(Lighting.UBO_SIZE, device.getDeviceInfo().limits().minUniformOffsetAlignment());
         buffer = device.createBuffer(() -> "Vexor Phone selfie light", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, step * SLOTS);
      }

      slot = (slot + 1) % SLOTS;
      light = buffer.slice(slot * step, Lighting.UBO_SIZE);

      try (MemoryStack stack = MemoryStack.stackPush()) {
         device.createCommandEncoder().writeToBuffer(light, Std140Builder.onStack(stack, Lighting.UBO_SIZE).putVec3(key).putVec3(fill).get());
      }
   }

   /** Vor dem Zeichnen mit der Rueckkamera: dort gilt das Licht des Spiels. */
   static void off() {
      light = null;
   }

   /** Ruft das Spiel sein Licht fuer Figuren ab: bekommt das Selfie ein eigenes? */
   public static boolean use() {
      if (light == null || !Lens.big()) {
         return false;
      }

      RenderSystem.setShaderLights(light);
      return true;
   }

   /** Im Dunkeln leuchtet der Bildschirm ins Gesicht, wie bei einem echten Handy. */
   public static int lit(int coords) {
      return LightCoordsUtil.block(coords) < SCREEN ? LightCoordsUtil.withBlock(coords, SCREEN) : coords;
   }
}
