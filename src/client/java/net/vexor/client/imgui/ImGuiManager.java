package net.vexor.client.imgui;

import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.mojang.renderpearl.backend.opengl.GlStateManager;
import com.vexor.compat.Backend;
import com.vexor.compat.Cols;
import com.vexor.compat.Compat;
import com.vexor.compat.Dbg;
import com.vexor.compat.Ig;
import com.vexor.fpsoverview.FrameClock;
import com.vexor.vk.VkLines;
import com.vexor.vk.WorldLabels;
import imgui.ImFont;
import imgui.ImFontConfig;
import imgui.ImFontGlyphRangesBuilder;
import imgui.ImGui;
import imgui.ImGuiIO;
import imgui.gl3.VexorGl3;
import imgui.glfw.ImGuiImplGlfw;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.function.BooleanSupplier;
import net.vexor.client.config.HudTheme;
import net.vexor.client.config.ThemeStore;
import net.vexor.client.gui.GuiPalette;
import net.vexor.client.gui.HudEditorScreen;
import net.vexor.client.gui.ThemeImages;
import net.vexor.client.gui.VexSpotify;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWKeyCallback;
import org.lwjgl.glfw.GLFWMonitorCallback;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

@Environment(EnvType.CLIENT)
public final class ImGuiManager {
   private static final ImGuiManager INSTANCE = new ImGuiManager();
   private static final String MODULE_FONT_RESOURCE = "/assets/vexor/fonts/geist-medium.ttf";
   private static final String MENU_FONT_RESOURCE = "/assets/vexor/fonts/rajdhani-bold.ttf";
   public static final float MENU_FONT_SIZE = 24.0F;
   public static final float MENU_TAG_FONT_SIZE = 15.0F;
   public static final float MENU_BODY_FONT_SIZE = 18.0F;
   public static final float MENU_NAME_FONT_SIZE = 20.0F;
   public static final float MENU_ITEM_FONT_SIZE = 32.0F;
   public static final float HUD_VALUE_FONT_SIZE = 18.0F;
   public static final float HUD_TEXT_FONT_SIZE = 17.0F;
   public static final float HUD_LABEL_FONT_SIZE = 14.0F;
   private static final String EXTENDED_LATIN_GLYPHS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789ÇĞİÖŞÜçğıöşüÂâÊêÎîÔôÛûÀÁÄÈÉËÌÍÏÒÓÖÙÚÜÝàáäèéëìíïòóöùúüýÿ−∞";
   private static final float REFERENCE_HEIGHT = 1080.0F;
   /** Anzahl und Gesamtdauer der Neuaufbauten, nur zum Messen. */
   public static int builds;
   public static long buildNanos;
   private final ImGuiImplGlfw glfw = new ImGuiImplGlfw() {
      public void keyCallback(long window, int keycode, int scancode, int action, int mods) {
         if (!VexorInput.intercept(this, "keyCallback", new Object[]{window, keycode, scancode, action, mods})) {
            boolean tracked = keycode >= 0 && keycode < ImGuiManager.this.imguiKeysDown.length;
            boolean feed = action == 0 ? tracked && ImGuiManager.this.imguiKeysDown[keycode] : ImGuiManager.this.feedsKeyPress(keycode, mods);
            if (!feed) {
               if (ImGuiManager.this.minecraftKeys != null) {
                  ImGuiManager.this.minecraftKeys.invoke(window, keycode, scancode, action, mods);
               }
            } else {
               if (tracked) {
                  ImGuiManager.this.imguiKeysDown[keycode] = action != 0;
               }

               super.keyCallback(window, keycode, scancode, action, mods);
            }
         }
      }

      public void monitorCallback(long monitor, int event) {
         if (!VexorInput.intercept(this, "monitorCallback", new Object[]{monitor, event})) {
            super.monitorCallback(monitor, event);
            if (ImGuiManager.this.minecraftMonitors != null) {
               ImGuiManager.this.minecraftMonitors.invoke(monitor, event);
            }
         }
      }

      public void cursorPosCallback(long window, double x, double y) {
         if (!VexorInput.intercept(this, "cursorPosCallback", new Object[]{window, x, y})) {
            super.cursorPosCallback(window, x, y);
            ImGuiManager.feedScaledCursor(x, y);
         }
      }

      protected void updateMouseData() {
         super.updateMouseData();
         long handle = Minecraft.getInstance().getWindow().handle();
         if (GLFW.glfwGetWindowAttrib(handle, 131073) != 0) {
            double[] cx = new double[1];
            double[] cy = new double[1];
            GLFW.glfwGetCursorPos(handle, cx, cy);
            ImGuiManager.feedScaledCursor(cx[0], cy[0]);
         }
      }

      public void mouseButtonCallback(long var1, int var3, int var4, int var5) {
         Dbg.cb(var3, var4);
         if (!VexorInput.intercept(this, "mouseButtonCallback", new Object[]{var1, var3, var4, var5})) {
            super.mouseButtonCallback(var1, var3, var4, var5);
         }
      }

      public void scrollCallback(long var1, double var3, double var5) {
         if (!VexorInput.intercept(this, "scrollCallback", new Object[]{var1, var3, var5})) {
            super.scrollCallback(var1, var3, var5);
         }
      }

      public void windowFocusCallback(long var1, boolean var3) {
         if (!VexorInput.intercept(this, "windowFocusCallback", new Object[]{var1, var3})) {
            super.windowFocusCallback(var1, var3);
         }
      }

      public void cursorEnterCallback(long var1, boolean var3) {
         if (!VexorInput.intercept(this, "cursorEnterCallback", new Object[]{var1, var3})) {
            super.cursorEnterCallback(var1, var3);
         }
      }

      public void charCallback(long var1, int var3) {
         if (!VexorInput.intercept(this, "charCallback", new Object[]{var1, var3})) {
            super.charCallback(var1, var3);
         }
      }
   };
   private final VexorGl3 gl3 = new VexorGl3();
   private final boolean[] imguiKeysDown = new boolean[349];
   private GLFWKeyCallback minecraftKeys;
   private GLFWMonitorCallback minecraftMonitors;
   private boolean initialized;
   private boolean idleSkipped;
   private boolean textInput;
   private Runnable activeRenderer;
   private Runnable hudRenderer;
   private BooleanSupplier hudHasWork = () -> true;
   private Runnable toastRenderer;
   private BooleanSupplier toastHasWork = () -> false;
   private Runnable overlayRenderer;
   private Runnable streamRenderer;
   private BooleanSupplier streamHasWork = () -> false;
   private BooleanSupplier overlayHasWork = () -> false;
   private Runnable alertRenderer;
   private BooleanSupplier alertHasWork = () -> false;
   private float uiScale = 1.0F;
   private float userScale = 1.0F;
   private UiFont uiFont = UiFont.GEIST;
   private UiFont hudFont = UiFont.GEIST;
   private long nextBuild;
   private long buildInterval;
   private long rateReadAt;
   private long frameAt;
   private double frameNanos = 1.0E7;
   private int framesSinceBuild;
   private Object builtLevel;
   private Object builtScreen;
   private Object builtLoading;
   private Object builtRenderer;
   private int builtWidth;
   private int builtHeight;
   private int frameCount;
   private float frameDelta;
   private ImFont categoryFont;
   private ImFont moduleFont;
   private ImFont titleFont;
   private ImFont smallFont;
   private ImFont hudValueFont;
   private ImFont hudTextFont;
   private ImFont hudLabelFont;
   private ImFont menuFont;
   private ImFont menuTagFont;
   private ImFont menuBodyFont;
   private ImFont menuNameFont;
   private ImFont menuItemFont;
   private short[] glyphRanges;

   private static void feedScaledCursor(double x, double y) {
      float sx = pixelsPerPointX();
      float sy = pixelsPerPointY();
      if (sx != 1.0F || sy != 1.0F) {
         ImGui.getIO().addMousePosEvent((float)(x * sx), (float)(y * sy));
      }
   }

   private static float pixelsPerPointX() {
      Window window = Minecraft.getInstance().getWindow();
      return window.getScreenWidth() > 0 ? (float)window.getWidth() / window.getScreenWidth() : 1.0F;
   }

   private static float pixelsPerPointY() {
      Window window = Minecraft.getInstance().getWindow();
      return window.getScreenHeight() > 0 ? (float)window.getHeight() / window.getScreenHeight() : 1.0F;
   }

   private ImGuiManager() {
   }

   public static ImGuiManager getInstance() {
      return INSTANCE;
   }

   public ImFont categoryFont() {
      return this.categoryFont;
   }

   public ImFont moduleFont() {
      return this.moduleFont;
   }

   public ImFont titleFont() {
      return this.titleFont;
   }

   public ImFont smallFont() {
      return this.smallFont;
   }

   public ImFont hudValueFont() {
      return this.hudValueFont;
   }

   public ImFont hudTextFont() {
      return this.hudTextFont;
   }

   public ImFont hudLabelFont() {
      return this.hudLabelFont;
   }

   public ImFont menuFont() {
      return this.menuFont;
   }

   public ImFont menuTagFont() {
      return this.menuTagFont;
   }

   public ImFont menuBodyFont() {
      return this.menuBodyFont;
   }

   public ImFont menuNameFont() {
      return this.menuNameFont;
   }

   public ImFont menuItemFont() {
      return this.menuItemFont;
   }

   public float uiScale() {
      return this.uiScale;
   }

   public int frameCount() {
      return this.frameCount;
   }

   public float frameDelta() {
      return this.frameDelta;
   }

   public void activate(Runnable renderer) {
      this.activeRenderer = renderer;
   }

   public boolean typing() {
      return this.initialized && ImGui.getIO().getWantTextInput();
   }

   public void requestCursor(GuiGraphicsExtractor graphics) {
      if (this.initialized) {
         CursorType cursor = switch (ImGui.getMouseCursor()) {
            case 1 -> CursorTypes.IBEAM;
            case 2 -> CursorTypes.RESIZE_ALL;
            case 3 -> CursorTypes.RESIZE_NS;
            case 4 -> CursorTypes.RESIZE_EW;
            default -> null;
            case 7 -> CursorTypes.POINTING_HAND;
            case 8 -> CursorTypes.NOT_ALLOWED;
         };
         if (cursor != null) {
            graphics.requestCursor(cursor);
         }
      }
   }

   private boolean feedsKeyPress(int keycode, int mods) {
      return this.activeRenderer != null && (keycode != 258 || (mods & 2) == 0);
   }

   /** Minecraft 26.3 liefert Buchstaben nur, solange jemand die Texteingabe eingeschaltet hat. */
   private void textInput(boolean wanted) {
      if (wanted) {
         Minecraft.getInstance().textInputManager().startTextInput(this);
      } else if (this.textInput) {
         Minecraft.getInstance().textInputManager().stopTextInput(this);
      }

      this.textInput = wanted;
   }

   public void deactivate() {
      this.activeRenderer = null;
      this.textInput(false);
      if (this.initialized) {
         String ini = ImGui.getIO().getIniFilename();
         if (ini != null) {
            ImGui.saveIniSettingsToDisk(ini);
         }
      }
   }

   public void setHudRenderer(Runnable renderer, BooleanSupplier hasWork) {
      this.hudRenderer = renderer;
      this.hudHasWork = hasWork;
   }

   public void setToastRenderer(Runnable renderer, BooleanSupplier hasWork) {
      this.toastRenderer = renderer;
      this.toastHasWork = hasWork;
   }

   public void setStreamRenderer(Runnable renderer, BooleanSupplier hasWork) {
      this.streamRenderer = renderer;
      this.streamHasWork = hasWork;
   }

   public void setOverlayRenderer(Runnable renderer, BooleanSupplier hasWork) {
      this.overlayRenderer = renderer;
      this.overlayHasWork = hasWork;
   }

   public void setAlertRenderer(Runnable renderer, BooleanSupplier hasWork) {
      this.alertRenderer = renderer;
      this.alertHasWork = hasWork;
   }

   /**
    * Laeuft in jedem Bild. Neu aufgebaut wird die Oberflaeche nur in festem Takt, dazwischen zeichnet die Grafikkarte die
    * abgelegte Fassung. Bei hohen FPS spart das den groessten Teil der HUD-Kosten, am Bildschirm sieht man keinen Unterschied.
    */
   public void renderIfActive() {
      VexorInput.enterRender();
      long now = System.nanoTime();
      FrameClock.tick(now);
      if (!Backend.device()) {
         this.build();
         return;
      }

      long frame = now - this.frameAt;
      this.frameAt = now;
      if (frame > 0L && frame < 250000000L) {
         this.frameNanos += (frame - this.frameNanos) * 0.05;
      }

      this.framesSinceBuild++;
      if (this.due(now)) {
         this.framesSinceBuild = 0;
         this.build();
         builds++;
         buildNanos += System.nanoTime() - now;
      }

      if (this.initialized) {
         this.gl3.present(WorldLabels.build());
      }
   }

   private boolean due(long now) {
      Minecraft mc = Minecraft.getInstance();
      Window window = mc.getWindow();
      Object level = mc.level;
      Object screen = Compat.screen(mc);
      Object loading = Compat.getOverlay(mc);
      int width = window.getWidth();
      int height = window.getHeight();
      boolean changed = level != this.builtLevel
         || screen != this.builtScreen
         || loading != this.builtLoading
         || this.activeRenderer != this.builtRenderer
         || width != this.builtWidth
         || height != this.builtHeight;
      if (!changed && (now - this.nextBuild < 0L || this.activeRenderer == null && this.framesSinceBuild < this.framesPerBuild())) {
         return false;
      }

      if (changed || this.buildInterval == 0L || now - this.rateReadAt > 5000000000L) {
         this.rateReadAt = now;
         this.buildInterval = buildInterval(window, this.activeRenderer != null);
      }

      long next = this.nextBuild + this.buildInterval;
      this.nextBuild = !changed && next - now > 0L ? next : now + this.buildInterval;
      this.builtLevel = level;
      this.builtScreen = screen;
      this.builtLoading = loading;
      this.builtRenderer = this.activeRenderer;
      this.builtWidth = width;
      this.builtHeight = height;
      return true;
   }

   /**
    * Unter 160 FPS in jedem Bild, darueber hoechstens jedes vierte, aber nie seltener als 80-mal pro Sekunde. Gezaehlt
    * wird in ganzen Bildern, damit das HUD gleichmaessig weiterlaeuft.
    */
   private int framesPerBuild() {
      if (com.vexor.access.BoostMode.active()) {
         return Math.max(1, Math.min(40, (int)(1.0E9 / 30.0 / this.frameNanos)));
      }

      return Math.max(1, Math.min(4, (int)(1.0E9 / 80.0 / this.frameNanos)));
   }

   /** Einmal je Bildwechsel des Monitors (90 bis 240-mal pro Sekunde). Mit offenem Menue doppelt so oft, damit Ziehen fluessig bleibt. */
   private static long buildInterval(Window window, boolean menu) {
      float hertz = 60.0F;

      try {
         Monitor monitor = window.findBestMonitor();
         if (monitor != null) {
            hertz = monitor.currentMode().getRefreshRate();
         }
      } catch (RuntimeException | LinkageError unknown) {
         hertz = 60.0F;
      }

      double rate = Math.max(90.0, Math.min(240.0, hertz));
      return (long)(1.0E9 / (menu ? Math.max(144.0, rate * 1.5) : rate));
   }

   /** F1 blendet wie in Minecraft alles aus. Im Mod-Menue und im HUD-Editor bleibt das HUD sichtbar, dort wird es verschoben. */
   private boolean hudHidden() {
      Minecraft mc = Minecraft.getInstance();
      return this.activeRenderer == null && !(Compat.screen(mc) instanceof HudEditorScreen) && Compat.hideGui(mc.options);
   }

   private void build() {
      boolean showHud = this.hudRenderer != null && !this.hudHidden();
      boolean hud = showHud && this.hudHasWork.getAsBoolean();
      boolean toasts = this.toastRenderer != null && this.toastHasWork.getAsBoolean();
      boolean overlay = this.overlayRenderer != null && this.overlayHasWork.getAsBoolean();
      boolean alert = this.alertRenderer != null && this.alertHasWork.getAsBoolean();
      boolean stream = this.streamRenderer != null && this.streamHasWork.getAsBoolean();
      if (this.activeRenderer == null && !hud && !toasts && !overlay && !alert && !stream) {
         if (this.initialized) {
            ImGui.getIO().clearEventsQueue();
            VexorInput.clear();
            this.idleSkipped = true;
            this.gl3.forget();
         }
      } else {
         this.initIfNeeded();
         this.rebuildFontsIfNeeded();
         VexorInput.afterInit();
         if (this.idleSkipped) {
            ImGuiIO io = ImGui.getIO();
            io.clearInputKeys();
            io.clearInputMouse();
            Arrays.fill(this.imguiKeysDown, false);
            this.idleSkipped = false;
         }

         if (!Backend.device()) {
            Minecraft mc = Minecraft.getInstance();
            int w = mc.getWindow().getWidth();
            int h = mc.getWindow().getHeight();
            GL30.glBindFramebuffer(36160, 0);
            GL11.glViewport(0, 0, w, h);
            GlStateManager._viewport(0, 0, w, h);
         }

         this.glfw.newFrame();
         this.frameDelta = Math.min(ImGui.getIO().getDeltaTime(), 0.1F);
         ImGui.getIO().setDeltaTime(this.frameDelta);
         this.updateDisplayMetrics();
         this.gl3.newFrame();
         ThemeImages.get().beginFrame();
         VkLines.reset();
         Ig.reset();
         Dbg.frame(this);
         ImGui.newFrame();
         this.frameCount++;
         boolean ended = false;

         try {
            GuiPalette.refresh();
            if (this.streamRenderer != null) {
               Ig.run(this.streamRenderer);
            }

            if (showHud) {
               Ig.run(this.hudRenderer);
            }

            if (this.activeRenderer != null) {
               Ig.run(this.activeRenderer);
            }

            if (this.toastRenderer != null) {
               Ig.run(this.toastRenderer);
            }

            if (this.alertRenderer != null) {
               Ig.run(this.alertRenderer);
            }

            if (this.overlayRenderer != null) {
               Ig.run(this.overlayRenderer);
            }

            Ig.unwind();
            ImGui.render();
            ended = true;
            this.textInput(this.activeRenderer != null && (ImGui.getIO().getWantTextInput() || Cols.textFocus()));
            this.gl3.renderDrawData(ImGui.getDrawData());
         } finally {
            try {
               if (!ended) {
                  Ig.recoverAndEndFrame();
               }
            } finally {
               ThemeImages.get().endFrame();
            }
         }
      }
   }
   public void dispose() {
      VexorInput.shutdown();
      if (this.initialized) {
         WorldLabels.dispose();
         this.gl3.shutdown();
         this.glfw.shutdown();
         ImGui.destroyContext();
         this.categoryFont = null;
         this.moduleFont = null;
         this.titleFont = null;
         this.smallFont = null;
         this.hudValueFont = null;
         this.hudTextFont = null;
         this.hudLabelFont = null;
         this.menuFont = null;
         this.menuTagFont = null;
         this.menuBodyFont = null;
         this.menuNameFont = null;
         this.menuItemFont = null;
         this.initialized = false;
      }
   }

   private void initIfNeeded() {
      if (!this.initialized) {
         long windowHandle = Minecraft.getInstance().getWindow().handle();
         ImGui.createContext();
         ImGuiIO io = ImGui.getIO();
         io.setIniFilename(iniPath());
         io.addConfigFlags(1);
         io.addConfigFlags(32);
         ImGui.styleColorsDark();
         this.uiScale = this.computeScale(this.uiScale);
         this.uiFont = chosenUiFont();
         this.hudFont = chosenHudFont();
         this.loadFonts(io);
         this.minecraftKeys = GLFW.glfwSetKeyCallback(windowHandle, null);
         GLFW.glfwSetKeyCallback(windowHandle, this.minecraftKeys);
         this.minecraftMonitors = GLFW.glfwSetMonitorCallback(null);
         GLFW.glfwSetMonitorCallback(this.minecraftMonitors);
         this.glfw.init(windowHandle, true);
         this.gl3.init(null);
         this.initialized = true;
      }
   }

   private void rebuildFontsIfNeeded() {
      float scale = this.computeScale(this.uiScale);
      UiFont ui = chosenUiFont();
      UiFont hud = chosenHudFont();
      if (scale != this.uiScale || ui != this.uiFont || hud != this.hudFont) {
         this.uiScale = scale;
         this.uiFont = ui;
         this.hudFont = hud;
         ImGuiIO io = ImGui.getIO();
         io.getFonts().clear();
         this.loadFonts(io);
         this.gl3.destroyFontsTexture();
         this.gl3.createFontsTexture();
      }
   }

   private static UiFont chosenUiFont() {
      return UiFont.of(ThemeStore.get().font.get());
   }

   private static UiFont chosenHudFont() {
      return UiFont.of(HudTheme.get().font.get());
   }

   private float computeScale(float current) {
      int height = Minecraft.getInstance().getWindow().getHeight();
      if (height < 200) {
         return current;
      }

      if (!this.initialized || !ImGui.getIO().getMouseDown(0)) {
         this.userScale = ThemeStore.get().uiScale.get();
      }

      float raw = Math.max(0.6F, Math.min(3.5F, height / 1080.0F * this.userScale));
      return Math.round(raw * 20.0F) / 20.0F;
   }

   private static String iniPath() {
      try {
         Path dir = FabricLoader.getInstance().getConfigDir().resolve("vexor");
         Files.createDirectories(dir);
         return dir.resolve("gui.ini").toString();
      } catch (IOException | RuntimeException e) {
         // Nicht null: ImGui-Java stuerzt damit ab. Ein leerer Name heisst nur, dass nichts gespeichert wird.
         return "";
      }
   }

   private void updateDisplayMetrics() {
      Minecraft client = Minecraft.getInstance();
      int w = Math.max(1, client.getWindow().getWidth());
      int h = Math.max(1, client.getWindow().getHeight());
      ImGuiIO io = ImGui.getIO();
      io.setDisplaySize(w, h);
      io.setDisplayFramebufferScale(1.0F, 1.0F);
   }

   private void loadFonts(ImGuiIO io) {
      if (this.glyphRanges == null) {
         this.glyphRanges = buildGlyphRanges(io);
      }

      try {
         io.getFonts().setFreeTypeRenderer(true);
      } catch (Throwable t) {
      }

      if (!this.buildFonts(io, this.uiFont, this.hudFont)) {
         if (this.uiFont != UiFont.GEIST || this.hudFont != UiFont.GEIST) {
            io.getFonts().clear();
            if (this.buildFonts(io, UiFont.GEIST, UiFont.GEIST)) {
               return;
            }
         }

         throw new IllegalStateException("ImGui font atlas could not be built");
      }
   }

   private boolean buildFonts(ImGuiIO io, UiFont ui, UiFont hud) {
      float s = this.uiScale;
      this.moduleFont = this.loadFont(io, ui, false, 16.0F * s);
      this.categoryFont = this.loadFont(io, ui, true, 17.0F * s);
      this.titleFont = this.loadFont(io, ui, true, 24.0F * s);
      this.smallFont = this.loadFont(io, ui, false, 13.0F * s);
      this.hudValueFont = this.loadFont(io, hud, true, 18.0F * s);
      this.hudTextFont = this.loadFont(io, hud, true, 17.0F * s);
      this.hudLabelFont = this.loadFont(io, hud, false, 14.0F * s);
      this.menuFont = loadFont(io, "/assets/vexor/fonts/rajdhani-bold.ttf", 24.0F * s, this.glyphRanges);
      this.menuTagFont = loadFont(io, "/assets/vexor/fonts/rajdhani-bold.ttf", 15.0F * s, this.glyphRanges);
      this.menuBodyFont = loadFont(io, "/assets/vexor/fonts/geist-medium.ttf", 18.0F * s, this.glyphRanges);
      this.menuNameFont = loadFont(io, "/assets/vexor/fonts/rajdhani-bold.ttf", 20.0F * s, this.glyphRanges);
      this.menuItemFont = loadFont(io, "/assets/vexor/fonts/rajdhani-bold.ttf", 32.0F * s, this.glyphRanges);
      VexSpotify.loadBigFont(io, s);
      if (this.moduleFont == null && this.categoryFont == null) {
         io.getFonts().addFontDefault();
      } else if (this.moduleFont != null) {
         io.setFontDefault(this.moduleFont);
      }

      return io.getFonts().build();
   }

   private static short[] buildGlyphRanges(ImGuiIO io) {
      ImFontGlyphRangesBuilder builder = new ImFontGlyphRangesBuilder();
      builder.addRanges(io.getFonts().getGlyphRangesDefault());
      builder.addRanges(io.getFonts().getGlyphRangesVietnamese());
      builder.addText("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789ÇĞİÖŞÜçğıöşüÂâÊêÎîÔôÛûÀÁÄÈÉËÌÍÏÒÓÖÙÚÜÝàáäèéëìíïòóöùúüýÿ−∞");
      return builder.buildRanges();
   }

   private ImFont loadFont(ImGuiIO io, UiFont family, boolean bold, float sizePixels) {
      float size = family.size(sizePixels);
      float offsetY = family.offsetY(size);
      ImFont font = loadFont(io, family.resource(bold), size, this.glyphRanges, family.flags(), offsetY, false);
      if (font == null) {
         return family == UiFont.GEIST ? null : this.loadFont(io, UiFont.GEIST, bold, sizePixels);
      }

      if (family != UiFont.GEIST) {
         loadFont(io, UiFont.GEIST.resource(bold), family.fallbackSize(size), this.glyphRanges, UiFont.GEIST.flags(), offsetY, true);
      }

      return font;
   }

   private static ImFont loadFont(ImGuiIO io, String resourcePath, float sizePixels, short[] ranges) {
      return loadFont(io, resourcePath, sizePixels, ranges, 8, 0.0F, false);
   }

   private static ImFont loadFont(ImGuiIO io, String resourcePath, float sizePixels, short[] ranges, int flags, float offsetY, boolean merge) {
      try (InputStream in = ImGuiManager.class.getResourceAsStream(resourcePath)) {
         if (in == null) {
            return null;
         }

         byte[] data = in.readAllBytes();
         ImFontConfig config = new ImFontConfig();

         try {
            config.setOversampleH(3);
            config.setOversampleV(1);
            config.setPixelSnapH(true);
            config.setFontBuilderFlags(flags);
            config.setGlyphOffset(0.0F, offsetY);
            config.setMergeMode(merge);
            return io.getFonts().addFontFromMemoryTTF(data, Math.round(sizePixels), config, ranges);
         } finally {
            config.destroy();
         }
      } catch (IOException | RuntimeException e) {
         return null;
      }
   }
}
