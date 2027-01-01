package com.vexor.access;

import com.google.gson.JsonObject;
import com.vexor.compat.Compat;
import java.util.Set;
import net.vexor.client.module.ClientModule;
import net.vexor.client.module.ModuleCategory;
import net.vexor.client.module.setting.BooleanSetting;
import net.vexor.client.module.setting.NumberSetting;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

/**
 * BOOST MODE: ein Tastendruck (F9) oder die Automatik holt so viele FPS wie moeglich. Teure Effekte pausieren, Minecraft rechnet
 * weniger. Alles kommt danach genau so zurueck. Die alten Werte stehen in vexor-setup.json, damit auch ein Absturz nichts verstellt.
 */
public final class BoostMode extends ClientModule {
   /** Diese Effekte kosten am meisten und aendern nichts am Spielen. */
   private static final Set<String> HEAVY = Set.of(
      "motion-blur", "color-grading", "atmosphere", "hand-aura", "particles", "hit-particles", "jump-circles", "custom-glint", "totem-spirit", "character-3d",
      "floating-relics", "chinese-hat", "pharaoh-headdress", "spotify-hud", "block-overlay", "weapon-inspect", "3d-hand", "hand-pose", "swing-animation", "fps-overview"
   );
   private static BoostMode module;
   private static volatile boolean active;

   private final BooleanSetting auto = this.addSetting("auto", new BooleanSetting("Automatic Boost", false));
   private final NumberSetting autoFps = this.addSetting("auto-fps", new NumberSetting("Start Below FPS", 60.0F, 20.0F, 240.0F).step(5.0F));
   private final BooleanSetting effects = this.addSetting("pause-effects", new BooleanSetting("Pause Effects", true));
   private final BooleanSetting shaders = this.addSetting("pause-shaders", new BooleanSetting("Pause Shaders", true));
   private final BooleanSetting shortView = this.addSetting("short-view", new BooleanSetting("Shorter View Distance", true));
   private final NumberSetting chunks = this.addSetting("view-chunks", new NumberSetting("View Distance", 6.0F, 2.0F, 16.0F).step(1.0F));
   private boolean autoOn;
   private int ticks;
   private int worldSeconds;
   private int low;
   private int high;
   private int boostedSeconds;
   private int calmSeconds = 9999;
   private int minimum = 60;
   private int snooze;
   private int before;
   private int reportIn = -1;

   public BoostMode() {
      super("boost-mode", "Boost Mode", "One key for maximum FPS. Pauses heavy effects and shaders and brings everything back when you turn it off.", ModuleCategory.CLIENT);
      this.autoFps.visibleWhen(this.auto::get);
      this.chunks.visibleWhen(this.shortView::get);
      this.setKeybind(298);
      this.effects.onChange(Access::changed);
      this.auto.onChange(() -> this.snooze = 0);
      module = this;
   }

   /** Beim Laden einer Config soll der Boost bleiben, wie er ist. */
   @Override
   public boolean inConfigs() {
      return false;
   }

   public static boolean active() {
      return active;
   }

   static boolean pauses(ClientModule other) {
      return active && module != null && module.effects.get() && HEAVY.contains(other.id());
   }

   /** Laeuft der Boost gerade von selbst, beendet ihn ein Druck auf die Taste. */
   @Override
   protected void onEnable() {
      if (this.autoOn) {
         this.requestDisable();
      }
   }

   @Override
   protected void onDisable() {
      // Von Hand beendet: die Automatik nicht sofort wieder anspringen lassen.
      this.autoOn = false;
      this.snooze = 120;
   }

   /** Der grosse Knopf im Menue. */
   public static void press() {
      if (module != null) {
         module.toggle();
      }
   }
   static void tick() {
      BoostMode m = module;
      Minecraft mc = Minecraft.getInstance();
      if (m == null || mc == null || mc.options == null || ++m.ticks < 40) {
         return;
      }

      if (m.ticks % 20 == 0) {
         m.second(mc);
      }

      boolean want = Access.allows(m) && (m.isEnabled() || m.autoOn);
      if (want != active || want != Setup.bool(Setup.get().turbo, "applied", false)) {
         m.change(mc, want);
      }
   }

   /** Vor dem Abschalten von FPS BOOST: erst die eigenen Aenderungen zuruecknehmen, sonst passen dessen gemerkte Werte nicht. */
   static void stop() {
      if (module != null && (active || Setup.bool(Setup.get().turbo, "applied", false))) {
         module.change(Minecraft.getInstance(), false);
      }
   }

   private void second(Minecraft mc) {
      this.snooze = Math.max(0, this.snooze - 1);
      this.calmSeconds++;
      if (mc.level == null) {
         this.worldSeconds = 0;
         this.low = 0;
         this.reportIn = -1;
         return;
      }

      int now = mc.getFps();
      if (this.reportIn > 0 && --this.reportIn == 0) {
         this.reportIn = -1;
         if (active && now > this.before) {
            Gate.toast(mc, "BOOST MODE", this.before + " -> " + now + " FPS");
         }
      }

      if (!this.auto.get() || !Access.allows(this)) {
         this.autoOn = false;
         this.low = 0;
         return;
      }

      // Im Menue oder im Hintergrund bremst Minecraft selbst, das zaehlt nicht.
      if (Compat.screen(mc) != null || !mc.isWindowActive()) {
         this.low = 0;
         return;
      }

      this.worldSeconds++;
      // Wer selbst auf z. B. 60 FPS begrenzt, ist mit 59 nicht zu langsam.
      int limit = Math.round(this.autoFps.get());
      if (!this.autoOn && mc.options.framerateLimit().get() < 260) {
         limit = Math.min(limit, Math.round(mc.options.framerateLimit().get() * 0.8F));
      }

      if (!this.autoOn) {
         this.low = now < limit ? this.low + 1 : 0;
         if (!this.isEnabled() && this.worldSeconds > 10 && this.snooze == 0 && this.low >= 3) {
            // Kaum aus und schon wieder zu langsam? Dann beim naechsten Mal laenger anlassen, damit es nicht hin und her springt.
            this.minimum = this.calmSeconds < 60 ? Math.min(1800, this.minimum * 3) : 60;
            this.autoOn = true;
            this.boostedSeconds = 0;
            this.high = 0;
         }
      } else {
         this.boostedSeconds++;
         this.high = now >= limit * 1.5F ? this.high + 1 : 0;
         if (this.boostedSeconds >= this.minimum && this.high >= 20) {
            this.autoOn = false;
            this.low = 0;
            this.calmSeconds = 0;
         }
      }
   }

   private void change(Minecraft mc, boolean on) {
      active = on;
      Setup s = Setup.get();
      Options o = mc.options;
      boolean applied = Setup.bool(s.turbo, "applied", false);
      if (on && !applied) {
         this.before = mc.getFps();
         JsonObject saved = new JsonObject();
         saved.addProperty("applied", true);
         Boost.change(saved, "vsync", o.enableVsync(), false);
         Boost.change(saved, "limit", o.framerateLimit(), Boost.unlimited(o.framerateLimit()));
         Boost.change(saved, "shadows", o.entityShadows(), false);
         Boost.change(saved, "transparency", o.improvedTransparency(), false);
         Boost.change(saved, "clouds", o.cloudStatus(), CloudStatus.OFF);
         Boost.change(saved, "particles", o.particles(), ParticleStatus.MINIMAL);
         Boost.change(saved, "leaves", o.cutoutLeaves(), false);
         Boost.change(saved, "weather", o.weatherRadius(), Math.min(o.weatherRadius().get(), 5));
         Boost.change(saved, "vignette", o.vignette(), false);
         Boost.change(saved, "entities", o.entityDistanceScaling(), Math.min(o.entityDistanceScaling().get(), 1.0));
         if (this.shortView.get()) {
            int view = Math.round(this.chunks.get());
            Boost.change(saved, "distance", o.renderDistance(), Math.min(o.renderDistance().get(), view));
            Boost.change(saved, "simulation", o.simulationDistance(), Math.min(o.simulationDistance().get(), Math.max(5, view)));
         }

         if (this.shaders.get() && Shaders.on()) {
            saved.addProperty("shaders", true);
         }

         s.turbo = saved;
         s.save();
         o.save();
         if (Setup.bool(saved, "shaders", false)) {
            Shaders.set(false);
         }

         if (mc.level != null) {
            this.reportIn = 8;
            Gate.toast(mc, "BOOST MODE ON", this.isEnabled() ? "Maximum FPS until you turn it off" : "Started by itself, your FPS were low");
         }
      } else if (!on && applied) {
         JsonObject saved = s.turbo;
         Boost.back(saved, "vsync", o.enableVsync(), Boolean::valueOf);
         Boost.back(saved, "limit", o.framerateLimit(), Integer::valueOf);
         Boost.back(saved, "shadows", o.entityShadows(), Boolean::valueOf);
         Boost.back(saved, "transparency", o.improvedTransparency(), Boolean::valueOf);
         Boost.back(saved, "clouds", o.cloudStatus(), CloudStatus::valueOf);
         Boost.back(saved, "particles", o.particles(), ParticleStatus::valueOf);
         Boost.back(saved, "leaves", o.cutoutLeaves(), Boolean::valueOf);
         Boost.back(saved, "weather", o.weatherRadius(), Integer::valueOf);
         Boost.back(saved, "vignette", o.vignette(), Boolean::valueOf);
         Boost.back(saved, "entities", o.entityDistanceScaling(), Double::valueOf);
         Boost.back(saved, "distance", o.renderDistance(), Integer::valueOf);
         Boost.back(saved, "simulation", o.simulationDistance(), Integer::valueOf);
         s.turbo = new JsonObject();
         s.save();
         o.save();
         if (Setup.bool(saved, "shaders", false)) {
            Shaders.set(true);
         }

         this.reportIn = -1;
         if (mc.level != null) {
            Gate.toast(mc, "BOOST MODE OFF", "Your effects and settings are back");
         }
      }

      Access.LOG.info("[Vexor] Boost Mode {}", on ? this.isEnabled() ? "an" : "an (Automatik)" : "aus");
      Access.changed();
   }

   /** Iris ist nicht immer da, deshalb ueber Namen. */
   private static final class Shaders {
      private static Object config() throws ReflectiveOperationException {
         if (!FabricLoader.getInstance().isModLoaded("iris")) {
            return null;
         }

         Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
         return api.getMethod("getConfig").invoke(api.getMethod("getInstance").invoke(null));
      }

      static boolean on() {
         try {
            Object config = config();
            return config != null && (Boolean)Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("areShadersEnabled").invoke(config);
         } catch (ReflectiveOperationException | RuntimeException | LinkageError other) {
            return false;
         }
      }

      static void set(boolean on) {
         try {
            Object config = config();
            if (config != null) {
               Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(config, on);
            }
         } catch (ReflectiveOperationException | RuntimeException | LinkageError other) {
            Access.LOG.warn("[Vexor] Shader nicht umgeschaltet: {}", other.toString());
         }
      }
   }
}