package net.vexor.client.module.impl.client;

import imgui.ImDrawList;
import imgui.ImFont;
import java.util.List;
import java.util.Locale;
import net.vexor.client.event.impl.Render3DEvent;
import net.vexor.client.event.impl.TickEvent;
import net.vexor.client.gui.VexorWidgets;
import net.vexor.client.imgui.ImGuiManager;
import net.vexor.client.module.ClientModule;
import net.vexor.client.module.HudOverlayProvider;
import net.vexor.client.module.ModuleCategory;
import net.vexor.client.module.ModuleRegistry;
import net.vexor.client.module.setting.BooleanSetting;
import net.vexor.client.module.setting.NumberSetting;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public final class PerformanceModule extends ClientModule implements HudOverlayProvider {
   private static volatile boolean optimizing;
   /** true, solange viele Spieler in der Naehe sind (Crowd Mode aktiv). Wird pro Tick einmal berechnet. */
   private static volatile boolean crowded;
   /** Quadrat der Detail-Distanz in Bloecken; dahinter werden Spieler-Layer im Crowd Mode uebersprungen. */
   private static volatile double crowdDetailSq = 32.0 * 32.0;
   private static volatile int nearbyPlayers;

   private final BooleanSetting totemFix = this.addSetting("totem-refresh", new BooleanSetting("Totem Refresh (costs FPS)", false));
   private final BooleanSetting optimize = this.addSetting("optimize-client", new BooleanSetting("Optimize Client", true));
   private final BooleanSetting showStats = this.addSetting("show-stats", new BooleanSetting("Show Stats", true));
   private final BooleanSetting frustumCulling = this.addSetting("frustum-culling", new BooleanSetting("Frustum Culling", true));
   private final BooleanSetting crowdMode = this.addSetting("crowd-mode", new BooleanSetting("Crowd Mode", true));
   private final NumberSetting crowdPlayers = this.addSetting("crowd-players", new NumberSetting("Crowd Players", 12.0F, 4.0F, 60.0F).step(1.0F));
   private final NumberSetting crowdDistance = this.addSetting(
      "crowd-detail-distance", new NumberSetting("Detail Distance", 32.0F, 8.0F, 96.0F).step(4.0F)
   );
   private final BooleanSetting autoGraphics = this.addSetting("auto-graphics", new BooleanSetting("Auto Graphics", true));
   private final NumberSetting autoFps = this.addSetting("auto-graphics-fps", new NumberSetting("Auto FPS Limit", 45.0F, 20.0F, 120.0F).step(5.0F));
   private final BooleanSetting memoryWarning = this.addSetting("memory-warning", new BooleanSetting("Memory Warning", true));
   /** Partikel-Einstellung vor der automatischen Senkung (null = nicht gesenkt). Nur im Speicher, nie gespeichert. */
   private ParticleStatus savedParticles;
   private int lowSeconds;
   private int okSeconds;
   private int autoTick;
   private long nextMemoryWarning;
   private long smoothedNanos;
   private long nextStatsUpdate;
   private String statsText = "";
   private int crowdTick;

   public PerformanceModule() {
      super(
         "performance",
         "Performance",
         "Reduces background work and image memory while keeping effects and features. Crowd Mode: with many players nearby, far players skip armor/cape/held-item layers so FPS stays stable. Disable to compare FPS.",
         ModuleCategory.CLIENT
      );
      this.optimize.onChange(this::updateOptimizationState);
      this.crowdPlayers.visibleWhen(this.crowdMode::get);
      this.crowdDistance.visibleWhen(this.crowdMode::get);
   }

   public static boolean optimizationsEnabled() {
      return optimizing;
   }

   /** Boost-Modus: FPS-Overlays aus, damit die Bildrate steigt. Nur Laufzeit, nichts wird gespeichert. */
   public static boolean boostActive() {
      return com.vexor.access.BoostMode.active();
   }

   /** Rebuilds the GUI item atlas once a second while a totem is carried. Off by default because it costs FPS. */
   public boolean totemRefresh() {
      return this.isEnabled() && this.totemFix.get();
   }

   @Override
   protected void onEnable() {
      this.updateOptimizationState();
      this.nextStatsUpdate = 0L;
      this.crowdTick = 0;
      this.autoTick = 0;
      this.on(TickEvent.TYPE, event -> this.onCrowdTick());
      this.on(TickEvent.TYPE, event -> this.onAutoTick());
   }

   @Override
   protected void onDisable() {
      optimizing = false;
      crowded = false;
      nearbyPlayers = 0;
      this.restoreParticles();
   }

   /** Jede Sekunde: FPS-Einbruch, Vielspieler und Speicher pruefen. */
   private void onAutoTick() {
      if (++this.autoTick < 20) {
         return;
      }
      this.autoTick = 0;
      Minecraft mc = Minecraft.getInstance();
      if (mc.options == null || mc.player == null) {
         return;
      }
      if (this.memoryWarning.get()) {
         this.checkMemory(mc);
      }
      if (boostActive()) {
         return; // der Boost Mode hat die Partikel schon ganz unten
      }
      if (!this.autoGraphics.get()) {
         this.restoreParticles();
         this.lowSeconds = 0;
         this.okSeconds = 0;
         return;
      }
      // Partikel senken, wenn die FPS 3 Sekunden lang unter dem Limit liegen oder viele Spieler da sind
      boolean low = mc.getFps() < Math.round(this.autoFps.get());
      this.lowSeconds = low ? this.lowSeconds + 1 : 0;
      this.okSeconds = low ? 0 : this.okSeconds + 1;
      if (!crowded && this.lowSeconds < 3) {
         if (this.okSeconds >= 10) {
            this.restoreParticles();
         }
         return;
      }
      this.reduceParticles(mc);
   }

   /** Senkt die Partikel nur, wenn sie auf "Alle" stehen. Der Originalwert wird gemerkt und spaeter zurueckgesetzt. */
   private void reduceParticles(Minecraft mc) {
      if (this.savedParticles != null) {
         return;
      }
      ParticleStatus current = mc.options.particles().get();
      if (current == ParticleStatus.ALL) {
         this.savedParticles = current;
         mc.options.particles().set(ParticleStatus.DECREASED);
      }
   }

   private void restoreParticles() {
      if (this.savedParticles == null) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc.options != null) {
         mc.options.particles().set(this.savedParticles);
      }
      this.savedParticles = null;
   }

   /** Warnt, wenn der Speicher zu 90 % voll ist (alle 5 Minuten hoechstens einmal). */
   private void checkMemory(Minecraft mc) {
      Runtime rt = Runtime.getRuntime();
      long max = rt.maxMemory();
      if (max <= 0L) {
         return;
      }
      long used = rt.totalMemory() - rt.freeMemory();
      long now = System.currentTimeMillis();
      if (used * 100L / max >= 90L && now >= this.nextMemoryWarning) {
         this.nextMemoryWarning = now + 300_000L;
         try {
            SystemToast.addOrUpdate(mc.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
               Component.literal("Speicher fast voll"), Component.literal("Speichere lieber – bald kann Minecraft abstürzen."));
         } catch (Throwable ignored) {
            // Anzeige ist optional
         }
      }
   }

   private void updateOptimizationState() {
      optimizing = this.isEnabled() && this.optimize.get();
      this.nextStatsUpdate = 0L;
   }

   /** Zaehlt alle 10 Ticks die Spieler im Umkreis von 64 Bloecken. Billig: nur die Spielerliste, keine Entity-Suche. */
   private void onCrowdTick() {
      if (++this.crowdTick < 10) {
         return;
      }
      this.crowdTick = 0;
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      if (!optimizing || !this.crowdMode.get() || level == null || mc.player == null) {
         crowded = false;
         nearbyPlayers = 0;
         return;
      }
      Vec3 eye = mc.player.position();
      int count = 0;
      List<? extends Player> players = level.players();
      for (int i = 0; i < players.size(); i++) {
         Player p = players.get(i);
         if (p != mc.player && p.distanceToSqr(eye) <= 4096.0) {
            count++;
         }
      }
      nearbyPlayers = count;
      double d = boostActive() ? Math.min(16.0, this.crowdDistance.get()) : this.crowdDistance.get();
      crowdDetailSq = d * d;
      // Hysterese: erst bei Schwelle an, erst bei 75 % wieder aus -> kein Flackern an der Grenze
      int threshold = boostActive() ? Math.min(4, Math.round(this.crowdPlayers.get())) : Math.round(this.crowdPlayers.get());
      if (crowded) {
         crowded = count >= Math.max(1, (int)(threshold * 0.75F));
      } else {
         crowded = count >= threshold;
      }
   }

   /** Fuer MixinCrowdAvatarRenderer: sollen bei diesem Spieler die Zusatz-Layer entfallen? */
   public static boolean skipPlayerLayers(double distanceToCameraSq) {
      return crowded && distanceToCameraSq > crowdDetailSq;
   }

   /** Sind gerade so viele Spieler da, dass auch Zusatzanzeigen sparen sollen (Schilder weiter hinten ohne Symbole)? */
   public static boolean crowd() {
      return crowded;
   }

   /** Vom FPS BOOST: Crowd Mode an; auf schwachen Notebooks schon ab weniger Spielern und kuerzerer Entfernung. */
   public void enableCrowdMode(boolean weak) {
      this.crowdMode.set(true);
      this.crowdPlayers.set(weak ? 8.0F : 12.0F);
      this.crowdDistance.set(weak ? 16.0F : 32.0F);
   }

   public static boolean frustumCulling() {
      PerformanceModule module = ModuleRegistry.get(PerformanceModule.class);
      return module == null || module.frustumCulling.get();
   }

   @Override
   public boolean isHudOverlayEnabled() {
      return this.isEnabled() && this.showStats.get() && !boostActive();
   }

   @Override
   public void renderHudOverlay(ImDrawList dl, float screenW, float screenH) {
      this.smoothedNanos = this.smoothedNanos + (Render3DEvent.lastDurationNanos() - this.smoothedNanos) / 8L;
      long now = System.nanoTime();
      if (now >= this.nextStatsUpdate) {
         String crowd = crowded ? String.format(Locale.ROOT, "  ·  crowd %d", nearbyPlayers) : "";
         this.statsText = String.format(
            Locale.ROOT,
            "%s  ·  %d FPS  ·  3D CPU %.2f ms%s",
            optimizationsEnabled() ? "Optimized" : "Standard",
            Minecraft.getInstance().getFps(),
            this.smoothedNanos / 1000000.0,
            crowd
         );
         this.nextStatsUpdate = now + 250000000L;
      }

      String text = this.statsText;
      ImFont font = ImGuiManager.getInstance().hudLabelFont();
      float x = screenW - VexorWidgets.textWidth(font, text) - 8.0F;
      float y = screenH - VexorWidgets.lineHeight(font) - 6.0F;
      VexorWidgets.text(dl, font, x + 1.0F, y + 1.0F, -1610612736, text);
      VexorWidgets.text(dl, font, x, y, -3618616, text);
   }
}
