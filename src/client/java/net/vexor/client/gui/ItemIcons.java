package net.vexor.client.gui;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.vexor.compat.Diag;
import com.vexor.vk.VGl;
import imgui.ImDrawList;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.vexor.client.imgui.ImGuiManager;
import net.vexor.client.module.impl.client.PerformanceModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.data.AtlasIds;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4fStack;
import org.joml.Vector4f;
import org.joml.Vector4fc;

/**
 * Bilder von Gegenstaenden fuer HUD und Menue.
 *
 * Jeder Gegenstand wird einmal in ein Sammelblatt gezeichnet, genau wie das Spiel es fuer sein Inventar macht, und danach
 * nur noch als Bild eingesetzt. Alles laeuft ueber die Grafik-API des Spiels, also gleich unter Vulkan und OpenGL.
 */
@Environment(EnvType.CLIENT)
public final class ItemIcons {
   /** COPY_DST, TEXTURE_BINDING und RENDER_ATTACHMENT, wie beim Sammelblatt des Spiels. */
   static final int COLOR_USAGE = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT;
   static final int DEPTH_USAGE = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_RENDER_ATTACHMENT;
   private static final Vector4fc CLEAR = new Vector4f(0.0F);
   /** Seit 26.3 liegt "ganz hinten" bei 0 und nicht mehr bei 1. */
   private static final double FAR = 0.0;
   private static final int FULL_LIGHT = 15728880;
   private static final int SHEET_SIDE = 512;
   private static final int MAX_SHEETS = 8;
   private static final int BUSY_FRAMES = 2;
   private static final int IDLE_FRAMES = 600;
   private static final int AUDIT_FRAMES = 30;
   private static final ItemIcons.Cell BLANK = new ItemIcons.Cell();
   private static final Int2ObjectOpenHashMap<ItemIcons.Sheet> SHEETS = new Int2ObjectOpenHashMap<>();
   private static final List<ItemIcons.Sheet> RETIRED = new ArrayList<>();
   private static final Reference2ObjectOpenHashMap<Item, ItemStack> PLAIN = new Reference2ObjectOpenHashMap<>();
   private static final ReferenceOpenHashSet<Item> BROKEN = new ReferenceOpenHashSet<>();
   private static final ItemLook MODEL = new ItemLook();
   private static final Projection PROJECTION = new Projection();
   private static ProjectionMatrixBuffer projectionBuffer;
   private static SubmitNodeStorage submits = new SubmitNodeStorage();
   private static GpuTexture depth;
   private static GpuTextureView depthView;
   private static GpuTexture itemAtlas;
   private static int frame = Integer.MIN_VALUE;
   private static int retiredFrame;
   private static int auditedFrame;
   private static int paintsLeft;

   private ItemIcons() {
   }

   static float pixels(float size) {
      float snapped = size < 16.0F ? Math.round(size) : 16.0F * (float)Math.floor(size / 16.0F + 0.25F);
      return Math.max(8.0F, Math.min(96.0F, snapped));
   }

   static void draw(ImDrawList dl, Item item, float x, float y, float size, float alpha) {
      try {
         if (item != null && item != Items.AIR) {
            ItemStack plain = PLAIN.get(item);
            if (plain == null) {
               plain = item.getDefaultInstance();
               PLAIN.put(item, plain);
            }

            draw(dl, plain, x, y, size, alpha);
         }
      } catch (Throwable failure) {
         Diag.report(failure, "ItemIcons.draw");
      }
   }

   public static void draw(ImDrawList dl, ItemStack stack, float x, float y, float size, float alpha) {
      try {
         place(dl, stack, x, y, size, alpha);
      } catch (Throwable failure) {
         Diag.report(failure, "ItemIcons.draw");
      }
   }

   private static void place(ImDrawList dl, ItemStack stack, float x, float y, float size, float alpha) {
      if (stack == null || stack.isEmpty() || alpha <= 0.004F) {
         return;
      }

      startFrame();
      int px = (int)pixels(size);
      float x0 = Math.round(x);
      float y0 = Math.round(y);

      ItemIcons.Cell cell;
      try {
         cell = cell(stack, px);
      } finally {
         MODEL.clear();
      }

      if (cell != null) {
         if (cell.texture == 0) {
            float r = Math.max(1.0F, px * 0.18F);
            dl.addRectFilled(x0 + 1.0F, y0 + 1.0F, x0 + px - 1.0F, y0 + px - 1.0F, HudChrome.scaleAlpha(452984831, alpha), r);
         } else {
            dl.addImage(cell.texture, x0, y0, x0 + px, y0 + px, cell.u0, cell.v0, cell.u1, cell.v1, HudChrome.scaleAlpha(-1, alpha));
         }
      }
   }

   private static void startFrame() {
      int now = ImGuiManager.getInstance().frameCount();
      if (now == frame) {
         return;
      }

      frame = now;
      paintsLeft = PerformanceModule.optimizationsEnabled() ? 2 : 6;
      if (!RETIRED.isEmpty() && now != retiredFrame) {
         RETIRED.forEach(ItemIcons.Sheet::release);
         RETIRED.clear();
      }

      GpuTexture atlas = currentAtlas();
      boolean lost = now - auditedFrame >= AUDIT_FRAMES && audit();
      if (atlas != itemAtlas || lost) {
         itemAtlas = atlas;
         SHEETS.values().forEach(ItemIcons.Sheet::release);
         SHEETS.clear();
         BROKEN.clear();
         return;
      }

      Iterator<ItemIcons.Sheet> it = SHEETS.values().iterator();

      while (it.hasNext()) {
         ItemIcons.Sheet sheet = it.next();
         if (now - sheet.lastUsed > IDLE_FRAMES) {
            sheet.release();
            it.remove();
         }
      }
   }

   private static boolean audit() {
      auditedFrame = frame;
      boolean lost = false;
      if (depth != null && depth.isClosed()) {
         depthView.close();
         depth = null;
         depthView = null;
         lost = true;
      }

      for (ItemIcons.Sheet sheet : SHEETS.values()) {
         lost |= sheet.color != null && sheet.color.isClosed();
      }

      return lost;
   }

   private static GpuTexture currentAtlas() {
      try {
         return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.ITEMS).getTexture();
      } catch (RuntimeException notReady) {
         return null;
      }
   }

   /** Das Bild zum Gegenstand, {@link #BLANK} wenn es keines gibt, oder null, wenn es erst im naechsten Bild an der Reihe ist. */
   private static ItemIcons.Cell cell(ItemStack stack, int px) {
      ItemIcons.Sheet sheet = sheet(px);
      if (sheet == null) {
         return null;
      }

      sheet.lastUsed = frame;
      Item item = stack.getItem();
      if (BROKEN.contains(item)) {
         return BLANK;
      }

      if (!MODEL.resolve(stack)) {
         BROKEN.add(item);
         return BLANK;
      }

      ItemIcons.Cell cell = sheet.cells.get(MODEL.identity);
      if (cell != null) {
         return cell;
      }

      if (MODEL.isEmpty()) {
         return BLANK;
      }

      if (paintsLeft <= 0) {
         return null;
      }

      paintsLeft--;
      if (sheet.full()) {
         retire(sheet);
         sheet = new ItemIcons.Sheet(px);
         sheet.lastUsed = frame;
         SHEETS.put(px, sheet);
      }

      try {
         cell = paint(sheet);
      } catch (RuntimeException | LinkageError failure) {
         BROKEN.add(item);
         Diag.report(failure, "ItemIcons.paint");
         return BLANK;
      }

      sheet.cells.put(Arrays.asList(MODEL.identity.toArray()), cell);
      return cell;
   }

   private static ItemIcons.Sheet sheet(int px) {
      ItemIcons.Sheet sheet = SHEETS.get(px);
      if (sheet != null) {
         return sheet;
      }

      if (SHEETS.size() >= MAX_SHEETS) {
         ItemIcons.Sheet oldest = stalest();
         if (oldest == null || frame - oldest.lastUsed < BUSY_FRAMES) {
            return null;
         }

         retire(oldest);
      }

      sheet = new ItemIcons.Sheet(px);
      SHEETS.put(px, sheet);
      return sheet;
   }

   private static ItemIcons.Sheet stalest() {
      ItemIcons.Sheet oldest = null;

      for (ItemIcons.Sheet sheet : SHEETS.values()) {
         if (oldest == null || sheet.lastUsed < oldest.lastUsed) {
            oldest = sheet;
         }
      }

      return oldest;
   }

   private static void retire(ItemIcons.Sheet sheet) {
      SHEETS.remove(sheet.px);
      RETIRED.add(sheet);
      retiredFrame = frame;
   }

   private static ItemIcons.Cell paint(ItemIcons.Sheet sheet) {
      if (sheet.color == null) {
         allocate(sheet);
      }

      int px = sheet.px;
      int perRow = SHEET_SIDE / px;
      int index = sheet.filled++;
      int left = index % perRow * px;
      int top = index / perRow * px;
      renderModel(MODEL, sheet.color, sheet.colorView, depth, depthView, left, top, px);
      ItemIcons.Cell cell = new ItemIcons.Cell();
      cell.texture = VGl.premultipliedId(sheet.color);
      cell.u0 = (float)left / SHEET_SIDE;
      cell.u1 = (float)(left + px) / SHEET_SIDE;
      cell.v0 = (float)(SHEET_SIDE - top) / SHEET_SIDE;
      cell.v1 = (float)(SHEET_SIDE - top - px) / SHEET_SIDE;
      return cell;
   }

   private static void allocate(ItemIcons.Sheet sheet) {
      GpuDevice device = RenderSystem.getDevice();
      if (depth == null || depth.isClosed()) {
         depth = create("Vexor icon depth", DEPTH_USAGE, GpuFormat.D32_FLOAT, SHEET_SIDE);
         depthView = device.createTextureView(depth);
      }

      sheet.color = create("Vexor icons " + sheet.px, COLOR_USAGE, GpuFormat.RGBA8_UNORM, SHEET_SIDE);
      sheet.colorView = device.createTextureView(sheet.color);
      clear(sheet.color, depth);
   }

   static GpuTexture create(String label, int usage, GpuFormat format, int side) {
      return RenderSystem.getDevice().createTexture(label, usage, format, side, side, 1, 1);
   }

   static void clear(GpuTexture color, GpuTexture depth) {
      RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(color, CLEAR, depth, FAR);
   }

   /** Zeichnet ein Modell in ein Feld eines quadratischen Blatts; y zaehlt von oben. Fehler werden nur gemeldet. */
   public static void render(
      ItemStackRenderState model, GpuTexture target, GpuTextureView targetView, GpuTexture targetDepth, GpuTextureView targetDepthView, int x, int y, int cell
   ) {
      try {
         renderModel(model, target, targetView, targetDepth, targetDepthView, x, y, cell);
      } catch (Throwable failure) {
         Diag.report(failure, "ItemIcons.render");
      }
   }

   /**
    * Wie {@link #render}, reicht Fehler aber weiter. Der Ablauf entspricht GuiItemAtlas.drawToSlot; den Nebel hat das Spiel
    * zu diesem Zeitpunkt schon abgeschaltet. Die Farben im Blatt sind mit ihrer Deckkraft verrechnet, beim Einsetzen gehoert
    * deshalb {@link VGl#premultipliedId} dazu.
    */
   static void renderModel(
      ItemStackRenderState model, GpuTexture target, GpuTextureView targetView, GpuTexture targetDepth, GpuTextureView targetDepthView, int x, int y, int cell
   ) {
      Minecraft mc = Minecraft.getInstance();
      int side = target.getWidth(0);
      int bottom = side - y - cell;
      RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target, CLEAR, targetDepth, FAR, x, bottom, cell, cell, 0);
      GpuBufferSlice lightsBefore = RenderSystem.getShaderLights();
      GpuBufferSlice projectionBefore = RenderSystem.getProjectionMatrixBuffer();
      ProjectionType projectionTypeBefore = RenderSystem.getProjectionType();
      Matrix4fStack modelView = RenderSystem.getModelViewStack();
      modelView.pushMatrix();
      modelView.identity();
      boolean done = false;

      try {
         if (projectionBuffer == null) {
            projectionBuffer = new ProjectionMatrixBuffer("vexor icons");
         }

         PROJECTION.setupOrtho(-1000.0F, 1000.0F, side, side, true);
         RenderSystem.setProjectionMatrix(projectionBuffer.getBuffer(PROJECTION), ProjectionType.ORTHOGRAPHIC);
         RenderSystem.enableScissorForRenderTypeDraws(x, bottom, cell, cell);
         mc.gameRenderer.lighting().setupFor(model.usesBlockLight() ? Lighting.Entry.ITEMS_3D : Lighting.Entry.ITEMS_FLAT);
         PoseStack pose = new PoseStack();
         pose.translate(x + cell * 0.5F, y + cell * 0.5F, 0.0F);
         pose.scale(cell, -cell, cell);
         model.submit(pose, submits, FULL_LIGHT, OverlayTexture.NO_OVERLAY, 0);

         try (
            FeatureRenderDispatcher.PreparedFrame prepared = mc.gameRenderer.featureRenderDispatcher().prepareFrame(submits);
            RenderPass pass = RenderSystem.getDevice()
               .createCommandEncoder()
               .createRenderPass(() -> "Vexor item icon", targetView, Optional.empty(), targetDepthView, OptionalDouble.empty())
         ) {
            RenderSystem.bindDefaultUniforms(pass);
            FeatureRenderDispatcher.renderAllFeatures(pass, prepared);
         }

         done = true;
      } finally {
         if (!done) {
            // Kann noch halbe Auftraege enthalten, die sonst im naechsten Symbol landen.
            submits = new SubmitNodeStorage();
         }

         RenderSystem.disableScissorForRenderTypeDraws();
         RenderSystem.setShaderLights(lightsBefore);
         RenderSystem.setProjectionMatrix(projectionBefore, projectionTypeBefore);
         modelView.popMatrix();
      }
   }

   static void dispose(GpuTexture texture) {
      if (texture != null && !texture.isClosed()) {
         texture.close();
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class Cell {
      int texture;
      float u0;
      float v0;
      float u1;
      float v1;
   }

   @Environment(EnvType.CLIENT)
   private static final class Sheet {
      final int px;
      final Object2ObjectOpenHashMap<Object, ItemIcons.Cell> cells = new Object2ObjectOpenHashMap<>();
      GpuTexture color;
      GpuTextureView colorView;
      int filled;
      int lastUsed;

      Sheet(int px) {
         this.px = px;
      }

      boolean full() {
         int perRow = SHEET_SIDE / this.px;
         return this.filled >= perRow * perRow;
      }

      void release() {
         if (this.colorView != null) {
            this.colorView.close();
         }

         dispose(this.color);
         this.colorView = null;
         this.color = null;
         this.cells.clear();
      }
   }
}
