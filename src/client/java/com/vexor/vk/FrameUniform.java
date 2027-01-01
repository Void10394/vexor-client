package com.vexor.vk;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.buffers.TransientMemory;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.vexor.compat.Backend;
import java.nio.ByteBuffer;

/**
 * Shader-Einstellungen, die nur fuer das laufende Bild gelten.
 *
 * writeToBuffer legt unter Vulkan jedes Mal eine Kopie mit anschliessender Sperre in den Befehlsstrom; die Grafikkarte laeuft
 * dafuer leer. Fuer ein paar Zahlen ist das teurer als der Effekt selbst. Hier liest der Shader sie direkt aus dem Speicher,
 * in den der Prozessor sie geschrieben hat.
 */
public final class FrameUniform {
   private FrameUniform() {
   }

   public static GpuBufferSlice of(CommandEncoder encoder, ByteBuffer data) {
      long alignment = RenderSystem.getDevice().getDeviceInfo().limits().minUniformOffsetAlignment();
      TransientMemory memory = encoder.transientMemory();
      return Backend.vulkan()
         ? memory.uploadStaging(data, alignment, GpuBuffer.USAGE_UNIFORM)
         : memory.uploadGpu(data, alignment, GpuBuffer.USAGE_UNIFORM);
   }
}