package net.vexor.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 26.3 draws every GUI item once into a cached atlas (GuiItemAtlas) and only redraws animated (glint) items.
 * When many new items arrive in one frame (kit load, /give, respawn) some slots can end up drawn empty and then stay
 * invisible until the GUI scale changes. This asks MixinGuiRendererHeal to rebuild the atlas shortly after the
 * inventory's item types change and whenever a container screen opens, so a bad cell never sticks.
 */
public final class ItemAtlasHeal {
   /**
    * true: the GUI item atlas is redrawn every frame, like 1.21.11 drew items. Looks right, but costs FPS (about 8% of the
    * render thread in the Spark report). false: the cached atlas with the heal above.
    */
   public static final boolean CLASSIC_ITEMS = false;
   /** false: the mod does not invalidate the item atlas at all (Vanilla behaviour). */
   public static final boolean ENABLED = false;
   private static volatile boolean pending;
   /** Slots that change at once before the atlas is rebuilt. One pickup is far below this. */
   private static final int BIG_CHANGE = 4;
   private static int[] slotIds = new int[0];
   private static boolean slotsReady;
   private static int healIn = -1;
   private static int healAgainIn = -1;
   private static Screen lastScreen;

   private ItemAtlasHeal() {
   }

   /** Client tick (MixinMinecraft). */
   public static void tick() {
      try {
         Minecraft mc = Minecraft.getInstance();
         Screen screen = mc.gui == null ? null : mc.gui.screen();
         if (screen != lastScreen) {
            lastScreen = screen;
            pending = true;
         }

         LocalPlayer player = mc.player;
         if (player != null) {
            // Only a big change (kit load, respawn, /give of many items) needs the atlas rebuilt. A single pickup or
            // a single used item used to rebuild it every time, which made the whole inventory blink.
            int changed = countChangedSlots(player.getInventory());
            if (changed >= BIG_CHANGE) {
               healIn = 3;
               healAgainIn = 20;
            }
         }

         if (healIn >= 0 && healIn-- == 0) {
            pending = true;
         }

         if (healAgainIn >= 0 && healAgainIn-- == 0) {
            pending = true;
         }

         // Totems vanish from the cached GUI atlas over time. While the player carries one, refresh the atlas once per second.
         if (player != null && ++totemTick >= 20) {
            totemTick = 0;
            if (totemRefreshOn() && carriesTotem(player.getInventory())) {
               pending = true;
            }
         }
      } catch (Throwable t) {
      }
   }

   private static int totemTick;

   /** The totem refresh costs FPS (an atlas rebuild per second), so it only runs when the Performance setting allows it. */
   private static boolean totemRefreshOn() {
      net.vexor.client.module.impl.client.PerformanceModule module =
         net.vexor.client.module.ModuleRegistry.get(net.vexor.client.module.impl.client.PerformanceModule.class);
      return module != null && module.totemRefresh();
   }

   private static boolean carriesTotem(Inventory inventory) {
      int size = inventory.getContainerSize();
      for (int i = 0; i < size; i++) {
         if (inventory.getItem(i).is(Items.TOTEM_OF_UNDYING)) {
            return true;
         }
      }

      return false;
   }

   /** Number of slots whose item changed since the last call. Keeps the per-slot ids for the next call. */
   private static int countChangedSlots(Inventory inventory) {
      int size = inventory.getContainerSize();
      if (slotIds.length != size) {
         slotIds = new int[size];
         slotsReady = false;
      }

      int changed = 0;
      for (int i = 0; i < size; i++) {
         ItemStack stack = inventory.getItem(i);
         int id = stack.isEmpty() ? 0 : System.identityHashCode(stack.getItem()) * 31 + stack.getComponentsPatch().size();
         if (slotsReady && slotIds[i] != id) {
            changed++;
         }

         slotIds[i] = id;
      }

      if (!slotsReady) {
         slotsReady = true;
         return 0;
      }

      return changed;
   }

   /** Render thread, before the GUI items are prepared. */
   public static boolean consume() {
      // Off: the mod no longer touches the GUI item atlas, so item drawing is plain 26.3 Vanilla again.
      if (!ENABLED) {
         return false;
      }

      if (CLASSIC_ITEMS) {
         return true;
      }

      if (pending) {
         pending = false;
         return true;
      }

      return false;
   }
}
