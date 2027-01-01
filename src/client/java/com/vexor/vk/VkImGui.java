package com.vexor.vk;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.buffers.TransientMemory;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.vexor.compat.Backend;
import imgui.ImDrawData;
import imgui.ImFontAtlas;
import imgui.ImGui;
import imgui.ImGuiIO;
import imgui.ImVec4;
import imgui.type.ImInt;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

/**
 * Zeichnet die ImGui-Oberflaeche ueber die Grafik-API des Spiels (Vulkan und OpenGL) in das Haupt-Rendertarget.
 * Muss vor dem Kopieren in den Bildschirm laufen.
 *
 * Die Oberflaeche wird mit {@link #record} auf der Grafikkarte abgelegt und mit {@link #present} in jedem Bild gezeichnet.
 * So kostet ein Bild ohne Neuaufbau nur ein paar Zeichenbefehle. Beschriftungen, die an der Welt haengen, kommen als
 * eigene Daten dazu und sind immer frisch.
 *
 * Das Vertexformat entspricht genau dem von ImGui (20 Byte), die Eckpunkte gehen deshalb ohne Umrechnung an die GPU.
 * Eigener Shader, damit Ressourcenpakete mit veraenderten GUI-Shadern die Oberflaeche nicht zerstoeren.
 */
public final class VkImGui {
   static final int VERTEX_BYTES = 20;
   private static final int INDEX_BYTES = 4;
   private static final int IMGUI_RENDERER_HAS_VTX_OFFSET = 8;
   private static final Identifier SHADER = Identifier.fromNamespaceAndPath("vexor", "core/vexor_imgui");
   private static final RenderPipeline PIPELINE = pipeline("vexor_imgui", BlendFunction.TRANSLUCENT);
   /** Fuer selbst gezeichnete Symbole, siehe {@link VkTextures#premultipliedIdOf}. */
   private static final RenderPipeline PREMULTIPLIED = pipeline("vexor_imgui_premultiplied", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA);
   private static volatile boolean ready;
   private static volatile boolean failed;
   /** Umfang der zuletzt abgelegten Oberflaeche, nur zum Messen. */
   public static int lastVertices;
   public static int lastIndices;
   public static int lastCommands;

   private final Projection projection = new Projection();
   private final Commands recorded = new Commands();
   private final Commands live = new Commands();
   private ProjectionMatrixBuffer projectionBuffer;
   private GpuBuffer vertexBuffer;
   private GpuBuffer indexBuffer;
   private ByteBuffer scratch;
   private int vertexBytes;
   private int indexBytes;
   private int fontTexture;
   private int frames;
   private PipelineCache pipelines;

   private static RenderPipeline pipeline(String name, BlendFunction blend) {
      return RenderPipeline.builder()
         .withLocation(Identifier.fromNamespaceAndPath("vexor", "pipeline/" + name))
         .withVertexShader(SHADER)
         .withFragmentShader(Identifier.fromNamespaceAndPath("vexor", "core/" + name))
         .withBindGroupLayout(BindGroupLayouts.PROJECTION)
         .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
         .withColorTargetState(new ColorTargetState(blend))
         .withVertexBinding(
            0,
            VertexFormat.builder(0)
               .addAttribute("Position", GpuFormat.RG32_FLOAT)
               .addAttribute("UV0", GpuFormat.RG32_FLOAT)
               .addAttribute("Color", GpuFormat.RGBA8_UNORM)
               .build()
         )
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .withCull(false)
         .build();
   }

   private CompiledRenderPipeline compiled(RenderPipeline pipeline) {
      CompiledRenderPipeline compiled = this.pipelines.get(pipeline);
      if (compiled == null) {
         throw new IllegalStateException("[Vexor] Der Shader der Oberflaeche laesst sich nicht uebersetzen: " + pipeline.getLocation());
      }

      return compiled;
   }

   /** true, wenn ImGui benutzt werden kann; im alten OpenGL-Weg immer. */
   public static boolean usable() {
      return !failed || !Backend.device();
   }

   /** true, sobald ein ImGui-Kontext existiert, der Eingaben annehmen kann; im alten OpenGL-Weg immer. */
   public static boolean inputReady() {
      return !Backend.device() || ready && !failed;
   }

   /** Schaltet die ImGui-Oberflaeche ab; Titelbild und VIP-Sperre wechseln dann auf Vanilla. */
   public static void fail(Throwable cause) {
      if (!failed) {
         failed = true;
         System.err.println("[Vexor] Oberflaeche abgeschaltet, Vanilla-Bildschirme uebernehmen:");
         cause.printStackTrace();
      }
   }

   public void init() {
      if (ImDrawData.sizeOfImDrawVert() != VERTEX_BYTES || ImDrawData.sizeOfImDrawIdx() != Short.BYTES) {
         throw new IllegalStateException(
            "[Vexor] Unerwartetes ImGui-Datenformat: " + ImDrawData.sizeOfImDrawVert() + "/" + ImDrawData.sizeOfImDrawIdx() + " Byte"
         );
      }

      ImGuiIO io = ImGui.getIO();
      io.setBackendRendererName("vexor_device");
      io.addBackendFlags(IMGUI_RENDERER_HAS_VTX_OFFSET);
      this.pipelines = new PipelineCache(RenderSystem.getDevice(), new JarShaders());
      this.uploadFonts();
      ready = true;
   }

   public void uploadFonts() {
      ImFontAtlas atlas = ImGui.getIO().getFonts();
      ImInt width = new ImInt();
      ImInt height = new ImInt();
      ByteBuffer pixels = atlas.getTexDataAsRGBA32(width, height);
      if (pixels == null || width.get() <= 0 || height.get() <= 0) {
         throw new IllegalStateException("[Vexor] Leerer Schrift-Atlas " + width.get() + "x" + height.get());
      }

      int previous = VkTextures.bound();
      this.dropFonts();
      this.fontTexture = VkTextures.create();
      VkTextures.bind(this.fontTexture);
      VkTextures.minFilter(9729);
      pixels.position(0);
      VkTextures.upload(width.get(), height.get(), pixels);
      VkTextures.bind(previous);
      atlas.setTexID(this.fontTexture);
   }

   public void dropFonts() {
      if (this.fontTexture != 0) {
         VkTextures.delete(this.fontTexture);
         this.fontTexture = 0;
      }
   }

   /** Legt eine fertige Oberflaeche auf der Grafikkarte ab. Sie gilt, bis die naechste kommt. */
   public void record(ImDrawData data) {
      if (this.gather(data, this.recorded, VkLines.total())) {
         lastVertices = this.vertexBytes / VERTEX_BYTES;
         lastIndices = this.indexBytes / INDEX_BYTES;
         lastCommands = this.recorded.count;
         this.vertexBuffer = fit(this.vertexBuffer, "Vexor ImGui vertices", GpuBuffer.USAGE_VERTEX, this.vertexBytes);
         this.indexBuffer = fit(this.indexBuffer, "Vexor ImGui indices", GpuBuffer.USAGE_INDEX, this.indexBytes);
         long memory = MemoryUtil.memAddress0(this.scratch);
         CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
         encoder.writeToBuffer(this.vertexBuffer.slice(0L, this.vertexBytes), MemoryUtil.memByteBuffer(memory, this.vertexBytes));
         encoder.writeToBuffer(this.indexBuffer.slice(0L, this.indexBytes), MemoryUtil.memByteBuffer(memory + this.vertexBytes, this.indexBytes));
      }
   }

   /**
    * Sammelt alles im Zwischenspeicher, erst die Eckpunkte, dahinter die Indizes.
    *
    * @param lines Anzahl der Linien, die ueber Platzhalter dazukommen
    * @return false, wenn es nichts zu zeichnen gibt
    */
   private boolean gather(ImDrawData data, Commands into, int lines) {
      into.clear();
      this.vertexBytes = (data.getTotalVtxCount() + lines * 4) * VERTEX_BYTES;
      this.indexBytes = (data.getTotalIdxCount() + lines * 6) * INDEX_BYTES;
      if (this.vertexBytes <= 0 || this.indexBytes <= 0) {
         return false;
      }

      if (this.scratch == null || this.scratch.capacity() < this.vertexBytes + this.indexBytes) {
         MemoryUtil.memFree(this.scratch);
         this.scratch = MemoryUtil.memAlloc((this.vertexBytes + this.indexBytes) * 3 / 2);
      }

      long memory = MemoryUtil.memAddress0(this.scratch);
      into.fill(data, memory, memory + this.vertexBytes, this.fontTexture);
      return into.count > 0;
   }

   /** Verwirft die abgelegte Oberflaeche. */
   public void forget() {
      this.recorded.clear();
   }

   /**
    * Zeichnet die abgelegte Oberflaeche in das aktuelle Bild.
    *
    * @param labels frische Beschriftungen, die an der Welt haengen und unter der Oberflaeche liegen, oder null
    */
   public void present(ImDrawData labels) {
      if (++this.frames % 600 == 0) {
         VkTextures.sweep();
      }

      boolean fresh = labels != null && this.gather(labels, this.live, 0);
      if (!fresh && this.recorded.count == 0) {
         return;
      }

      RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
      GpuTextureView color = target.getColorTextureView();
      if (color == null) {
         return;
      }

      CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
      GpuBufferSlice vertices = null;
      GpuBufferSlice indices = null;
      if (fresh) {
         TransientMemory transientMemory = encoder.transientMemory();
         long memory = MemoryUtil.memAddress0(this.scratch);

         try (
            GpuBufferSlice.MappedView vertexView = transientMemory.allocateGpuMapped(this.vertexBytes, 4L, GpuBuffer.USAGE_VERTEX);
            GpuBufferSlice.MappedView indexView = transientMemory.allocateGpuMapped(this.indexBytes, 4L, GpuBuffer.USAGE_INDEX)
         ) {
            MemoryUtil.memCopy(memory, MemoryUtil.memAddress(vertexView.data()), this.vertexBytes);
            MemoryUtil.memCopy(memory + this.vertexBytes, MemoryUtil.memAddress(indexView.data()), this.indexBytes);
            vertices = vertexView.slice();
            indices = indexView.slice();
         }
      }

      if (this.projectionBuffer == null) {
         this.projectionBuffer = new ProjectionMatrixBuffer("vexor imgui");
      }

      int width = target.width;
      int height = target.height;
      this.projection.setupOrtho(-1.0F, 1.0F, width, height, true);
      GpuBufferSlice matrix = this.projectionBuffer.getBuffer(this.projection);

      try (RenderPass pass = encoder.createRenderPass(() -> "Vexor ImGui", color, Optional.empty(), null, OptionalDouble.empty())) {
         pass.setUniform("Projection", matrix);
         if (fresh) {
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(indices.buffer(), IndexType.INT);
            this.draw(this.live, pass, (int)(indices.offset() / INDEX_BYTES), width, height);
         }

         if (this.recorded.count > 0) {
            pass.setVertexBuffer(0, this.vertexBuffer.slice());
            pass.setIndexBuffer(this.indexBuffer, IndexType.INT);
            this.draw(this.recorded, pass, 0, width, height);
         }
      }
   }

   private void draw(Commands commands, RenderPass pass, int firstIndex, int width, int height) {
      int[] f = commands.fields;
      boolean premultiplied = false;
      int texture = 0;
      int left = -1;
      int top = -1;
      int right = -1;
      int bottom = -1;
      pass.setPipeline(this.compiled(PIPELINE));

      for (int i = 0; i < commands.count; i++) {
         int at = i * Commands.FIELDS;
         // Die Textur kann seit dem Aufzeichnen verschwunden sein (Spieler weg, Ressourcenpaket gewechselt).
         GpuTextureView view = VkTextures.view(f[at]);
         int r = Math.min(width, f[at + 3]);
         int b = Math.min(height, f[at + 4]);
         if (view == null || r <= f[at + 1] || b <= f[at + 2]) {
            continue;
         }

         if (f[at] != texture) {
            texture = f[at];
            if (VkTextures.premultiplied(texture) != premultiplied) {
               premultiplied = !premultiplied;
               pass.setPipeline(this.compiled(premultiplied ? PREMULTIPLIED : PIPELINE));
            }

            pass.setUniform("Sampler0", view, VkTextures.sampler(texture));
         }

         if (f[at + 1] != left || f[at + 2] != top || r != right || b != bottom) {
            left = f[at + 1];
            top = f[at + 2];
            right = r;
            bottom = b;
            pass.enableScissor(left, height - bottom, right - left, bottom - top);
         }

         pass.drawIndexed(f[at + 6], 1, firstIndex + f[at + 5], 0, 0);
      }
   }

   private static GpuBuffer fit(GpuBuffer buffer, String label, int usage, long bytes) {
      if (buffer != null && buffer.size() >= bytes) {
         return buffer;
      }

      if (buffer != null) {
         buffer.close();
      }

      return RenderSystem.getDevice().createBuffer(() -> label, usage | GpuBuffer.USAGE_COPY_DST, Math.max(65536L, bytes * 3L / 2L));
   }

   /** Zeichenbefehle als flache Zahlen, damit das Zeichnen ohne ImGui und ohne neue Objekte auskommt. */
   private static final class Commands {
      private static final int FIELDS = 7;
      private final ImVec4 clip = new ImVec4();
      private int[] fields = new int[32 * FIELDS];
      private int count;

      void clear() {
         this.count = 0;
      }

      /**
       * Kopiert Eckpunkte und Indizes und merkt sich die Zeichenbefehle.
       *
       * Die Indizes zeigen danach direkt auf den gemeinsamen Eckpunktpuffer. Liegt ein Befehl ohnehin ganz in seinem
       * Ausschnitt, gilt er als unbeschnitten; aufeinanderfolgende Befehle mit gleicher Textur werden so zu einem.
       * Platzhalter von {@link VkLines} werden durch ihre Linien ersetzt, deren Eckpunkte hinter denen von ImGui liegen.
       */
      void fill(ImDrawData data, long vertexTo, long indexTo, int fontTexture) {
         int width = (int)data.getDisplaySizeX();
         int height = (int)data.getDisplaySizeY();
         int lists = data.getCmdListsCount();
         int lineVertex = data.getTotalVtxCount();
         int vertexBase = 0;
         int written = 0;

         for (int list = 0; list < lists; list++) {
            int vertices = data.getCmdListVtxBufferSize(list);
            int indices = data.getCmdListIdxBufferSize(list);
            int commands = data.getCmdListCmdBufferSize(list);
            if (vertices <= 0 || indices <= 0 || commands <= 0) {
               continue;
            }

            // ImGui-Java reicht beide Abfragen ueber denselben Zwischenpuffer: nach der zweiten sind die Eckpunkte dort weg.
            long corners = vertexTo + (long)vertexBase * VERTEX_BYTES;
            MemoryUtil.memCopy(MemoryUtil.memAddress(data.getCmdListVtxBufferData(list), 0), corners, (long)vertices * VERTEX_BYTES);
            long indexFrom = MemoryUtil.memAddress(data.getCmdListIdxBufferData(list), 0);

            for (int i = 0; i < commands; i++) {
               int elements = data.getCmdListCmdBufferElemCount(list, i);
               if (elements <= 0) {
                  continue;
               }

               data.getCmdListCmdBufferClipRect(this.clip, list, i);
               int left = Math.max(0, (int)this.clip.x);
               int top = Math.max(0, (int)this.clip.y);
               int right = Math.min(width, (int)this.clip.z);
               int bottom = Math.min(height, (int)this.clip.w);
               if (right <= left || bottom <= top) {
                  continue;
               }

               int texture = (int)data.getCmdListCmdBufferTextureId(list, i);
               int offset = data.getCmdListCmdBufferVtxOffset(list, i);
               long from = indexFrom + (long)data.getCmdListCmdBufferIdxOffset(list, i) * Short.BYTES;
               long to = indexTo + (long)written * INDEX_BYTES;
               int batch = VkLines.batch(texture);
               if (batch >= 0) {
                  int lines = VkLines.count(batch);
                  long sample = corners + (long)(lowest(from, elements) + offset) * VERTEX_BYTES;
                  VkLines.write(batch, sample, elements == 6, vertexTo + (long)lineVertex * VERTEX_BYTES, to, lineVertex);
                  this.add(fontTexture, left, top, right, bottom, written, lines * 6);
                  lineVertex += lines * 4;
                  written += lines * 6;
                  continue;
               }

               int base = offset + vertexBase;
               if (left == 0 && top == 0 && right == width && bottom == height) {
                  widen(from, to, elements, base);
               } else if (widenInside(from, to, elements, base, vertexTo, left, top, right, bottom)) {
                  left = 0;
                  top = 0;
                  right = width;
                  bottom = height;
               }

               this.add(texture, left, top, right, bottom, written, elements);
               written += elements;
            }

            vertexBase += vertices;
         }
      }

      private static int lowest(long from, int elements) {
         int lowest = 0xFFFF;

         for (int e = 0; e < elements; e++) {
            lowest = Math.min(lowest, MemoryUtil.memGetShort(from + (long)e * Short.BYTES) & 0xFFFF);
         }

         return lowest;
      }

      private static void widen(long from, long to, int elements, int base) {
         for (int e = 0; e < elements; e++) {
            MemoryUtil.memPutInt(to + (long)e * INDEX_BYTES, (MemoryUtil.memGetShort(from + (long)e * Short.BYTES) & 0xFFFF) + base);
         }
      }

      /** Wie {@link #widen}; true, wenn kein Eckpunkt ueber den Ausschnitt hinausragt. */
      private static boolean widenInside(long from, long to, int elements, int base, long vertices, int left, int top, int right, int bottom) {
         boolean inside = true;

         for (int e = 0; e < elements; e++) {
            int vertex = (MemoryUtil.memGetShort(from + (long)e * Short.BYTES) & 0xFFFF) + base;
            MemoryUtil.memPutInt(to + (long)e * INDEX_BYTES, vertex);
            if (inside) {
               long at = vertices + (long)vertex * VERTEX_BYTES;
               float x = MemoryUtil.memGetFloat(at);
               float y = MemoryUtil.memGetFloat(at + 4L);
               inside = x >= left && x <= right && y >= top && y <= bottom;
            }
         }

         return inside;
      }

      private void add(int texture, int left, int top, int right, int bottom, int first, int elements) {
         int[] f = this.fields;
         int at = this.count * FIELDS;
         if (at > 0) {
            int last = at - FIELDS;
            if (f[last] == texture
               && f[last + 1] == left
               && f[last + 2] == top
               && f[last + 3] == right
               && f[last + 4] == bottom
               && f[last + 5] + f[last + 6] == first) {
               f[last + 6] += elements;
               return;
            }
         }

         if (at + FIELDS > f.length) {
            this.fields = f = Arrays.copyOf(f, f.length * 2);
         }

         f[at] = texture;
         f[at + 1] = left;
         f[at + 2] = top;
         f[at + 3] = right;
         f[at + 4] = bottom;
         f[at + 5] = first;
         f[at + 6] = elements;
         this.count++;
      }
   }

   public void shutdown() {
      ready = false;
      this.dropFonts();
      this.recorded.clear();
      if (this.vertexBuffer != null) {
         this.vertexBuffer.close();
         this.vertexBuffer = null;
      }

      if (this.indexBuffer != null) {
         this.indexBuffer.close();
         this.indexBuffer = null;
      }

      MemoryUtil.memFree(this.scratch);
      this.scratch = null;
      if (this.projectionBuffer != null) {
         this.projectionBuffer.close();
         this.projectionBuffer = null;
      }

      if (this.pipelines != null) {
         this.pipelines.close();
         this.pipelines = null;
      }
   }

   /** Liest die Shader direkt aus dem Mod-Jar: das Intro laeuft schon, bevor das Spiel seine Ressourcen geladen hat. */
   private static final class JarShaders implements ShaderSource {
      @Override
      public String getShader(Identifier id, ShaderType type) {
         Identifier file = type.idConverter().idToFile(id);
         String path = "/assets/" + file.getNamespace() + "/" + file.getPath();

         try (InputStream in = VkImGui.class.getResourceAsStream(path)) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
         } catch (IOException e) {
            return null;
         }
      }

      @Override
      public ShaderSource.CachedIncludeSource getInclude(Identifier id) {
         return null;
      }

      @Override
      public void close() {
      }
   }
}
