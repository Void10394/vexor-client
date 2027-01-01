package net.vexor.client.gui;

import imgui.ImDrawList;
import imgui.ImFont;
import imgui.ImFontConfig;
import imgui.ImFontGlyph;
import imgui.ImGui;
import imgui.ImGuiIO;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.vexor.client.imgui.ImGuiManager;
import net.vexor.client.module.impl.client.SpotifyHudModule;
import net.vexor.client.util.spotify.AlbumArt;
import net.vexor.client.util.spotify.Lyrics;
import net.vexor.client.util.spotify.NowPlaying;
import net.vexor.client.util.spotify.SyncedLyrics;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

public final class VexSpotify {
   private static final int GREEN = -14756000;
   private static final int WHITE = -1;
   private static final int GREY = -5725542;
   private static long lastNs;
   private static float time;
   private static float pillW = -1.0F;
   private static float pillVis;
   private static String curText = "";
   private static String oldText = "";
   private static float textSwap = 1.0F;
   private static float marquee;
   private static final float[] eq = new float[4];
   private static float progress;
   private static String trackKey = "";
   private static float npT = 99.0F;
   private static String npTitle = "";
   private static String npArtist = "";
   private static final List<VexSpotify.Word> words = new ArrayList<>();
   private static long wordLineStart = Long.MIN_VALUE;
   private static int wordNext;
   private static long lastPos = -1L;
   private static final Random rnd = new Random();
   private static volatile long wordsActiveNs;
   private static Method artTex;
   private static Method texId;
   private static Method optFov;
   private static Method optVal;
   private static Field optField;
   private static boolean reflFail;
   private static final Map<String, Method> RM = new HashMap<>();
   private static float stScale = 1.0F;
   private static float boxX = -1.0F;
   private static float boxY;
   private static float boxWd;
   public static volatile ImFont bigFont;
   private static ImFont glyphFont;
   private static final Map<Integer, float[]> glyphs = new HashMap<>();
   private static final List<VexSpotify.SkyLine> lines = new ArrayList<>();
   private static long skyLineStart = Long.MIN_VALUE;
   private static int sideFlip = 1;

   private VexSpotify() {
   }

   public static boolean skyLineHidden() {
      return System.nanoTime() - wordsActiveNs < 400000000L;
   }

   static int col(int var0, float var1) {
      int var2 = Math.round((var0 >>> 24 & 0xFF) * Math.max(0.0F, Math.min(1.0F, var1)));
      int var3 = var0 >> 16 & 0xFF;
      int var4 = var0 >> 8 & 0xFF;
      int var5 = var0 & 0xFF;
      return var2 << 24 | var5 << 16 | var4 << 8 | var3;
   }

   static int accent() {
      try {
         int var0 = GuiPalette.accent();
         int var1 = var0 & 0xFF;
         int var2 = var0 >> 8 & 0xFF;
         int var3 = var0 >> 16 & 0xFF;
         return 0xFF000000 | var1 << 16 | var2 << 8 | var3;
      } catch (Throwable var4) {
         return -7907628;
      }
   }

   static float clamp(float var0) {
      return var0 < 0.0F ? 0.0F : (var0 > 1.0F ? 1.0F : var0);
   }

   static float easeOut(float var0) {
      var0 = clamp(var0);
      float var1 = 1.0F - var0;
      return 1.0F - var1 * var1 * var1;
   }

   static float back(float var0) {
      var0 = clamp(var0);
      float var1 = 1.70158F;
      float var2 = var1 + 1.0F;
      return 1.0F + var2 * (var0 - 1.0F) * (var0 - 1.0F) * (var0 - 1.0F) + var1 * (var0 - 1.0F) * (var0 - 1.0F);
   }

   static float approach(float var0, float var1, float var2, float var3) {
      return var0 + (var1 - var0) * Math.min(1.0F, var3 * var2);
   }

   static float tw(ImFont var0, float var1, String var2) {
      return var0 == null ? var2.length() * var1 * 0.5F : var0.calcTextSizeAX(var1, Float.MAX_VALUE, 0.0F, var2);
   }

   static void text(ImDrawList var0, ImFont var1, float var2, float var3, float var4, int var5, float var6, String var7) {
      if (!(var6 <= 0.003F) && !var7.isEmpty()) {
         if (var1 == null) {
            var0.addText(var3, var4, col(var5, var6), var7);
         } else {
            var0.addText(var1, Math.max(1, Math.round(var2)), var3, var4, col(var5, var6), var7);
         }
      }
   }

   private static final Map<Long, Map<Integer, float[]>> SMOOTH_GLYPHS = new HashMap<>();
   private static int glyphCacheRefreshFrame = Integer.MIN_VALUE;

   /**
    * The cached glyph UVs point into the font atlas. When the atlas is rebuilt (font or GUI scale change) the old UVs show
    * other letters, which looked like garbled Spotify text. The imgui-java binding exposes no atlas-change signal, so the
    * caches are dropped at most once per second (60 frames) instead of every frame. Stale UVs can therefore last up to a
    * second after a rebuild, but glyphs stay cached in between.
    */
   private static void syncGlyphCache() {
      int frame = ImGui.getFrameCount();
      if (frame - glyphCacheRefreshFrame >= 60 || frame < glyphCacheRefreshFrame) {
         glyphCacheRefreshFrame = frame;
         SMOOTH_GLYPHS.clear();
         glyphs.clear();
      }
   }

   /**
    * Like text(), but with sub-pixel positioning: ImGui floors the start position of addText, which makes slowly sliding
    * text (marquee, swap animation) step one pixel at a time. Glyphs are drawn as textured quads at exact positions.
    */
   static void smoothText(ImDrawList dl, ImFont font, float size, float x, float y, int color, float alpha, String str) {
      SpotifyHudModule module = SpotifyHudModule.active();
      if (font == null || module != null && !module.smoothText()) {
         text(dl, font, size, x, y, color, alpha, str);
         return;
      }

      if (alpha <= 0.003F || str.isEmpty()) {
         return;
      }

      syncGlyphCache();
      Map<Integer, float[]> cache = SMOOTH_GLYPHS.computeIfAbsent(font.ptr, key -> new HashMap<>());
      float scale = size / font.getFontSize();
      int col = col(color, alpha);
      float pen = x;
      int i = 0;
      while (i < str.length()) {
         int cp = str.codePointAt(i);
         i += Character.charCount(cp);
         float[] g = cache.get(cp);
         if (g == null) {
            ImFontGlyph glyph = font.findGlyph(cp);
            g = glyph == null
               ? new float[9]
               : new float[]{glyph.getX0(), glyph.getY0(), glyph.getX1(), glyph.getY1(), glyph.getU0(), glyph.getV0(), glyph.getU1(), glyph.getV1(), glyph.getAdvanceX()};
            cache.put(cp, g);
         }

         if (g[2] > g[0] && g[3] > g[1]) {
            // the draw list's current texture is the font atlas (same as addText)
            dl.primReserve(6, 4);
            dl.primRectUV(pen + g[0] * scale, y + g[1] * scale, pen + g[2] * scale, y + g[3] * scale, g[4], g[5], g[6], g[7], col);
         }

         pen += g[8] * scale;
      }
   }

   static void shadowText(ImDrawList var0, ImFont var1, float var2, float var3, float var4, int var5, float var6, String var7, float var8) {
      text(var0, var1, var2, var3 + var8, var4 + var8, -16777216, var6 * 0.55F, var7);
      text(var0, var1, var2, var3 - var8 * 0.5F, var4, -16777216, var6 * 0.18F, var7);
      text(var0, var1, var2, var3 + var8 * 0.5F, var4 - var8 * 0.5F, -16777216, var6 * 0.18F, var7);
      text(var0, var1, var2, var3, var4, var5, var6, var7);
   }

   static Object call(Object var0, String var1) {
      if (var0 == null) {
         return null;
      }

      try {
         String var2 = var0.getClass().getName() + "#" + var1;
         Method var3 = RM.get(var2);
         if (var3 == null) {
            var3 = var0.getClass().getDeclaredMethod(var1);
            var3.setAccessible(true);
            RM.put(var2, var3);
         }

         return var3.invoke(var0);
      } catch (Throwable var4) {
         return null;
      }
   }

   public static float boxW(Object var0) {
      if ("HIDDEN".equals(String.valueOf(call(var0, "look")))) {
         return call(var0, "width") instanceof Float var2 ? var2 : 0.0F;
      } else {
         return 600.0F * uis() * stScale;
      }
   }

   public static float boxH(Object var0) {
      if ("HIDDEN".equals(String.valueOf(call(var0, "look")))) {
         return call(var0, "height") instanceof Float var2 ? var2 : 0.0F;
      } else {
         return 46.0F * uis() * stScale;
      }
   }

   static float uis() {
      try {
         return Math.max(0.5F, ImGuiManager.getInstance().uiScale());
      } catch (Throwable var1) {
         return 1.0F;
      }
   }

   public static void draw(HudRenderer var0, ImDrawList var1, Object var2, Object var3, boolean var4, Object var5) {
      try {
         boxX = -1.0F;
         if (var2 instanceof HudLayoutStore.HudElementState var6) {
            stScale = var6.scale > 0.05F ? var6.scale : 1.0F;
            Object var7 = call(var5, "xOffset");
            Object var8 = call(var5, "yOffset");
            boxX = var6.x + (var7 instanceof Float var9 ? var9 : 0.0F);
            boxY = var6.y + (var8 instanceof Float var11 ? var11 : 0.0F);
            boxWd = var6.width;
         }

         draw0(var0, var1, var3, var4, var5);
      } catch (Throwable var10) {
      }
   }

   private static void draw0(HudRenderer var0, ImDrawList var1, Object var2, boolean var3, Object var4) {
      long var5 = System.nanoTime();
      float var7 = lastNs == 0L ? 0.016F : Math.min(0.1F, (float)(var5 - lastNs) / 1.0E9F);
      lastNs = var5;
      time += var7;
      float var9 = call(var4, "alpha") instanceof Float var10 ? var10 : 1.0F;
      if (!(var9 <= 0.001F)) {
         ImGuiManager var33 = ImGuiManager.getInstance();
         float var11 = Math.max(0.5F, var33.uiScale());
         float var12 = var11 * stScale;
         float var13 = ImGui.getIO().getDisplaySizeX();
         float var14 = ImGui.getIO().getDisplaySizeY();
         SpotifyHudModule var15 = SpotifyHudModule.active();
         NowPlaying var16 = var15 == null ? null : var15.nowPlaying();
         boolean var17 = var16 != null && var16.hasTrack();
         boolean var18 = var2 == null || "HIDDEN".equals(String.valueOf(call(var2, "look")));
         String var19 = var17 ? safe(var16.title()) : safe((String)call(var2, "title"));
         String var20 = var17 ? safe(var16.artist()) : safe((String)call(var2, "artist"));
         long var21 = var17 ? var16.positionAt(System.currentTimeMillis()) : 0L;
         long var23 = var17 ? var16.durationMs() : 0L;
         SyncedLyrics var25 = null;
         if (var17) {
            try {
               Lyrics var26 = var15.lyricsFor(var16);
               if (var26 != null && "SYNCED".equals(String.valueOf(var26.status()))) {
                  var25 = var26.synced();
               }
            } catch (Throwable var32) {
            }
         }

         String var34 = "";
         int var27 = -1;
         if (var25 != null && !var25.isEmpty()) {
            var27 = var25.indexAt(var21);
            if (var27 >= 0 && var27 < var25.size()) {
               SyncedLyrics.Line var28 = var25.line(var27);
               if (var28 != null && !var28.isGap()) {
                  var34 = safe(var28.text()).trim();
               }
            }
         }

         String var35 = var19 + "|" + var20;
         if (var17 && !var19.isEmpty() && !var35.equals(trackKey)) {
            trackKey = var35;
            npTitle = var19;
            npArtist = var20;
            npT = 0.0F;
            lines.clear();
            skyLineStart = Long.MIN_VALUE;
         }

         npT += var7;
         boolean var29 = var17 && var15.skyLyrics() && !var3;
         if (var29) {
            updateWords(var25, var27, var21, var16.playing(), var7, var11);
            drawWords(var1, var33, var13, var14, var11, var9);
            if (var25 != null && !var25.isEmpty()) {
               wordsActiveNs = var5;
            }
         } else if (!lines.isEmpty() && !var17) {
            lines.clear();
         }

         if (var17 && npT < 5.2F && !var3) {
            drawNowPlaying(var1, var33, var13, var14, var11, var9);
         }

         float var30 = (var17 || var3) && !var18 ? 1.0F : 0.0F;
         pillVis = approach(pillVis, var30, 7.0F, var7);
         if (!(pillVis < 0.01F)) {
            String var31 = !var34.isEmpty() && var15 != null && var15.showLyrics()
               ? var34
               : (var19.isEmpty() ? "Spotify" : (var20.isEmpty() ? var19 : var19 + "  ·  " + var20));
            drawIsland(
               var0,
               var1,
               var33,
               var16,
               var13,
               var12,
               var9 * pillVis,
               var31,
               var17 && var16.playing(),
               var23 > 0L ? clamp((float)var21 / (float)var23) : 0.0F,
               var7
            );
         }
      }
   }

   private static float alignX(int align, float left, float right, float width) {
      if (align < 0) {
         return left;
      }

      return align > 0 ? right - width : (left + right) * 0.5F - width * 0.5F;
   }

   static String safe(String var0) {
      return var0 == null ? "" : var0;
   }

   private static void drawIsland(
      HudRenderer var0,
      ImDrawList var1,
      ImGuiManager var2,
      NowPlaying var3,
      float var4,
      float var5,
      float var6,
      String var7,
      boolean var8,
      float var9,
      float var10
   ) {
      ImFont var11 = var2.hudTextFont();
      ImFont var12 = var2.hudValueFont();
      ImFont var13 = var2.hudLabelFont();
      float var14 = 32.0F * var5;
      float var15 = boxX >= 0.0F ? boxY + 7.0F * var5 : 9.0F * var5;
      float var16 = boxX >= 0.0F ? boxX + boxWd * 0.5F : var4 * 0.5F;
      float var17 = 15.0F * var5;
      if (!var7.equals(curText)) {
         oldText = curText;
         curText = var7;
         textSwap = 0.0F;
         marquee = 0.0F;
      }

      textSwap = Math.min(1.0F, textSwap + var10 / 0.38F);
      float var18 = tw(var11, var17, curText);
      float var19 = Math.max(230.0F * var5, Math.min(440.0F * var5, var18 + 96.0F * var5));
      if (pillW < 0.0F) {
         pillW = var19;
      }

      pillW = approach(pillW, var19, 6.0F, var10);
      float var20 = var16 - pillW * 0.5F;
      float var21 = var16 + pillW * 0.5F;
      float var22 = var14 * 0.5F;
      int var23 = accent();
      var1.addRectFilled(var20 + 2.0F * var5, var15 + 4.0F * var5, var21 + 2.0F * var5, var15 + var14 + 5.0F * var5, col(-16777216, 0.35F * var6), var22);
      var1.addRectFilled(var20, var15, var21, var15 + var14, col(-16053748, 0.93F * var6), var22);
      var1.addRectFilledMultiColor(
         var20 + var22 * 0.6F,
         var15 + 1.0F,
         var21 - var22 * 0.6F,
         var15 + var14 * 0.5F,
         col(-1, 0.06F * var6),
         col(-1, 0.06F * var6),
         col(-1, 0.0F),
         col(-1, 0.0F)
      );
      var1.addRect(var20, var15, var21, var15 + var14, col(var23, 0.32F * var6), var22, 0, 1.0F * var5);
      float var24 = var20 + var22;
      float var25 = var15 + var14 * 0.5F;
      float var26 = 10.0F * var5;
      if (var8) {
         float var27 = time * 0.8F % 1.0F;
         var1.addCircle(var24, var25, var26 + var27 * 6.0F * var5, col(-14756000, 0.45F * (1.0F - var27) * var6), 24, 1.2F * var5);
      }

      boolean var55 = false;
      if (var3 != null && var3.art() != null) {
         var55 = drawArt(var0, var1, var3, var24 - var26, var25 - var26, var24 + var26, var25 + var26, var6);
      }

      if (!var55) {
         var1.addCircleFilled(var24, var25, var26, col(-14756000, var6), 24);
         if (var8) {
            var1.addLine(var24 - 4.2F * var5, var25 + 0.2F * var5, var24 - 1.2F * var5, var25 + 3.2F * var5, col(-16053748, var6), 2.2F * var5);
            var1.addLine(var24 - 1.2F * var5, var25 + 3.2F * var5, var24 + 4.6F * var5, var25 - 3.4F * var5, col(-16053748, var6), 2.2F * var5);
         } else {
            var1.addRectFilled(var24 - 3.6F * var5, var25 - 4.0F * var5, var24 - 1.2F * var5, var25 + 4.0F * var5, col(-16053748, var6), 1.0F);
            var1.addRectFilled(var24 + 1.2F * var5, var25 - 4.0F * var5, var24 + 3.6F * var5, var25 + 4.0F * var5, col(-16053748, var6), 1.0F);
         }
      } else {
         var1.addCircle(var24, var25, var26 + 0.5F * var5, col(-14756000, 0.9F * var6), 24, 1.4F * var5);
      }

      float var28 = var21 - var22 - 9.0F * var5;
      float var29 = var15 + var14 * 0.5F + 7.0F * var5;

      for (int var30 = 0; var30 < 4; var30++) {
         float var31 = var8
            ? 0.25F + 0.75F * Math.abs((float)Math.sin(time * (5.1F + var30 * 1.7F) + var30 * 1.9F) * (0.6F + 0.4F * (float)Math.sin(time * 2.3F + var30)))
            : 0.18F;
         eq[var30] = approach(eq[var30], var31, 14.0F, var10);
         float var32 = var28 + var30 * 4.6F * var5;
         float var33 = 14.0F * var5 * eq[var30];
         var1.addRectFilled(var32, var29 - var33, var32 + 2.8F * var5, var29, col(-14756000, var6 * (0.75F + 0.25F * eq[var30])), 1.2F * var5);
      }

      float var56 = var20 + var22 * 2.0F + 6.0F * var5;
      float var57 = var28 - 10.0F * var5;
      float var58 = var57 - var56;
      float var59 = var15 + var14 * 0.5F - var17 * 0.62F;
      var1.pushClipRect(var56, var15, var57, var15 + var14, true);
      float var34 = easeOut(textSwap);
      SpotifyHudModule hudModule = SpotifyHudModule.active();
      int align = hudModule == null ? 0 : hudModule.textPosition();
      float speed = hudModule == null ? 1.0F : hudModule.scrollSpeed();
      boolean scroll = hudModule == null || hudModule.scrollTitles();
      float pad = 4.0F * var5;
      if (var34 < 1.0F && !oldText.isEmpty()) {
         float var35 = tw(var11, var17, oldText);
         float var36 = var35 <= var58 ? alignX(align, var56 + pad, var57 - pad, var35) : var56;
         smoothText(var1, var11, var17, var36, var59 - 9.0F * var5 * var34, -1, var6 * (1.0F - var34), oldText);
      }

      if (var18 <= var58 || !scroll) {
         float x = var18 <= var58 ? alignX(align, var56 + pad, var57 - pad, var18) : var56 + pad;
         smoothText(var1, var11, var17, x, var59 + 9.0F * var5 * (1.0F - var34), -1, var6 * var34, curText);
      } else {
         float var60 = 46.0F * var5;
         marquee = marquee + var10 * 34.0F * var5 * speed * (textSwap >= 1.0F ? 1.0F : 0.0F);
         float var62 = 40.800003F * var5;
         float var37 = Math.max(0.0F, marquee % (var18 + var60 + var62) - var62);
         float var38 = var56 - var37;
         smoothText(var1, var11, var17, var38, var59 + 9.0F * var5 * (1.0F - var34), -1, var6 * var34, curText);
         smoothText(var1, var11, var17, var38 + var18 + var60, var59 + 9.0F * var5 * (1.0F - var34), -1, var6 * var34, curText);
      }

      var1.popClipRect();
      var1.addRectFilledMultiColor(
         var56,
         var15 + 2.0F,
         var56 + 10.0F * var5,
         var15 + var14 - 2.0F,
         col(-16053748, var6),
         col(-16053748, 0.0F),
         col(-16053748, 0.0F),
         col(-16053748, var6)
      );
      var1.addRectFilledMultiColor(
         var57 - 10.0F * var5,
         var15 + 2.0F,
         var57,
         var15 + var14 - 2.0F,
         col(-16053748, 0.0F),
         col(-16053748, var6),
         col(-16053748, var6),
         col(-16053748, 0.0F)
      );
      progress = approach(progress, var9, 6.0F, var10);
      float var61 = var20 + var22;
      float var63 = var21 - var22;
      float var64 = var15 + var14 - 2.2F * var5;
      var1.addLine(var61, var64, var63, var64, col(-1, 0.08F * var6), 1.4F * var5);
      if (progress > 0.002F) {
         var1.addLine(var61, var64, var61 + (var63 - var61) * progress, var64, col(var23, 0.9F * var6), 1.4F * var5);
      }

      int var65 = 0;
      int var39 = -1;

      try {
         Minecraft var40 = Minecraft.getInstance();
         var65 = var40.getFps();
         ClientPacketListener var41 = var40.getConnection();
         if (var41 != null && var40.player != null) {
            PlayerInfo var42 = var41.getPlayerInfo(var40.player.getUUID());
            if (var42 != null) {
               var39 = Math.max(0, var42.getLatency());
            }
         }
      } catch (Throwable var54) {
      }

      float var66 = 16.0F * var5;
      float var67 = 12.0F * var5;
      float var68 = var15 + var14 * 0.5F;
      String var43 = String.valueOf(var65);
      float var44 = tw(var12, var66, var43);
      float var45 = tw(var13, var67, " fps");
      float var46 = var20 - 12.0F * var5 - var44 - var45;
      shadowText(var1, var12, var66, var46, var68 - var66 * 0.6F, -1, var6, var43, 1.2F * var5);
      text(var1, var13, var67, var46 + var44, var68 - var67 * 0.45F, -5725542, var6, " fps");
      if (var39 >= 0) {
         String var47 = String.valueOf(var39);
         float var48 = var21 + 12.0F * var5;
         shadowText(var1, var12, var66, var48, var68 - var66 * 0.6F, -1, var6, var47, 1.2F * var5);
         float var49 = var48 + tw(var12, var66, var47) + 6.0F * var5;
         int var50 = var39 < 60 ? 4 : (var39 < 120 ? 3 : (var39 < 200 ? 2 : 1));
         int var51 = var39 < 80 ? -14756000 : (var39 < 160 ? -7782411 : -1748149);

         for (int var52 = 0; var52 < 4; var52++) {
            float var53 = (4.0F + var52 * 2.6F) * var5;
            var1.addRectFilled(
               var49 + var52 * 4.0F * var5,
               var68 + 5.5F * var5 - var53,
               var49 + var52 * 4.0F * var5 + 2.6F * var5,
               var68 + 5.5F * var5,
               col(var52 < var50 ? var51 : -1, var52 < var50 ? var6 : 0.2F * var6),
               1.0F * var5
            );
         }
      }
   }

   private static boolean drawArt(HudRenderer var0, ImDrawList var1, NowPlaying var2, float var3, float var4, float var5, float var6, float var7) {
      if (!reflFail && var0 != null) {
         try {
            if (artTex == null) {
               artTex = HudRenderer.class.getDeclaredMethod("spotifyArtTexture", AlbumArt.class);
               artTex.setAccessible(true);
            }

            Object var8 = artTex.invoke(var0, var2.art());
            if (var8 == null) {
               return false;
            }

            if (texId == null) {
               texId = var8.getClass().getDeclaredMethod("id");
               texId.setAccessible(true);
            }

            int var9 = ((Number)texId.invoke(var8)).intValue();
            if (var9 <= 0) {
               return false;
            }

            var1.addImageRounded(var9, var3, var4, var5, var6, 0.0F, 0.0F, 1.0F, 1.0F, col(-1, var7), (var5 - var3) * 0.5F);
            return true;
         } catch (Throwable var10) {
            reflFail = true;
            return false;
         }
      } else {
         return false;
      }
   }

   private static void drawNowPlaying(ImDrawList var0, ImGuiManager var1, float var2, float var3, float var4, float var5) {
      float var6 = npT;
      float var7 = easeOut(var6 / 0.55F);
      float var8 = 1.0F - clamp((var6 - 4.4F) / 0.8F);
      float var9 = var5 * var7 * var8;
      if (!(var9 <= 0.003F)) {
         ImFont var10 = var1.menuItemFont();
         ImFont var11 = var1.hudLabelFont();
         ImFont var12 = var1.hudTextFont();
         int var13 = accent();
         float var14 = var2 * 0.5F;
         float var15 = var3 * 0.22F + 14.0F * var4 * (1.0F - var7) - 10.0F * var4 * (1.0F - var8);
         float var16 = Math.min(46.0F * var4, Math.max(30.0F * var4, var3 * 0.05F));
         float var17 = tw(var10, var16, npTitle);
         float var18 = var2 * 0.8F;
         if (var17 > var18) {
            var16 *= var18 / var17;
            var17 = var18;
         }

         float var19 = Math.max(var17, 220.0F * var4) * 0.5F + 60.0F * var4;
         float var20 = var16 + 70.0F * var4;
         var0.addRectFilled(var14 - var19, var15 - 12.0F * var4, var14 + var19, var15 + var20, col(-16777216, 0.28F * var9), 26.0F * var4);
         String var21 = "N O W   P L A Y I N G";
         float var22 = 12.0F * var4;
         float var23 = tw(var11, var22, var21);
         float var24 = var14 - var23 * 0.5F - 12.0F * var4;
         float var25 = var15 + var22 * 0.5F;
         var0.addCircleFilled(var24 - 2.0F * var4, var25 + 3.2F * var4, 2.6F * var4, col(var13, var9), 12);
         var0.addLine(var24 + 0.4F * var4, var25 + 3.0F * var4, var24 + 0.4F * var4, var25 - 5.0F * var4, col(var13, var9), 1.4F * var4);
         var0.addLine(var24 + 0.4F * var4, var25 - 5.0F * var4, var24 + 4.0F * var4, var25 - 3.0F * var4, col(var13, var9), 1.4F * var4);
         text(var0, var11, var22, var14 - var23 * 0.5F + 4.0F * var4, var15, var13, var9, var21);
         var15 += var22 + 10.0F * var4;
         float var26 = 0.92F + 0.08F * back(var6 / 0.6F);
         float var27 = var16 * var26;
         float var28 = tw(var10, var27, npTitle);
         shadowText(var0, var10, var27, var14 - var28 * 0.5F, var15 + (var16 - var27) * 0.5F, -1, var9, npTitle, 2.2F * var4);
         var15 += var16 + 8.0F * var4;
         float var29 = (var17 * 0.5F + 16.0F * var4) * easeOut((var6 - 0.25F) / 0.7F);
         if (var29 > 1.0F) {
            var0.addLine(var14 - var29, var15, var14 + var29, var15, col(var13, 0.9F * var9), 2.0F * var4);
            float var30 = 3.0F * var4;

            for (byte var31 = -1; var31 <= 1; var31 += 2) {
               float var32 = var14 + var31 * var29;
               var0.addTriangleFilled(var32 - var30, var15, var32, var15 - var30, var32 + var30, var15, col(var13, var9));
               var0.addTriangleFilled(var32 - var30, var15, var32, var15 + var30, var32 + var30, var15, col(var13, var9));
            }
         }

         var15 += 10.0F * var4;
         if (!npArtist.isEmpty()) {
            float var36 = 17.0F * var4;
            float var37 = tw(var12, var36, npArtist);
            float var38 = easeOut((var6 - 0.35F) / 0.6F);
            text(var0, var12, var36, var14 - var37 * 0.5F, var15 + 6.0F * var4 * (1.0F - var38), -2435892, var9 * var38, npArtist);
         }
      }
   }

   private static float[] camera() {
      try {
         Minecraft var0 = Minecraft.getInstance();
         if (var0 != null && var0.gameRenderer != null && var0.player != null) {
            Camera var1 = var0.gameRenderer.mainCamera();
            return var1 == null ? null : new float[]{var1.yRot(), var1.xRot(), fov(var0)};
         } else {
            return null;
         }
      } catch (Throwable var2) {
         return null;
      }
   }

   private static float fov(Object var0) {
      try {
         if (optField == null) {
            optField = var0.getClass().getField("options");
         }

         Object var1 = optField.get(var0);
         if (optFov == null) {
            optFov = var1.getClass().getMethod("fov");
         }

         Object var2 = optFov.invoke(var1);
         if (optVal == null) {
            optVal = var2.getClass().getMethod("get");
         }

         if (optVal.invoke(var2) instanceof Number var4) {
            return Math.max(30.0F, Math.min(110.0F, var4.floatValue()));
         }
      } catch (Throwable var5) {
      }

      return 70.0F;
   }

   public static void loadBigFont(ImGuiIO var0, float var1) {
      bigFont = null;

      try (InputStream var2 = VexSpotify.class.getResourceAsStream("/assets/vexor/fonts/manrope-bold.ttf")) {
         if (var2 != null) {
            byte[] var3 = var2.readAllBytes();
            ImFontConfig var4 = new ImFontConfig();
            var4.setOversampleH(2);
            var4.setOversampleV(2);
            var4.setPixelSnapH(false);
            bigFont = var0.getFonts().addFontFromMemoryTTF(var3, 64.0F * Math.max(1.0F, Math.min(2.0F, var1)), var4, var0.getFonts().getGlyphRangesDefault());
            var4.destroy();
         }
      } catch (Throwable var7) {
         bigFont = null;
      }
   }

   private static float[] glyph(ImFont var0, int var1) {
      syncGlyphCache();
      if (var0 != glyphFont) {
         glyphs.clear();
         glyphFont = var0;
      }

      float[] var2 = glyphs.get(var1);
      if (var2 == null) {
         ImFontGlyph var3 = var0.findGlyph(var1);
         if (var3 == null) {
            var2 = new float[]{0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F};
         } else {
            var2 = new float[]{
               var3.getX0(), var3.getY0(), var3.getX1(), var3.getY1(), var3.getU0(), var3.getV0(), var3.getU1(), var3.getV1(), var3.getAdvanceX()
            };
         }

         glyphs.put(var1, var2);
      }

      return var2;
   }

   private static void layout(VexSpotify.SkyLine var0, ImFont var1) {
      float var2 = var1.getFontSize();
      float var3 = glyph(var1, 32)[8];
      float var4 = var0.hdeg / var2;
      float var5 = 60.0F / var4;
      ArrayList<float[]> var6 = new ArrayList<>();
      ArrayList<Integer> var7 = new ArrayList<>();
      ArrayList<Integer> var8 = new ArrayList<>();
      ArrayList var9 = new ArrayList();
      float var10 = 0.0F;
      int var11 = 0;

      for (int var12 = 0; var12 < var0.words.length; var12++) {
         String var13 = var0.words[var12];
         float var14 = 0.0F;

         for (int var15 = 0; var15 < var13.length(); var15++) {
            var14 += glyph(var1, var13.charAt(var15))[8];
         }

         if (var10 > 0.0F && var10 + var3 + var14 > var5) {
            var9.add(var10);
            var10 = 0.0F;
            var11++;
         }

         if (var10 > 0.0F) {
            var10 += var3;
         }

         for (int var19 = 0; var19 < var13.length(); var19++) {
            float[] var16 = glyph(var1, var13.charAt(var19));
            if (var16[2] > var16[0]) {
               float var17 = var11 * var2 * 1.15F;
               var6.add(new float[]{var10 + var16[0], var16[1] + var17, var10 + var16[2], var16[3] + var17, var16[4], var16[5], var16[6], var16[7]});
               var7.add(var12);
               var8.add(var11);
            }

            var10 += var16[8];
         }
      }

      var9.add(var10);
      var0.q = var6.toArray(new float[0][]);
      var0.qWord = var7.stream().mapToInt(Integer::intValue).toArray();
      var0.qRow = var8.stream().mapToInt(Integer::intValue).toArray();
      var0.rowW = new float[var9.size()];

      for (int var18 = 0; var18 < var9.size(); var18++) {
         var0.rowW[var18] = (Float)var9.get(var18);
      }
   }

   private static void updateWords(SyncedLyrics var0, int var1, long var2, boolean var4, float var5, float var6) {
      for (int var7 = lines.size() - 1; var7 >= 0; var7--) {
         VexSpotify.SkyLine var8 = lines.get(var7);
         if (var8.outAge >= 0.0F) {
            var8.outAge += var5;
            if (var8.outAge > 0.9F) {
               lines.remove(var7);
            }
         } else if (var2 > var8.end + 600L || var2 + 1500L < var8.start) {
            var8.outAge = 0.0F;
         }
      }

      if (lastPos >= 0L && var2 + 1500L < lastPos) {
         lines.clear();
         skyLineStart = Long.MIN_VALUE;
      }

      lastPos = var2;
      if (var0 != null && var1 >= 0 && var1 < var0.size()) {
         SyncedLyrics.Line var17 = var0.line(var1);
         if (var17 != null && !var17.isGap()) {
            String var18 = safe(var17.text()).trim();
            if (!var18.isEmpty() && var17.timeMs() != skyLineStart) {
               float[] var9 = camera();
               if (var9 != null) {
                  skyLineStart = var17.timeMs();

                  for (VexSpotify.SkyLine var11 : lines) {
                     if (var11.outAge < 0.0F) {
                        var11.outAge = 0.0F;
                     }
                  }

                  VexSpotify.SkyLine var19 = new VexSpotify.SkyLine();
                  var19.start = var17.timeMs();
                  var19.end = var19.start + 6000L;
                  if (var1 + 1 < var0.size() && var0.line(var1 + 1) != null) {
                     var19.end = Math.max(var19.start + 800L, var0.line(var1 + 1).timeMs());
                  }

                  var19.words = var18.split("\\s+");
                  var19.times = new long[var19.words.length];
                  List var20 = var17.wordTimes();
                  long var12 = Math.min(var19.end - var19.start, 4200L);

                  for (int var14 = 0; var14 < var19.words.length; var14++) {
                     if (var20 != null && var20.size() == var19.words.length) {
                        long var15 = (Long)var20.get(var14);
                        var19.times[var14] = var15 < var19.start ? var19.start + var15 : var15;
                     } else {
                        var19.times[var14] = var19.start + (long)((float)var12 * 0.8F * var14 / Math.max(1, var19.words.length));
                     }
                  }

                  sideFlip = -sideFlip;
                  var19.yaw0 = var9[0] + sideFlip * (4.0F + rnd.nextFloat() * 18.0F);
                  var19.elev0 = Math.max(6.0F, Math.min(48.0F, -var9[1] + 9.0F + rnd.nextFloat() * 12.0F));
                  var19.tilt = (rnd.nextFloat() * 2.0F - 1.0F) * 0.12F;
                  var19.hdeg = 5.6F;
                  var19.q = null;
                  lines.add(var19);
               }
            }
         }
      }
   }

   private static void drawWords(ImDrawList var0, ImGuiManager var1, float var2, float var3, float var4, float var5) {
      if (!lines.isEmpty()) {
         float[] var6 = camera();
         if (var6 != null) {
            ImFont var7 = bigFont != null ? bigFont : var1.menuItemFont();
            if (var7 != null) {
               float var8 = var3 * 0.5F / (float)Math.tan(Math.toRadians(var6[2] * 0.5F));
               double var9 = Math.toRadians(var6[0]);
               double var11 = Math.toRadians(var6[1]);
               double var13 = -Math.sin(var9) * Math.cos(var11);
               double var15 = -Math.sin(var11);
               double var17 = Math.cos(var9) * Math.cos(var11);
               double var19 = -Math.cos(var9);
               double var21 = 0.0;
               double var23 = -Math.sin(var9);
               double var25 = var21 * var17 - var23 * var15;
               double var27 = var23 * var13 - var19 * var17;
               double var29 = var19 * var15 - var21 * var13;
               long var31 = lastPos;
               float[] var33 = new float[8];

               for (VexSpotify.SkyLine var35 : lines) {
                  if (var35.q == null || glyphFont != var7) {
                     layout(var35, var7);
                  }

                  float var36 = var35.hdeg / var7.getFontSize();
                  float var37 = var5 * (var35.outAge < 0.0F ? 1.0F : 1.0F - easeOut(var35.outAge / 0.8F));
                  float var38 = var35.outAge < 0.0F ? 0.0F : easeOut(var35.outAge / 0.8F) * 2.5F;
                  if (!(var37 <= 0.01F)) {
                     float var39 = var7.getFontSize();
                     int var40 = var35.rowW.length;

                     for (int var41 = 0; var41 <= 6; var41++) {
                        for (int var42 = 0; var42 < var35.q.length; var42++) {
                           int var43 = var35.qWord[var42];
                           float var44 = clamp((float)(var31 - var35.times[var43]) / 260.0F);
                           if (!(var44 <= 0.0F)) {
                              float var45 = easeOut(var44);
                              float var46 = var37 * var45;
                              float[] var47 = var35.q[var42];
                              float var48 = var35.rowW[var35.qRow[var42]];
                              boolean var49 = true;

                              for (int var50 = 0; var50 < 4 && var49; var50++) {
                                 float var51 = var50 != 0 && var50 != 3 ? var47[2] : var47[0];
                                 float var52 = var50 < 2 ? var47[1] : var47[3];
                                 float var53 = (var51 - var48 * 0.5F) * var36;
                                 float var54 = var35.elev0 + var38 + (1.0F - var45) * 1.4F - (var52 - var39 * 0.5F * var40) * var36 + var35.tilt * var53;
                                 double var55 = Math.toRadians(var54);
                                 double var57 = Math.toRadians(var35.yaw0 + var53 / Math.max(0.3, Math.cos(var55)));
                                 double var59 = -Math.sin(var57) * Math.cos(var55);
                                 double var61 = Math.sin(var55);
                                 double var63 = Math.cos(var57) * Math.cos(var55);
                                 double var65 = var59 * var13 + var61 * var15 + var63 * var17;
                                 if (var65 < 0.12) {
                                    var49 = false;
                                    break;
                                 }

                                 double var67 = var59 * var19 + var61 * var21 + var63 * var23;
                                 double var69 = var59 * var25 + var61 * var27 + var63 * var29;
                                 var33[var50 * 2] = var2 * 0.5F + (float)(var67 / var65) * var8;
                                 var33[var50 * 2 + 1] = var3 * 0.5F - (float)(var69 / var65) * var8;
                              }

                              if (var49) {
                                 float var71 = Math.abs(var33[7] - var33[1]) + 1.0F;
                                 float var72 = Math.max(0.5F, var71 * 0.022F);
                                 float var73;
                                 float var74;
                                 int var75;
                                 float var76;
                                 if (var41 == 0) {
                                    var73 = var72 * 2.5F;
                                    var74 = var72 * 7.0F;
                                    var75 = -16777216;
                                    var76 = var46 * 0.3F;
                                 } else if (var41 < 6) {
                                    var73 = 0.0F;
                                    var74 = var72 * (6 - var41);
                                    int var56 = 122 + var41 * 18;
                                    var75 = 0xFF000000 | var56 << 16 | var56 << 8 | var56;
                                    var76 = var46;
                                 } else {
                                    var73 = 0.0F;
                                    var74 = 0.0F;
                                    var75 = -1;
                                    var76 = var46;
                                 }

                                 int var77 = col(var75, var76);
                                 var0.primReserve(6, 4);
                                 var0.primQuadUV(
                                    var33[0] + var73,
                                    var33[1] + var74,
                                    var33[2] + var73,
                                    var33[3] + var74,
                                    var33[4] + var73,
                                    var33[5] + var74,
                                    var33[6] + var73,
                                    var33[7] + var74,
                                    var47[4],
                                    var47[5],
                                    var47[6],
                                    var47[5],
                                    var47[6],
                                    var47[7],
                                    var47[4],
                                    var47[7],
                                    var77
                                 );
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static final class SkyLine {
      long start;
      long end;
      float yaw0;
      float elev0;
      float tilt;
      float hdeg;
      String[] words;
      long[] times;
      float[][] q;
      int[] qWord;
      float[] rowW;
      int[] qRow;
      float outAge = -1.0F;
   }

   private static final class Word {
      String s;
      float yaw;
      float pitch;
      float size;
      float age;
      float life;
      float far;
      boolean accent;
   }
}
