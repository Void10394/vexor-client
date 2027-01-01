package net.vexor.client.addon;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.vexor.client.config.ModuleConfigStore;
import net.vexor.client.module.ClientModule;
import net.vexor.client.module.ModuleRegistry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
public final class AddonManager {
   private static final Logger LOGGER = LoggerFactory.getLogger("Vexor");
   public static final String ENTRYPOINT = "vexor";
   private static final String CLIENT_PACKAGE = "net.vexor.client";
   private static List<VexorAddon> addons;
   private static boolean configLoaded;

   private AddonManager() {
   }

   public static List<VexorAddon> addons() {
      List<VexorAddon> loaded = addons;
      return loaded != null ? loaded : List.of();
   }

   public static void init() {
      if (addons == null) {
         List<VexorAddon> loaded = create();
         loaded.removeIf(addonx -> !run(addonx, "register its categories", VexorAddon::onRegisterCategories));
         loaded.removeIf(addonx -> {
            if (run(addonx, "initialise", VexorAddon::onInitialize)) {
               return false;
            }

            removeModules(addonx);
            return true;
         });

         for (VexorAddon addon : loaded) {
            String var10001 = "[Vexor] Loaded addon {} v{} by {}";
            Object[] var10002 = new Object[]{addon.name(), addon.version(), addon.authors().isEmpty() ? "unknown" : String.join(", ", addon.authors())};
         }

         addons = List.copyOf(loaded);
      }
   }

   public static void configLoaded() {
      if (addons != null && !configLoaded) {
         configLoaded = true;
         List<VexorAddon> loaded = new ArrayList<>(addons);
         loaded.removeIf(addon -> {
            if (run(addon, "start", VexorAddon::onConfigLoaded)) {
               return false;
            }

            removeModules(addon);
            return true;
         });
         addons = List.copyOf(loaded);
      }
   }

   private static List<VexorAddon> create() {
      List<VexorAddon> created = new ArrayList<>();

      List<EntrypointContainer<VexorAddon>> containers;
      try {
         containers = FabricLoader.getInstance().getEntrypointContainers("vexor", VexorAddon.class);
      } catch (RuntimeException | LinkageError e) {
         String var10001 = "[Vexor] Could not list addons; starting without them";
         return created;
      }

      for (EntrypointContainer<VexorAddon> container : containers) {
         ModMetadata metadata = container.getProvider().getMetadata();

         VexorAddon addon;
         String pkg;
         try {
            addon = (VexorAddon)container.getEntrypoint();
            pkg = addon.getPackage();
         } catch (RuntimeException | LinkageError e) {
            String var10 = "[Vexor] Addon {} ({}) could not be created and is skipped";
            Object[] var10002 = new Object[]{metadata.getName(), metadata.getId(), e};
            continue;
         }

         addon.bind(metadata);
         String problem = packageProblem(addon, pkg, created);
         if (problem != null) {
            String var11 = "[Vexor] Addon {} is skipped: {}";
            addon.name();
         } else {
            addon.packageName = pkg;
            created.add(addon);
         }
      }

      return created;
   }

   private static String packageProblem(VexorAddon addon, String pkg, List<VexorAddon> created) {
      if (pkg != null && addon.getClass().getName().startsWith(pkg + ".")) {
         if (overlap(pkg, "net.vexor.client")) {
            return "its package " + pkg + " overlaps Vexor' own (net.vexor.client)";
         }

         for (VexorAddon other : created) {
            if (overlap(pkg, other.packageName)) {
               return "its package "
                  + pkg
                  + " overlaps "
                  + other.name()
                  + "'s ("
                  + other.packageName
                  + "); an addon made from the template needs its package renamed";
            }
         }

         return null;
      } else {
         return "getPackage() is \"" + pkg + "\", which doesn't hold its class " + addon.getClass().getName();
      }
   }

   private static boolean overlap(String a, String b) {
      return (a + ".").startsWith(b + ".") || (b + ".").startsWith(a + ".");
   }

   private static boolean run(VexorAddon addon, String step, Consumer<VexorAddon> action) {
      try {
         action.accept(addon);
         return true;
      } catch (RuntimeException | LinkageError e) {
         String var10001 = "[Vexor] Addon {} failed to {} and is skipped{}";
         Object[] var10002 = new Object[]{addon.name(), step, reportHint(addon), e};
         return false;
      }
   }

   private static String reportHint(VexorAddon addon) {
      try {
         VexorAddon.GithubRepo repo = addon.getRepo();
         String where = repo != null ? repo.url() + "/issues" : addon.getWebsite();
         return where != null ? " - report it at " + where : "";
      } catch (RuntimeException | LinkageError e) {
         return "";
      }
   }

   private static void removeModules(VexorAddon addon) {
      String prefix = addon.packageName + ".";

      for (ClientModule module : ModuleRegistry.all()) {
         if (module.getClass().getName().startsWith(prefix)) {
            ModuleConfigStore.getInstance().release(module);
            if (module.isEnabled()) {
               module.setEnabled(false);
            }

            ModuleRegistry.remove(module);
         }
      }
   }
}
