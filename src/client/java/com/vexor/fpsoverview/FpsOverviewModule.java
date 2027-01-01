package com.vexor.fpsoverview;

import imgui.ImDrawList;
import imgui.ImFont;
import java.util.Arrays;
import java.util.Locale;
import net.vexor.client.event.impl.Render3DEvent;
import net.vexor.client.gui.VexorWidgets;
import net.vexor.client.gui.GuiPalette;
import net.vexor.client.imgui.ImGuiManager;
import net.vexor.client.module.ClientModule;
import net.vexor.client.module.HudOverlayProvider;
import net.vexor.client.module.ModuleCategory;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;

/**
 * FPS overview HUD panel (top left): FPS, frame-time statistics (average, 95th and 99th percentile, max, jitter, spikes),
 * a frame-time graph and a split of the frame time between 3D world rendering and the rest.
 *
 * The statistics and all text are recomputed four times a second. Each frame only draws the cached strings.
 */
@Environment(EnvType.CLIENT)
public final class FpsOverviewModule extends ClientModule implements HudOverlayProvider {
   private static final int SAMPLES = FrameClock.SAMPLES;
   private static final long STATS_INTERVAL_NANOS = 250_000_000L;
   private static final int DIM = -4542808;
   private final float[] frameMs = FrameClock.MS;
   private final float[] scratch = new float[SAMPLES];
   private long nextStats;
   // cached statistics (ms unless noted)
   private float cachedAvg;
   private float cachedP95;
   private float cachedP99;
   private float cachedMax;
   private float cachedJitter;
   private int cachedSpikes;
   private float cachedShare;
   // cached text, rebuilt in refreshText()
   private String txtFps = "0";
   private String txtJitter = "";
   private String txtSpikes = "";
   private String txtAvg = "";
   private String txtP95 = "";
   private String txtLow = "";
   private String txtMax = "";
   private String txtD3 = "";
   private String txtRest = "";

   public FpsOverviewModule() {
      super(
         "fps-overview",
         "FPS Overview",
         "Detailed FPS panel at the top left: FPS, average / 95th / 99th percentile frame time, max, jitter, spikes, frame-time graph and the share of each frame spent in the 3D world.",
         ModuleCategory.CLIENT
      );
   }

   @Override
   public boolean isHudOverlayEnabled() {
      return this.isEnabled();
   }

   @Override
   public void renderHudOverlay(ImDrawList dl, float screenW, float screenH) {
      long now = System.nanoTime();
      if (now >= this.nextStats) {
         this.nextStats = now + STATS_INTERVAL_NANOS;
         this.refreshStats();
         this.refreshText();
      }

      float s = VexorWidgets.s(1.0F);
      float x = VexorWidgets.s(10.0F);
      float y = VexorWidgets.s(10.0F);
      float w = VexorWidgets.s(340.0F);
      float h = VexorWidgets.s(184.0F);
      float r = VexorWidgets.s(10.0F);
      int accent = GuiPalette.accent() | 0xFF000000;
      ImFont font = ImGuiManager.getInstance().hudLabelFont();

      dl.addRectFilled(x, y, x + w, y + h, VexorWidgets.c(VexorWidgets.withAlpha(-16777216, 0.72F)), r);
      dl.addRect(x, y, x + w, y + h, VexorWidgets.c(VexorWidgets.withAlpha(accent, 0.35F)), r, 0, s);

      float pad = VexorWidgets.s(14.0F);

      // left column: FPS, jitter, spikes
      VexorWidgets.text(dl, font, x + pad, y + VexorWidgets.s(10.0F), DIM, "FPS");
      VexorWidgets.text(dl, font, x + pad, y + VexorWidgets.s(24.0F), -1, this.txtFps);
      VexorWidgets.text(dl, font, x + pad, y + VexorWidgets.s(48.0F), DIM, this.txtJitter);
      VexorWidgets.text(dl, font, x + pad, y + VexorWidgets.s(62.0F), DIM, this.txtSpikes);

      // right column: frame-time percentiles
      float rx = x + w - pad;
      this.rightText(dl, font, rx, y + VexorWidgets.s(10.0F), -1, this.txtAvg);
      this.rightText(dl, font, rx, y + VexorWidgets.s(26.0F), DIM, this.txtP95);
      this.rightText(dl, font, rx, y + VexorWidgets.s(42.0F), DIM, this.txtLow);
      this.rightText(dl, font, rx, y + VexorWidgets.s(58.0F), DIM, this.txtMax);

      // graph
      float gx = x + pad;
      float gy = y + VexorWidgets.s(80.0F);
      float gw = w - VexorWidgets.s(28.0F);
      float gh = VexorWidgets.s(60.0F);
      float top = Math.max(33.4F, this.cachedMax);
      int line = VexorWidgets.c(VexorWidgets.withAlpha(accent, 0.95F));
      float px = 0.0F;
      float py = 0.0F;
      for (int i = 0; i < SAMPLES; i++) {
         float ms = this.frameMs[(FrameClock.head + i) % SAMPLES];
         float sx = gx + gw * i / (SAMPLES - 1);
         float sy = gy + gh - gh * Math.min(1.0F, ms / top);
         if (i > 0) {
            dl.addLine(px, py, sx, sy, line, s * 1.4F);
         }

         if (ms > this.cachedAvg * 2.0F && ms > 20.0F) {
            dl.addCircleFilled(sx, sy, VexorWidgets.s(2.5F), VexorWidgets.c(VexorWidgets.withAlpha(accent, 0.9F)), 10);
         }

         px = sx;
         py = sy;
      }

      // frame split: 3D world vs. rest
      float by = y + h - VexorWidgets.s(30.0F);
      float bh = VexorWidgets.s(6.0F);
      dl.addRectFilled(gx, by, gx + gw, by + bh, VexorWidgets.c(VexorWidgets.withAlpha(-1, 0.10F)), bh * 0.5F);
      dl.addRectFilled(gx, by, gx + gw * this.cachedShare, by + bh, VexorWidgets.c(VexorWidgets.withAlpha(accent, 0.95F)), bh * 0.5F);
      VexorWidgets.text(dl, font, gx, by + VexorWidgets.s(10.0F), DIM, this.txtD3);
      VexorWidgets.text(dl, font, gx + gw - VexorWidgets.textWidth(font, this.txtRest), by + VexorWidgets.s(10.0F), DIM, this.txtRest);
   }

   private void rightText(ImDrawList dl, ImFont font, float rightEdge, float y, int color, String text) {
      VexorWidgets.text(dl, font, rightEdge - VexorWidgets.textWidth(font, text), y, color, text);
   }

   private int fpsOf(float ms) {
      return ms > 0.0F ? Math.round(1000.0F / ms) : 0;
   }

   private float latest() {
      return this.frameMs[(FrameClock.head + SAMPLES - 1) % SAMPLES];
   }

   /** Recomputes all cached statistics from the sample ring (called four times a second). */
   private void refreshStats() {
      int n = 0;
      float sum = 0.0F;
      for (float v : this.frameMs) {
         if (v > 0.0F) {
            this.scratch[n++] = v;
            sum += v;
         }
      }

      if (n == 0) {
         this.cachedAvg = this.cachedP95 = this.cachedP99 = this.cachedMax = this.cachedJitter = 0.0F;
         this.cachedSpikes = 0;
      } else {
         float avg = sum / n;
         float var = 0.0F;
         int spikes = 0;
         for (int i = 0; i < n; i++) {
            float v = this.scratch[i];
            float d = v - avg;
            var += d * d;
            if (v > avg * 2.0F && v > 20.0F) {
               spikes++;
            }
         }

         Arrays.sort(this.scratch, 0, n);
         this.cachedAvg = avg;
         this.cachedJitter = (float)Math.sqrt(var / n);
         this.cachedP95 = this.scratch[Math.min(n - 1, (int)(n * 0.95F))];
         this.cachedP99 = this.scratch[Math.min(n - 1, (int)(n * 0.99F))];
         this.cachedMax = this.scratch[n - 1];
         this.cachedSpikes = spikes;
      }

      float d3 = Render3DEvent.lastDurationNanos() / 1000000.0F;
      float last = this.latest();
      this.cachedShare = last > 0.0F ? Math.min(1.0F, d3 / last) : 0.0F;
   }

   /** Builds every label once per refresh, so the per-frame draw does no String.format work. */
   private void refreshText() {
      float d3 = Render3DEvent.lastDurationNanos() / 1000000.0F;
      this.txtFps = Integer.toString(Minecraft.getInstance().getFps());
      this.txtJitter = String.format(Locale.ROOT, "Jitter %.2f ms", this.cachedJitter);
      this.txtSpikes = String.format(Locale.ROOT, "Spitzen %d / %d", this.cachedSpikes, SAMPLES);
      this.txtAvg = String.format(Locale.ROOT, "Ø %.2f ms", this.cachedAvg);
      this.txtP95 = String.format(Locale.ROOT, "95 %%: %.2f ms", this.cachedP95);
      this.txtLow = String.format(Locale.ROOT, "1%%-Low: %d FPS", this.fpsOf(this.cachedP99));
      this.txtMax = String.format(Locale.ROOT, "Max %.1f ms (%d FPS)", this.cachedMax, this.fpsOf(this.cachedMax));
      this.txtD3 = String.format(Locale.ROOT, "3D-Welt %.2f ms (%d %%)", d3, Math.round(this.cachedShare * 100.0F));
      this.txtRest = String.format(Locale.ROOT, "Rest %d %%", Math.round((1.0F - this.cachedShare) * 100.0F));
   }
}
