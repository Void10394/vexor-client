package net.vexor.client.module;

import com.vexor.compat.Diag;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.vexor.client.module.impl.client.HotkeysModule;
import net.vexor.client.module.impl.client.HudModule;
import net.vexor.client.module.impl.client.PerformanceModule;
import net.vexor.client.module.impl.client.SpotifyHudModule;
import net.vexor.client.module.impl.misc.AutoReconnectModule;
import net.vexor.client.module.impl.misc.ChatMacroModule;
import net.vexor.client.module.impl.misc.CoordSnapperModule;
import net.vexor.client.module.impl.misc.DiscordPresenceModule;
import net.vexor.client.module.impl.misc.NameProtectModule;
import net.vexor.client.module.impl.misc.SkinChangeModule;
import net.vexor.client.module.impl.misc.SlowSwingModule;
import net.vexor.client.module.impl.misc.WeatherNotifierModule;
import net.vexor.client.module.impl.render.AtmosphereModule;
import net.vexor.client.module.impl.render.BlockOverlayModule;
import net.vexor.client.module.impl.render.CleanFullscreenModule;
import net.vexor.client.module.impl.render.ColorGradingModule;
import net.vexor.client.module.impl.render.CustomCrosshairModule;
import net.vexor.client.module.impl.render.CustomFovModule;
import net.vexor.client.module.impl.render.CustomGlintModule;
import net.vexor.client.module.impl.render.FloatingRelicsModule;
import net.vexor.client.module.impl.render.FullbrightModule;
import net.vexor.client.module.impl.render.HandAuraModule;
import net.vexor.client.module.impl.render.HandModelModule;
import net.vexor.client.module.impl.render.HandsModule;
import net.vexor.client.module.impl.render.HitParticlesModule;
import net.vexor.client.module.impl.render.JumpCirclesModule;
import net.vexor.client.module.impl.render.LowHealthWarningModule;
import net.vexor.client.module.impl.render.MotionBlurModule;
import net.vexor.client.module.impl.render.NoRenderModule;
import net.vexor.client.module.impl.render.PharaohHeaddressModule;
import net.vexor.client.module.impl.render.RelicParticlesModule;
import net.vexor.client.module.impl.render.SwingAnimationModule;
import net.vexor.client.module.impl.render.TimeChangerModule;
import net.vexor.client.module.impl.render.TotemSpiritModule;
import net.vexor.client.module.impl.render.WaypointsModule;
import net.vexor.client.module.impl.render.WeaponInspectModule;
import net.vexor.client.module.impl.render.ZoomModule;
import net.vexor.client.module.impl.render.character.CharacterModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/** Alle eingebauten Funktionen: nur Anzeige, Aussehen und Bedienung. Nichts hier greift, zielt, laeuft oder spielt fuer jemanden. */
@Environment(EnvType.CLIENT)
public final class BuiltinModuleProvider implements ModuleProvider {
   private static final List<Supplier<ClientModule>> MODULES = List.of(
      HudModule::new,
      SpotifyHudModule::new,
      HotkeysModule::new,
      PerformanceModule::new,
      DiscordPresenceModule::new,
      AutoReconnectModule::new,
      CoordSnapperModule::new,
      ChatMacroModule::new,
      NameProtectModule::new,
      WeatherNotifierModule::new,
      SlowSwingModule::new,
      SkinChangeModule::new,
      SwingAnimationModule::new,
      WeaponInspectModule::new,
      HandModelModule::new,
      HandsModule::new,
      HandAuraModule::new,
      FullbrightModule::new,
      WaypointsModule::new,
      BlockOverlayModule::new,
      NoRenderModule::new,
      CustomFovModule::new,
      ZoomModule::new,
      CustomCrosshairModule::new,
      CustomGlintModule::new,
      HitParticlesModule::new,
      TotemSpiritModule::new,
      RelicParticlesModule::new,
      MotionBlurModule::new,
      AtmosphereModule::new,
      ColorGradingModule::new,
      JumpCirclesModule::new,
      PharaohHeaddressModule::new,
      CharacterModule::new,
      FloatingRelicsModule::new,
      TimeChangerModule::new,
      LowHealthWarningModule::new,
      CleanFullscreenModule::new
   );

   @Override
   public String id() {
      return "builtin";
   }

   @Override
   public List<ClientModule> createModules() {
      List<ClientModule> modules = new ArrayList<>();
      for (Supplier<ClientModule> maker : MODULES) {
         try {
            modules.add(maker.get());
         } catch (Throwable broken) {
            Diag.report(broken, "BuiltinModuleProvider");
         }
      }

      return modules;
   }
}
